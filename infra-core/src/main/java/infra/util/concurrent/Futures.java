/*
 * Copyright 2017 - 2026 the TODAY authors.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      https://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package infra.util.concurrent;

import org.jspecify.annotations.Nullable;

import java.math.BigDecimal;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.function.BiFunction;
import java.util.function.Function;
import java.util.function.Supplier;

import infra.logging.Logger;
import infra.logging.LoggerFactory;
import infra.util.Assert;
import infra.util.ExceptionUtils;
import infra.util.function.ThrowingBiFunction;
import infra.util.function.ThrowingFunction;
import infra.util.function.ThrowingSupplier;

/**
 * Combinator operations on {@linkplain Future futures}.
 * <p>
 * Used for implementing {@link Future#map(ThrowingFunction)}
 * and {@link Future#flatMap(ThrowingFunction)}
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@SuppressWarnings({ "rawtypes", "unchecked" })
final class Futures {

  private static final Logger logger = LoggerFactory.getLogger(Futures.class);

  private static final PassThrough<?> PASS_THROUGH = new PassThrough<>();

  static final CompleteFuture okFuture = new CompleteFuture(Future.defaultScheduler, null, null);

  public static final FutureContextListener propagateCancel =
          new FutureContextListener<Future<Object>, java.util.concurrent.Future<Object>>() {

            @Override
            public void operationComplete(Future<Object> completed, java.util.concurrent.Future<Object> context) {
              if (completed.isCancelled()) {
                context.cancel(true);
              }
            }
          };

  public static final FutureContextListener completableAdapter =
          new FutureContextListener<Future<Object>, CompletableFuture<Object>>() {

            @Override
            public void operationComplete(Future<Object> completed, CompletableFuture<@Nullable Object> context) {
              Throwable cause = completed.getCause();
              if (cause != null) {
                context.completeExceptionally(cause);
              }
              else {
                context.complete(completed.getNow());
              }
            }
          };

  static final BiFunction rootCauseFunction = new BiFunction<Throwable, Class<?>, Throwable>() {

    @Override
    @Nullable
    public Throwable apply(Throwable throwable, Class<?> type) {
      Throwable rootCause = ExceptionUtils.getMostSpecificCause(throwable);
      return type.isInstance(rootCause) ? rootCause : null;
    }
  };

  static final BiFunction mostSpecificCauseFunction = new BiFunction<Throwable, Class<? extends Throwable>, Throwable>() {

    @Nullable
    @Override
    public Throwable apply(Throwable throwable, Class<? extends Throwable> type) {
      return ExceptionUtils.getMostSpecificCause(throwable, type);
    }
  };

  static final BiFunction isInstanceFunction = new BiFunction<Throwable, Class<? extends Throwable>, Throwable>() {

    @Override
    @Nullable
    public Throwable apply(Throwable cc, Class<? extends Throwable> type) {
      return type.isInstance(cc) ? cc : null;
    }
  };

  static final BiFunction alwaysFunction = new BiFunction<Throwable, Class<? extends Throwable>, Throwable>() {

    @Override
    public Throwable apply(Throwable cc, Class<? extends Throwable> type) {
      return cc;
    }
  };

  private Futures() {
  }

  /**
   * Creates a new {@link Future} that will complete with the result of the given
   * {@link Future} mapped through the given mapper function.
   * <p>
   * If the given future fails, then the returned future will fail as well, with
   * the same exception. Cancellation of either future will cancel the other. If
   * the mapper function throws, the returned future will fail, but the given
   * future will be unaffected.
   *
   * @param future The future whose result will flow to the returned future, through
   * the mapping function.
   * @param mapper The function that will convert the result of the given future
   * into the result of the returned
   * future.
   * @param <R> The result type of the mapper function, and of the returned future.
   * @return A new future instance that will complete with the mapped result of the given future.
   */
  @SuppressWarnings("NullAway")
  public static <V, R extends @Nullable Object> Future<R> map(Future<V> future, ThrowingFunction<V, R> mapper) {
    if (future.isFailed()) {
      // Cast is safe because the result type is not used in failed futures.
      return (Future<R>) future;
    }
    if (future.isSuccess()) {
      return new ListenableFutureTask<>(future.executor(), new MapCallable<>(future.getNow(), mapper)).execute();
    }
    Promise<R> promise = Future.forPromise(future.executor());
    future.onCompleted(new Mapper<>(promise, mapper));
    promise.onCompleted(propagateCancel, future);
    return promise;
  }

  public static <V extends @Nullable Object> Future<V> switchIfCancelled(Future<V> future, ThrowingSupplier<V> cancelledMapper) {
    if (future.isFailure() || future.isSuccess()) {
      return future;
    }
    if (future.isCancelled()) {
      return new ListenableFutureTask<>(future.executor(),
              () -> ExceptionUtils.sneakyThrow(cancelledMapper)).execute();
    }
    Promise<V> promise = Future.forPromise(future.executor());
    future.onCompleted(new CancelMapper<>(promise, cancelledMapper));
    promise.onCompleted(propagateCancel, future);
    return promise;
  }

  public static <V extends @Nullable Object> Future<V> switchIfCancelled(Future<V> future, Supplier<Future<V>> cancelledMapper) {
    if (future.isFailure() || future.isSuccess()) {
      return future;
    }
    Promise<V> promise = Future.forPromise(future.executor());
    future.onCompleted(new CancelFlatMapper<>(promise, cancelledMapper));
    promise.onCompleted(propagateCancel, future);
    return promise;
  }

  /**
   * Creates a new {@link Future} that will complete with the result of the given
   * {@link Future} flat-mapped through the given mapper function.
   * <p>
   * The "flat" in "flat-map" means the given mapper function produces a result
   * that itself is a future-of-R, yet this method also returns a future-of-R,
   * rather than a future-of-future-of-R. In other words, if the same mapper
   * function was used with the {@link #map(Future, ThrowingFunction)} method, you would
   * get back a {@code Future<Future<R>>}. These nested futures are "flattened"
   * into a {@code Future<R>} by this method.
   * <p>
   * Effectively, this method behaves similar to this serial code, except
   * asynchronously and with proper exception and cancellation handling:
   * <pre>{@code
   * V x = future.sync().getNow();
   * Future<R> y = mapper.apply(x);
   * R result = y.sync().getNow();
   * }</pre>
   * <p>
   * If the given future fails, then the returned future will fail as well, with
   * the same exception. Cancellation of either future will cancel the other. If
   * the mapper function throws, the returned future will fail, but the given
   * future will be unaffected.
   *
   * @param mapper The function that will convert the result of the given future
   * into the result of the returned future.
   * @param <R> The result type of the mapper function, and of the returned future.
   * @return A new future instance that will complete with the mapped result of the given future.
   */
  public static <V, R> Promise<R> flatMap(Future<V> future, ThrowingFunction<V, Future<R>> mapper) {
    Promise<R> promise = Future.forPromise(future.executor());
    future.onCompleted(new FlatMapper<>(promise, mapper));
    if (!future.isSuccess()) {
      // Propagate cancellation if future is either incomplete or failed.
      // Failed means it could be cancelled, so that needs to be propagated.
      promise.onCompleted(propagateCancel, future);
    }
    return promise;
  }

  /**
   * Handles a failure of this Future by returning another result.
   * <p>
   * Example:
   * <pre>{@code
   * // = "oh!"
   * Future.run(() -> { throw new Error("oh!"); })
   *   .errorHandling(Throwable::getMessage);
   * }</pre>
   *
   * @return A new Future.
   */
  public static <V extends @Nullable Object, T extends @Nullable Object> Future<V> errorHandling(Future<V> future, @Nullable Class<T> exType,
          ThrowingFunction<T, V> errorHandler, BiFunction<Throwable, @Nullable Class<T>, T> causeFunction) {
    if (future.isSuccess() || future.isCancelled()) {
      // already success or cancelled
      return future;
    }

    Assert.notNull(errorHandler, "errorHandler is required");
    Throwable cause = future.getCause();
    if (cause != null) {
      T target = causeFunction.apply(cause, exType);
      if (target != null) {
        // already failed
        return new ListenableFutureTask<>(future.executor(), new MapCallable<>(target, errorHandler)).execute();
      }
      return future;
    }

    Promise<V> promise = Future.forPromise(future.executor());
    future.onCompleted(new ErrorHandling<>(promise, exType, errorHandler, causeFunction));

    // Propagate cancellation if future is either incomplete or failed.
    // Failed means it could be cancelled, so that needs to be propagated.
    promise.onCompleted(propagateCancel, future);
    return promise;
  }

  /**
   * Handles a failure of this Future by returning another result.
   * <p>
   * Example:
   * <pre>{@code
   * // = "oh!"
   * Future.run(() -> { throw new Error("oh!"); })
   *   .onErrorResume(ex -> ok("ok"));
   * }</pre>
   *
   * @return A new Future.
   */
  public static <V extends @Nullable Object> Future<V> onErrorResume(Future<V> future, Function<Throwable, Future<V>> errorHandler) {
    if (future.isSuccess() || future.isCancelled()) {
      // already success or cancelled
      return future;
    }

    Assert.notNull(errorHandler, "errorHandler is required");
    Promise<V> recipient = Future.forPromise(future.executor());
    future.onCompleted(new ErrorResume<>(recipient, errorHandler));

    // Propagate cancellation if future is either incomplete or failed.
    // Failed means it could be cancelled, so that needs to be propagated.
    recipient.onCompleted(propagateCancel, future);
    return recipient;
  }

  /**
   * Returns this and that Future result combined using a given combinator function.
   * <p>
   * If this Future failed the result contains this failure. Otherwise, the
   * result contains that failure or a combination of both successful Future results.
   *
   * @param that Another Future
   * @param combinator The combinator function
   * @param <U> Result type of {@code that}
   * @param <R> Result type of {@code f}
   * @return A new Future that returns both Future results.
   */
  @SuppressWarnings("NullAway")
  public static <U, R, V> Future<R> zipWith(Future<V> future, Future<U> that, ThrowingBiFunction<V, U, R> combinator) {
    Promise<R> recipient = Future.forPromise(future.executor());
    future.onCompleted(completed -> {
      if (completed.isSuccess()) {
        // succeed
        that.onCompleted(t -> {
          if (t.isSuccess()) {
            try {
              V first = completed.getNow();
              U second = t.getNow();
              recipient.trySuccess(combinator.applyWithException(first, second));
            }
            catch (Throwable e) {
              tryFailure(recipient, e, logger);
            }
          }
          else {
            propagateUncommonCompletion(t, recipient);
          }
        });
      }
      else {
        propagateUncommonCompletion(completed, recipient);
      }
    });

    if (!future.isSuccess()) {
      // Propagate cancellation if future is either incomplete or failed.
      // Failed means it could be cancelled, so that needs to be propagated.
      recipient.onCompleted(propagateCancel, future);
    }
    if (!that.isSuccess()) {
      // Propagate cancellation to the second operand as well.
      recipient.onCompleted(propagateCancel, that);
    }
    return recipient;
  }

  /**
   * Returns a future that delegates to this future but will finish early (via a {@link
   * TimeoutException}) if the specified duration expires.
   * <p>On timeout, the returned future fails with {@link TimeoutException}, and
   * the delegate is cancelled via {@code cancel(true)}. Whether the underlying
   * task is actually interrupted depends on the delegate's implementation.
   *
   * @param timeout when to time out the future
   * @param unit the time unit of the time parameter
   * @param scheduler The executor service to enforce the timeout.
   * @return a timeout future
   * @see TimeoutException
   */
  public static <V> Future<V> timeout(Future<V> delegate, long timeout, TimeUnit unit, Scheduler scheduler) {
    return timeout(delegate, timeout, unit, scheduler, future -> future.tryFailure(
            new TimeoutException("Timeout, after " + formatTimeout(timeout, unit))));
  }

  /**
   * Returns a future that delegates to the given future and invokes the supplied
   * listener if the specified duration expires.
   * <p>After the listener returns, the delegate is cancelled via {@code cancel(true)}.
   * Whether the underlying task is actually interrupted depends on the delegate's
   * implementation. The listener determines the returned future's result.
   *
   * @param timeout when to time out the future
   * @param unit the time unit of the time parameter
   * @param scheduler The executor service to enforce the timeout.
   * @return a timeout future
   * @see TimeoutException
   */
  public static <V extends @Nullable Object> Future<V> timeout(Future<V> delegate, long timeout,
          TimeUnit unit, Scheduler scheduler, FutureListener<Promise<V>> timeoutListener) {
    if (delegate.isDone()) {
      return delegate;
    }

    Promise<V> promise = Future.forPromise(scheduler);
    ScheduledFuture<?> timeoutFuture = scheduler.schedule(() -> {
      if (!delegate.isDone()) {
        try {
          scheduler.execute(() -> {
            try {
              if (!promise.isDone() && !delegate.isDone()) {
                timeoutListener.operationComplete(promise);
              }
            }
            catch (Throwable ex) {
              tryFailure(promise, ex, logger);
            }
            finally {
              delegate.cancel(true);
            }
          });
        }
        catch (Throwable ex) {
          tryFailure(promise, ex, logger);
          delegate.cancel(true);
        }
      }
    }, timeout, unit);

    delegate.onCompleted(completed -> {
      timeoutFuture.cancel(true);
      if (!promise.isDone()) {
        if (completed.isSuccess()) {
          promise.trySuccess(completed.getNow());
        }
        else {
          propagateUncommonCompletion(completed, promise);
        }
      }
    });

    if (!delegate.isSuccess()) {
      // Propagate cancellation if future is either incomplete or failed.
      // Failed means it could be cancelled, so that needs to be propagated.
      promise.onCompleted(propagateCancel, delegate);
    }
    return promise;
  }

  // Normalize both Duration and TimeUnit overloads without saturating long conversions
  // or rounding away sub-second precision. Only format when a timeout actually occurs.
  static String formatTimeout(long timeout, TimeUnit unit) {
    BigDecimal nanos = BigDecimal.valueOf(timeout).multiply(BigDecimal.valueOf(unit.toNanos(1)));
    BigDecimal magnitude = nanos.abs();
    int scale;
    String label;
    if (magnitude.compareTo(BigDecimal.valueOf(1_000_000_000)) >= 0) {
      scale = 9;
      label = "seconds";
    }
    else if (magnitude.compareTo(BigDecimal.valueOf(1_000_000)) >= 0) {
      scale = 6;
      label = "milliseconds";
    }
    else if (magnitude.compareTo(BigDecimal.valueOf(1_000)) >= 0) {
      scale = 3;
      label = "microseconds";
    }
    else {
      scale = 0;
      label = "nanoseconds";
    }
    BigDecimal value = nanos.movePointLeft(scale).stripTrailingZeros();
    if (value.abs().compareTo(BigDecimal.ONE) == 0) {
      label = label.substring(0, label.length() - 1);
    }
    return value.toPlainString() + " " + label;
  }

  /**
   * Link the {@link Future} and {@link Promise} such that if the {@link Future} completes the {@link Promise}
   * will be notified. Cancellation is propagated both ways such that if the {@link Future} is cancelled
   * the {@link Promise} is cancelled and vice-versa.
   *
   * @param future the {@link Future} which will be used to listen to for notifying the {@link Promise}.
   * @param promise the {@link Promise} which will be notified
   * @param <V> the type of the value.
   */
  static <V> void cascadeTo(final Future<V> future, final Promise<V> promise) {
    if (!future.isSuccess()) {
      // Propagate cancellation if future is either incomplete or failed.
      // Failed means it could be cancelled, so that needs to be propagated.
      promise.onCompleted(propagateCancel, future);
    }
    future.onCompleted(passThrough(), promise);
  }

  /**
   * Try to mark the {@link Promise} as failure and log if {@code logger} is not {@code null} in case this fails.
   */
  static void tryFailure(Promise<?> p, Throwable cause, @Nullable Logger logger) {
    if (!p.tryFailure(cause) && logger != null) {
      Throwable err = p.getCause();
      if (err == null) {
        logger.warn("Failed to mark a Promise as failure because it has succeeded already: {}", p, cause);
      }
      else if (logger.isWarnEnabled()) {
        logger.warn("Failed to mark a Promise as failure because it has failed already: {}, unnotified cause: {}",
                p, ExceptionUtils.stackTraceToString(err), cause);
      }
    }
  }

  @SuppressWarnings("unchecked")
  static <R, V> FutureContextListener<Future<V>, Promise<R>> passThrough() {
    return (FutureContextListener<Future<V>, Promise<R>>) (FutureContextListener<?, ?>) PASS_THROUGH;
  }

  @SuppressWarnings("NullAway")
  static <A extends @Nullable Object, B extends @Nullable Object> void propagateUncommonCompletion(Future<? extends A> completed, Promise<B> recipient) {
    if (completed.isCancelled()) {
      // Don't check or log if cancellation propagation fails.
      // Propagation goes both ways, which means at least one future will already be cancelled here.
      recipient.cancel();
    }
    else {
      Throwable cause = completed.getCause();
      recipient.tryFailure(cause);
    }
  }

  private static final class PassThrough<R> implements FutureContextListener<Future<R>, Promise<R>> {

    @Override
    public void operationComplete(Future<R> completed, Promise<R> recipient) {
      if (completed.isSuccess()) {
        recipient.trySuccess(completed.getNow());
      }
      else {
        propagateUncommonCompletion(completed, recipient);
      }
    }
  }

  private static final class MapCallable<R extends @Nullable Object, T extends @Nullable Object> implements Callable<R> {

    private final T input;

    private final ThrowingFunction<T, R> mapper;

    MapCallable(T input, ThrowingFunction<T, R> mapper) {
      this.input = input;
      this.mapper = mapper;
    }

    @Override
    public R call() {
      try {
        return mapper.applyWithException(input);
      }
      catch (Throwable e) {
        throw ExceptionUtils.sneakyThrow(e);
      }
    }
  }

  private static final class Mapper<R extends @Nullable Object, T> implements FutureListener<Future<T>> {

    private final Promise<R> recipient;

    private final ThrowingFunction<T, R> mapper;

    Mapper(Promise<R> recipient, ThrowingFunction<T, R> mapper) {
      this.recipient = recipient;
      this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("NullAway")
    public void operationComplete(Future<T> completed) {
      if (completed.isSuccess()) {
        try {
          R mapped = mapper.applyWithException(completed.getNow());
          recipient.trySuccess(mapped);
        }
        catch (Throwable e) {
          tryFailure(recipient, e, logger);
        }
      }
      else {
        propagateUncommonCompletion(completed, recipient);
      }
    }
  }

  private static final class FlatMapper<R extends @Nullable Object, T> implements FutureListener<Future<T>> {

    private final Promise<R> recipient;

    private final ThrowingFunction<T, Future<R>> mapper;

    FlatMapper(Promise<R> recipient, ThrowingFunction<T, Future<R>> mapper) {
      this.recipient = recipient;
      this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("NullAway")
    public void operationComplete(Future<T> completed) {
      if (completed.isSuccess()) {
        try {
          Future<R> mapped = mapper.applyWithException(completed.getNow());
          if (mapped.isSuccess()) {
            recipient.trySuccess(mapped.getNow());
          }
          else if (mapped.isFailed()) {
            propagateUncommonCompletion(mapped, recipient);
          }
          else {
            mapped.onCompleted(passThrough(), recipient);
            recipient.onCompleted(propagateCancel, mapped);
          }
        }
        catch (Throwable e) {
          tryFailure(recipient, e, logger);
        }
      }
      else {
        propagateUncommonCompletion(completed, recipient);
      }
    }
  }

  static final class ErrorHandling<V extends @Nullable Object, T extends @Nullable Object> implements FutureListener<Future<V>> {

    @Nullable
    private final Class<T> exType;

    private final Promise<V> recipient;

    private final ThrowingFunction<T, V> recoverFunc;

    private final BiFunction<Throwable, @Nullable Class<T>, T> causeFunction;

    private ErrorHandling(Promise<V> recipient, @Nullable Class<T> exType,
            ThrowingFunction<T, V> recoverFunc, BiFunction<Throwable, @Nullable Class<T>, T> causeFunction) {
      this.recipient = recipient;
      this.exType = exType;
      this.recoverFunc = recoverFunc;
      this.causeFunction = causeFunction;
    }

    @Override
    public void operationComplete(Future<V> completed) {
      Throwable cc = completed.getCause();
      if (cc == null) {
        recipient.trySuccess(completed.getNow());
      }
      else if (completed.isCancelled()) {
        recipient.cancel();
      }
      else {
        T cause = causeFunction.apply(cc, exType);
        if (cause != null) {
          try {
            V result = recoverFunc.applyWithException(cause);
            recipient.trySuccess(result);
          }
          catch (Throwable e) {
            tryFailure(recipient, e, logger);
          }
        }
        else {
          // just propagate
          recipient.tryFailure(cc);
        }
      }
    }

  }

  /**
   * @param <V> value type
   * @since 1.0
   */
  static class ErrorResume<V extends @Nullable Object> implements FutureListener<Future<V>> {

    private final Promise<V> recipient;

    private final Function<Throwable, Future<V>> errorHandler;

    public ErrorResume(Promise<V> recipient, Function<Throwable, Future<V>> errorHandler) {
      this.recipient = recipient;
      this.errorHandler = errorHandler;
    }

    @Override
    public void operationComplete(Future<V> completed) throws Throwable {
      Throwable cause = completed.getCause();
      if (cause == null) {
        recipient.trySuccess(completed.getNow());
      }
      else if (completed.isCancelled()) {
        recipient.cancel();
      }
      else {
        try {
          Future<V> mapped = errorHandler.apply(cause);
          if (mapped.isSuccess()) {
            recipient.trySuccess(mapped.getNow());
          }
          else if (mapped.isFailed()) {
            propagateUncommonCompletion(mapped, recipient);
          }
          else {
            mapped.onCompleted(passThrough(), recipient);
            recipient.onCompleted(propagateCancel, mapped);
          }
        }
        catch (Throwable e) {
          tryFailure(recipient, e, logger);
        }
      }
    }

  }

  /**
   * @param <T> value type
   * @since 1.0
   */
  private static final class CancelMapper<T extends @Nullable Object> implements FutureListener<Future<T>> {

    private final Promise<T> recipient;

    private final ThrowingSupplier<T> mapper;

    CancelMapper(Promise<T> recipient, ThrowingSupplier<T> mapper) {
      this.recipient = recipient;
      this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("NullAway")
    public void operationComplete(Future<T> completed) {
      if (!recipient.isDone()) {
        if (completed.isCancelled()) {
          try {
            T mapped = mapper.getWithException();
            recipient.trySuccess(mapped);
          }
          catch (Throwable e) {
            tryFailure(recipient, e, logger);
          }
        }
        else if (completed.isSuccess()) {
          recipient.trySuccess(completed.getNow());
        }
        else {
          recipient.tryFailure(completed.getCause());
        }
      }
    }
  }

  /**
   * @param <T> value type
   * @since 1.0
   */
  private static final class CancelFlatMapper<T extends @Nullable Object> implements FutureListener<Future<T>> {

    private final Promise<T> recipient;

    private final Supplier<Future<T>> mapper;

    CancelFlatMapper(Promise<T> recipient, Supplier<Future<T>> mapper) {
      this.recipient = recipient;
      this.mapper = mapper;
    }

    @Override
    @SuppressWarnings("NullAway")
    public void operationComplete(Future<T> completed) {
      if (!recipient.isDone()) {
        if (completed.isCancelled()) {
          try {
            var mapped = mapper.get();
            if (mapped.isSuccess()) {
              recipient.trySuccess(mapped.getNow());
            }
            else if (mapped.isFailed()) {
              propagateUncommonCompletion(mapped, recipient);
            }
            else {
              mapped.onCompleted(passThrough(), recipient);
              recipient.onCompleted(propagateCancel, mapped);
            }
          }
          catch (Throwable e) {
            tryFailure(recipient, e, logger);
          }
        }
        else if (completed.isSuccess()) {
          recipient.trySuccess(completed.getNow());
        }
        else {
          recipient.tryFailure(completed.getCause());
        }
      }
    }
  }

}
