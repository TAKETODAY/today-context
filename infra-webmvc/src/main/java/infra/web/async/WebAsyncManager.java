/*
 * Copyright 2002-present the original author or authors.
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

// Modifications Copyright 2017 - 2026 the TODAY authors.

package infra.web.async;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.Future;

import infra.core.task.AsyncTaskExecutor;
import infra.core.task.SimpleAsyncTaskExecutor;
import infra.logging.Logger;
import infra.logging.LoggerFactory;
import infra.util.Assert;
import infra.web.HandlerMatchingMetadata;
import infra.web.ServerHttpExchange;
import infra.web.util.DisconnectedClientHelper;
import infra.web.util.TimeoutUtils;

import static infra.web.HttpExchangeHolder.wrap;

/**
 * The central class for managing asynchronous request processing, mainly intended
 * as an SPI and not typically used directly by application classes.
 *
 * <p>An async scenario starts with request processing as usual in a thread (T1).
 * Concurrent request handling can be initiated by calling
 * {@link #startCallableProcessing(Callable, Object...) startCallableProcessing} or
 * {@link #startDeferredResultProcessing(DeferredResult, Object...) startDeferredResultProcessing},
 * both of which produce a result in a separate thread (T2). The result is saved
 * and the request dispatched to the container, to resume processing with the saved
 * result in a third thread (T3). Within the dispatched thread (T3), the saved
 * result can be accessed via {@link #getConcurrentResult()} or its presence
 * detected via {@link #hasConcurrentResult()}.
 *
 * @author Rossen Stoyanchev
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public final class WebAsyncManager {

  private static final Object RESULT_NONE = new Object();

  /**
   * Log category to use for network failure after a client has gone away.
   *
   * @see DisconnectedClientHelper
   */
  private static final String DISCONNECTED_CLIENT_LOG_CATEGORY =
          "infra.web.server.DisconnectedClient";

  private static final DisconnectedClientHelper disconnectedClientHelper =
          new DisconnectedClientHelper(DISCONNECTED_CLIENT_LOG_CATEGORY);

  private static final AsyncTaskExecutor DEFAULT_TASK_EXECUTOR =
          new SimpleAsyncTaskExecutor(WebAsyncManager.class.getSimpleName());

  private static final Logger logger = LoggerFactory.getLogger(WebAsyncManager.class);

  private static final TimeoutAsyncProcessingInterceptor timeoutInterceptor =
          new TimeoutAsyncProcessingInterceptor();

  private @Nullable Duration asyncRequestTimeout;

  private AsyncTaskExecutor taskExecutor = DEFAULT_TASK_EXECUTOR;

  private volatile @Nullable Object concurrentResult = RESULT_NONE;

  private volatile @Nullable Object @Nullable [] concurrentResultContext;

  /*
   * Whether the concurrentResult is an error.
   */
  private volatile boolean errorHandlingInProgress;

  private @Nullable LinkedHashMap<Object, CallableProcessingInterceptor> callableInterceptors;

  private @Nullable LinkedHashMap<Object, DeferredResultProcessingInterceptor> deferredResultInterceptors;

  private final ServerHttpExchange exchange;

  public WebAsyncManager(ServerHttpExchange exchange) {
    this.exchange = exchange;
  }

  /**
   * Configure an AsyncTaskExecutor for use with concurrent processing via
   * {@link #startCallableProcessing(Callable, Object...)}.
   * <p>By default a {@link SimpleAsyncTaskExecutor} instance is used.
   */
  public void setTaskExecutor(AsyncTaskExecutor taskExecutor) {
    this.taskExecutor = taskExecutor;
  }

  /**
   * Set the time required for concurrent handling to complete.
   *
   * @param timeout amount of time; {@code null} means no
   * timeout, i.e. rely on the default timeout of the container.
   */
  public void setTimeout(@Nullable Duration timeout) {
    TimeoutUtils.validate(timeout);
    this.asyncRequestTimeout = timeout;
  }

  /**
   * Whether a result value exists as a result of concurrent handling.
   */
  public boolean hasConcurrentResult() {
    return concurrentResult != RESULT_NONE;
  }

  /**
   * Provides access to the result from concurrent handling.
   *
   * @return an Object, possibly an {@code Exception} or {@code Throwable} if
   * concurrent handling raised one.
   * @see #clearConcurrentResult()
   */
  public @Nullable Object getConcurrentResult() {
    return concurrentResult;
  }

  /**
   * Provides access to additional processing context saved at the start of
   * concurrent handling.
   *
   * @see #clearConcurrentResult()
   */
  public @Nullable Object @Nullable [] getConcurrentResultContext() {
    return concurrentResultContext;
  }

  /**
   * Get the {@link CallableProcessingInterceptor} registered under the given key.
   *
   * @param key the key
   * @return the interceptor registered under that key, or {@code null} if none
   */
  public @Nullable CallableProcessingInterceptor getCallableInterceptor(Object key) {
    return callableInterceptors == null ? null : callableInterceptors.get(key);
  }

  /**
   * Get the {@link DeferredResultProcessingInterceptor} registered under the given key.
   *
   * @param key the key
   * @return the interceptor registered under that key, or {@code null} if none
   */
  public @Nullable DeferredResultProcessingInterceptor getDeferredResultInterceptor(Object key) {
    return deferredResultInterceptors == null ? null : deferredResultInterceptors.get(key);
  }

  /**
   * Register a {@link CallableProcessingInterceptor} under the given key.
   *
   * @param key the key
   * @param interceptor the interceptor to register
   */
  public void registerCallableInterceptor(Object key, CallableProcessingInterceptor interceptor) {
    Assert.notNull(key, "Key is required");
    Assert.notNull(interceptor, "CallableProcessingInterceptor is required");
    if (callableInterceptors == null) {
      callableInterceptors = new LinkedHashMap<>();
    }
    callableInterceptors.put(key, interceptor);
  }

  /**
   * Register a {@link CallableProcessingInterceptor} without a key.
   * The key is derived from the class name and hashcode.
   *
   * @param interceptors one or more interceptors to register
   */
  public void registerCallableInterceptors(@Nullable List<CallableProcessingInterceptor> interceptors) {
    if (interceptors != null) {
      if (callableInterceptors == null) {
        callableInterceptors = new LinkedHashMap<>();
      }
      for (CallableProcessingInterceptor interceptor : interceptors) {
        String key = interceptor.getClass().getName() + ":" + interceptor.hashCode();
        callableInterceptors.put(key, interceptor);
      }
    }
  }

  /**
   * Register a {@link DeferredResultProcessingInterceptor} under the given key.
   *
   * @param key the key
   * @param interceptor the interceptor to register
   */
  public void registerDeferredResultInterceptor(Object key, DeferredResultProcessingInterceptor interceptor) {
    Assert.notNull(key, "Key is required");
    Assert.notNull(interceptor, "DeferredResultProcessingInterceptor is required");
    if (deferredResultInterceptors == null) {
      deferredResultInterceptors = new LinkedHashMap<>();
    }
    deferredResultInterceptors.put(key, interceptor);
  }

  /**
   * Register one or more {@link DeferredResultProcessingInterceptor DeferredResultProcessingInterceptors} without a specified key.
   * The default key is derived from the interceptor class name and hash code.
   *
   * @param interceptors one or more interceptors to register
   */
  public void registerDeferredResultInterceptors(@Nullable List<DeferredResultProcessingInterceptor> interceptors) {
    if (interceptors != null) {
      if (deferredResultInterceptors == null) {
        deferredResultInterceptors = new LinkedHashMap<>();
      }
      for (DeferredResultProcessingInterceptor interceptor : interceptors) {
        String key = interceptor.getClass().getName() + ":" + interceptor.hashCode();
        deferredResultInterceptors.put(key, interceptor);
      }
    }
  }

  /**
   * Clear {@linkplain #getConcurrentResult() concurrentResult} and
   * {@linkplain #getConcurrentResultContext() concurrentResultContext}.
   */
  public void clearConcurrentResult() {
    synchronized(WebAsyncManager.this) {
      this.concurrentResult = RESULT_NONE;
      this.concurrentResultContext = null;
    }
  }

  /**
   * Start concurrent request processing and execute the given task with an
   * {@link #setTaskExecutor(AsyncTaskExecutor) AsyncTaskExecutor}. The result
   * from the task execution is saved and the request dispatched in order to
   * resume processing of that result. If the task raises an Exception then
   * the saved result will be the raised Exception.
   *
   * @param callable a unit of work to be executed asynchronously
   * @param processingContext additional context to save that can be accessed
   * via {@link #getConcurrentResultContext()}
   * @throws Exception if concurrent processing failed to start
   * @see #getConcurrentResult()
   * @see #getConcurrentResultContext()
   */
  @SuppressWarnings({ "rawtypes", "unchecked" })
  public void startCallableProcessing(Callable<?> callable, @Nullable Object... processingContext) throws Exception {
    Assert.notNull(callable, "Callable is required");
    startCallableProcessing(new WebAsyncTask(callable), processingContext);
  }

  /**
   * Use the given {@link WebAsyncTask} to configure the task executor as well as
   * the timeout value of the {@code WebAsyncRequest} before delegating to
   * {@link #startCallableProcessing(Callable, Object...)}.
   *
   * @param webAsyncTask a WebAsyncTask containing the target {@code Callable}
   * @param processingContext additional context to save that can be accessed
   * via {@link #getConcurrentResultContext()}
   * @throws Exception if concurrent processing failed to start
   */
  public void startCallableProcessing(WebAsyncTask<?> webAsyncTask, @Nullable Object... processingContext) throws Exception {
    Assert.notNull(webAsyncTask, "WebAsyncTask is required");
    WebAsyncRequest asyncRequest = getAsyncRequest();

    Duration timeout = webAsyncTask.getTimeout();
    if (timeout == null) {
      timeout = this.asyncRequestTimeout;
    }
    if (timeout != null) {
      asyncRequest.setTimeout(timeout);
    }

    AsyncTaskExecutor executor = webAsyncTask.getExecutor();
    if (executor != null) {
      this.taskExecutor = executor;
    }

    var interceptors = new ArrayList<CallableProcessingInterceptor>(2);
    interceptors.add(webAsyncTask.createInterceptor());
    if (callableInterceptors != null) {
      interceptors.addAll(callableInterceptors.values());
    }
    interceptors.add(timeoutInterceptor);

    Callable<?> callable = webAsyncTask.getCallable();
    var interceptorChain = new CallableInterceptorChain(interceptors);
    asyncRequest.addTimeoutHandler(() -> {
      if (logger.isDebugEnabled()) {
        logger.debug("Async request timeout for {}", formatRequestUri());
      }
      Object result = interceptorChain.triggerAfterTimeout(exchange, callable);
      if (result != CallableProcessingInterceptor.RESULT_NONE) {
        setConcurrentResultAndDispatch(result);
      }
    });

    asyncRequest.addErrorHandler(ex -> {
      if (!errorHandlingInProgress) {
        if (logger.isDebugEnabled()) {
          logger.debug("Async request error for {}: {}", formatRequestUri(), ex);
        }
        Object result = interceptorChain.triggerAfterError(exchange, callable, ex);
        result = result != CallableProcessingInterceptor.RESULT_NONE ? result : ex;
        setConcurrentResultAndDispatch(result);
      }
    });

    asyncRequest.addCompletionHandler(
            () -> interceptorChain.triggerAfterCompletion(exchange, callable));

    interceptorChain.applyBeforeConcurrentHandling(exchange, callable);
    startAsyncProcessing(asyncRequest, processingContext);
    try {
      Future<?> future = taskExecutor.submit(wrap(exchange, () -> {
        Object result = null;
        try {
          interceptorChain.applyPreProcess(exchange, callable);
          result = callable.call();
        }
        catch (Throwable ex) {
          result = ex;
        }
        finally {
          result = interceptorChain.applyPostProcess(exchange, callable, result);
        }
        setConcurrentResultAndDispatch(result);
      }));
      interceptorChain.setTaskFuture(future);
    }
    catch (Throwable ex) {
      Object result = interceptorChain.applyPostProcess(exchange, callable, ex);
      setConcurrentResultAndDispatch(result);
    }
  }

  private WebAsyncRequest getAsyncRequest() {
    return exchange.asyncRequest();
  }

  private String formatRequestUri() {
    return exchange.getRequestURI();
  }

  private void setConcurrentResultAndDispatch(@Nullable Object result) {
    synchronized(this) {
      if (concurrentResult != RESULT_NONE) {
        return;
      }
      this.concurrentResult = result;
      this.errorHandlingInProgress = (result instanceof Throwable);
    }

    WebAsyncRequest asyncRequest = getAsyncRequest();
    if (asyncRequest.isAsyncComplete()) {
      if (logger.isDebugEnabled()) {
        logger.debug("Async result set but request already complete: {}", formatRequestUri());
      }
      return;
    }

    if (result instanceof Exception ex && disconnectedClientHelper.checkAndLogClientDisconnectedException(ex)) {
      return;
    }

    if (logger.isDebugEnabled()) {
      logger.debug("Async %s, dispatch to %s".formatted(this.errorHandlingInProgress ? "error" : "result set", formatRequestUri()));
    }
    asyncRequest.dispatch(result);
  }

  /**
   * Start concurrent request processing and initialize the given
   * {@link DeferredResult} with a {@link DeferredResultHandler} that saves
   * the result and dispatches the request to resume processing of that
   * result. The {@code WebAsyncRequest} is also updated with a completion
   * handler that expires the {@code DeferredResult} and a timeout handler
   * assuming the {@code DeferredResult} has a default timeout result.
   *
   * @param deferred the DeferredResult instance to initialize
   * @param processingContext additional context to save that can be accessed
   * via {@link #getConcurrentResultContext()}
   * @throws Exception if concurrent processing failed to start
   * @see #getConcurrentResult()
   * @see #getConcurrentResultContext()
   */
  public void startDeferredResultProcessing(DeferredResult<?> deferred, @Nullable Object... processingContext) throws Exception {
    Assert.notNull(deferred, "DeferredResult is required");
    WebAsyncRequest asyncRequest = getAsyncRequest();
    Duration timeout = deferred.getTimeout();
    if (timeout == null) {
      timeout = this.asyncRequestTimeout;
    }

    if (timeout != null) {
      asyncRequest.setTimeout(timeout);
    }

    ArrayList<DeferredResultProcessingInterceptor> interceptors = new ArrayList<>(2);
    interceptors.add(deferred.createInterceptor());
    if (deferredResultInterceptors != null) {
      interceptors.addAll(deferredResultInterceptors.values());
    }
    interceptors.add(timeoutInterceptor);

    var chain = new DeferredResultInterceptorChain(interceptors);
    asyncRequest.addTimeoutHandler(() -> {
      try {
        chain.triggerAfterTimeout(exchange, deferred);
      }
      catch (Throwable ex) {
        setConcurrentResultAndDispatch(ex);
      }
    });

    asyncRequest.addErrorHandler(ex -> {
      if (!errorHandlingInProgress) {
        try {
          if (!chain.triggerAfterError(exchange, deferred, ex)) {
            return;
          }
          deferred.setErrorResult(ex);
        }
        catch (Throwable interceptorEx) {
          setConcurrentResultAndDispatch(interceptorEx);
        }
      }
    });

    asyncRequest.addCompletionHandler(() ->
            chain.triggerAfterCompletion(exchange, deferred));

    chain.applyBeforeConcurrentHandling(exchange, deferred);
    startAsyncProcessing(asyncRequest, processingContext);

    try {
      chain.applyPreProcess(exchange, deferred);
      deferred.setResultHandler(result -> {
        result = chain.applyPostProcess(exchange, deferred, result);
        setConcurrentResultAndDispatch(result);
      });
    }
    catch (Throwable ex) {
      setConcurrentResultAndDispatch(ex);
    }
  }

  private void startAsyncProcessing(WebAsyncRequest asyncRequest, @Nullable Object[] processingContext) {
    synchronized(WebAsyncManager.this) {
      this.concurrentResult = RESULT_NONE;
      this.concurrentResultContext = processingContext;
      this.errorHandlingInProgress = false;
    }
    asyncRequest.startAsync();

    if (logger.isDebugEnabled()) {
      logger.debug("Started async request");
    }
  }

  //

  public static @Nullable Object findHttpRequestHandler(ServerHttpExchange request) {
    @Nullable Object[] concurrentResultContext = request.asyncManager().getConcurrentResultContext();
    if (concurrentResultContext != null && concurrentResultContext.length == 1) {
      return concurrentResultContext[0];
    }
    else {
      HandlerMatchingMetadata matchingMetadata = HandlerMatchingMetadata.find(request);
      if (matchingMetadata != null) {
        return matchingMetadata.getHandler();
      }
    }
    return null;
  }

}
