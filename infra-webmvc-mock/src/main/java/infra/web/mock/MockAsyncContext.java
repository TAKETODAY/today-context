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

package infra.web.mock;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import infra.util.Assert;
import infra.util.concurrent.Future;
import infra.util.concurrent.Promise;

/**
 * Tracks asynchronous processing for a mock request and publishes its result
 * through a {@link Future}. Tests can signal a timeout or failure directly;
 * no background timer is created.
 *
 * <p>Register callbacks before signaling events. Each signal invokes a snapshot
 * of the registered handlers in registration order, outside the lifecycle lock.
 * If a handler throws a runtime exception, the remaining handlers are still
 * invoked before the exception is propagated to the caller.
 *
 * @author Rossen Stoyanchev
 * @since 4.0
 */
public class MockAsyncContext {

  private final MockRequest request;

  @Nullable
  private final MockResponse response;

  private final List<Runnable> timeoutHandlers = new ArrayList<>();

  private final List<Consumer<Throwable>> errorHandlers = new ArrayList<>();

  private final List<Runnable> completionHandlers = new ArrayList<>();

  private final Promise<@Nullable Object> concurrentResult = Future.forPromise();

  private volatile long timeout = 10_000L;

  private boolean completed;

  private boolean resuming;

  /**
   * Create a lifecycle for the given mock request and its optional response.
   */
  public MockAsyncContext(MockRequest request, @Nullable MockResponse response) {
    Assert.notNull(request, "Request is required");
    this.request = request;
    this.response = response;
  }

  /** Return the request associated with this lifecycle. */
  public MockRequest getRequest() {
    return this.request;
  }

  /** Return the response, if one was provided when processing started. */
  @Nullable
  public MockResponse getResponse() {
    return this.response;
  }

  /**
   * Publish the first concurrent result for the test to resume processing.
   * A {@code null} value or a handler exception is a valid result.
   */
  public synchronized void dispatch(@Nullable Object result) {
    if (!this.completed) {
      this.concurrentResult.trySuccess(result);
    }
  }

  /**
   * Return the future for the concurrent result. Finishing without publishing
   * a result completes the future exceptionally. Awaiting it does not resume
   * processing or change the request state.
   */
  public Future<@Nullable Object> getConcurrentResult() {
    return this.concurrentResult;
  }

  synchronized void beginResume() {
    checkNotCompleted();
    Assert.state(!this.resuming, "Async processing is already resuming");
    Assert.state(this.concurrentResult.isSuccess(), "No concurrent result is ready");
    Assert.state(this.request.resumeAsync(this), "The async context is no longer current");
    this.resuming = true;
  }

  void finishResume() {
    finish(true);
  }

  /**
   * Finish processing and notify completion handlers once. The request is
   * marked as no longer asynchronous before the callbacks are invoked, unless
   * a newer lifecycle has already been started for the request.
   */
  public void complete() {
    finish(false);
  }

  private void finish(boolean afterResume) {
    List<Runnable> handlers;
    synchronized(this) {
      if (this.completed || (this.resuming && !afterResume)) {
        return;
      }
      this.completed = true;
      this.request.finishAsync(this);
      handlers = List.copyOf(this.completionHandlers);
      this.completionHandlers.clear();
      this.timeoutHandlers.clear();
      this.errorHandlers.clear();
      if (!this.concurrentResult.isDone()) {
        this.concurrentResult.tryFailure(new IllegalStateException("Async processing completed without a result"));
      }
    }
    notifyHandlers(handlers, Runnable::run);
  }

  /** Register an action to run when a test signals a timeout, before completion. */
  public synchronized void addTimeoutHandler(Runnable handler) {
    Assert.notNull(handler, "Timeout handler is required");
    checkNotCompleted();
    this.timeoutHandlers.add(handler);
  }

  /** Register an action to receive a failure reported by the test, before completion. */
  public synchronized void addErrorHandler(Consumer<Throwable> handler) {
    Assert.notNull(handler, "Error handler is required");
    checkNotCompleted();
    this.errorHandlers.add(handler);
  }

  /** Register a completion action before processing finishes. */
  public synchronized void addCompletionHandler(Runnable handler) {
    Assert.notNull(handler, "Completion handler is required");
    checkNotCompleted();
    this.completionHandlers.add(handler);
  }

  /**
   * Deliver a timeout to the registered handlers on the calling thread.
   * A handler may produce a result for dispatch or finish the request.
   * Signals after a result is published or processing completes are ignored.
   */
  public void signalTimeout() {
    List<Runnable> handlers;
    synchronized(this) {
      if (this.concurrentResult.isSuccess() || this.completed) {
        return;
      }
      handlers = List.copyOf(this.timeoutHandlers);
    }
    notifyHandlers(handlers, Runnable::run);
  }

  /**
   * Deliver the supplied failure to the registered handlers on the calling
   * thread. Signals after a result is published or processing completes are ignored.
   */
  public void signalError(Throwable failure) {
    Assert.notNull(failure, "Failure is required");
    List<Consumer<Throwable>> handlers;
    synchronized(this) {
      if (this.concurrentResult.isSuccess() || this.completed) {
        return;
      }
      handlers = List.copyOf(this.errorHandlers);
    }
    notifyHandlers(handlers, handler -> handler.accept(failure));
  }

  private void checkNotCompleted() {
    Assert.state(!this.completed, "Async processing has already completed");
  }

  private static <T> void notifyHandlers(List<T> handlers, Consumer<T> action) {
    RuntimeException failure = null;
    for (T handler : handlers) {
      try {
        action.accept(handler);
      }
      catch (RuntimeException ex) {
        if (failure == null) {
          failure = ex;
        }
        else if (failure != ex) {
          failure.addSuppressed(ex);
        }
      }
    }
    if (failure != null) {
      throw failure;
    }
  }

  /**
   * Set the wait budget, in milliseconds, used by tests awaiting an async
   * result. The default is 10 seconds; nonpositive values mean no limit.
   */
  public void setTimeout(long timeout) {
    this.timeout = timeout;
  }

  /** Return the configured wait budget in milliseconds. */
  public long getTimeout() {
    return this.timeout;
  }

}
