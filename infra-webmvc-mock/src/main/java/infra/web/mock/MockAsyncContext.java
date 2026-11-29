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

/**
 * Tracks asynchronous processing for a mock request. Tests can signal a
 * timeout or failure directly and observe when a result is ready for another
 * pass through the mock dispatcher. No background timer is created.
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

  @Nullable
  private volatile String dispatchedPath;

  private volatile long timeout = 10_000L;

  private boolean completed;

  private final List<Runnable> dispatchHandlers = new ArrayList<>();

  /**
   * Create a lifecycle for the given mock request and its optional response.
   */
  public MockAsyncContext(MockRequest request, @Nullable MockResponse response) {
    Assert.notNull(request, "Request is required");
    this.request = request;
    this.response = response;
  }

  /**
   * Run a handler once the dispatch path is recorded, or immediately if a
   * result is already ready for dispatch. If processing finishes without a
   * dispatch, the handler is not invoked.
   */
  public void addDispatchHandler(Runnable handler) {
    Assert.notNull(handler, "Dispatch handler is required");
    synchronized(this) {
      if (this.dispatchedPath == null) {
        if (!this.completed) {
          this.dispatchHandlers.add(handler);
        }
        return;
      }
    }
    handler.run();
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

  /** Record the request URI for dispatch, using an empty path if none was set. */
  public void dispatch() {
    dispatch(requestPath());
  }

  /**
   * Record the target path and notify the waiting test. Dispatch itself is
   * performed separately by the test harness. Only the first dispatch in
   * this lifecycle is recorded.
   */
  public void dispatch(String path) {
    recordDispatch(path, null);
  }

  void dispatchResult(Runnable prepareResult) {
    recordDispatch(requestPath(), prepareResult);
  }

  private String requestPath() {
    String path = this.request.getRequestURI();
    return path != null ? path : "";
  }

  private void recordDispatch(String path, @Nullable Runnable prepareResult) {
    Assert.notNull(path, "Dispatch path is required");
    List<Runnable> handlers;
    synchronized(this) {
      if (this.completed || this.dispatchedPath != null) {
        return;
      }
      if (prepareResult != null) {
        prepareResult.run();
      }
      this.dispatchedPath = path;
      handlers = List.copyOf(this.dispatchHandlers);
      this.dispatchHandlers.clear();
    }
    notifyHandlers(handlers, Runnable::run);
  }

  /** Return the recorded dispatch path, or {@code null} before dispatch. */
  @Nullable
  public String getDispatchedPath() {
    return this.dispatchedPath;
  }

  /**
   * Finish processing and notify completion handlers once. The request is
   * marked as no longer asynchronous before the callbacks are invoked, unless
   * a newer lifecycle has already been started for the request.
   */
  public void complete() {
    List<Runnable> handlers;
    synchronized(this) {
      if (this.completed) {
        return;
      }
      this.completed = true;
      this.request.finishAsync(this);
      handlers = List.copyOf(this.completionHandlers);
      this.completionHandlers.clear();
      this.timeoutHandlers.clear();
      this.errorHandlers.clear();
      this.dispatchHandlers.clear();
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
   * Signals after completion are ignored.
   */
  public void signalTimeout() {
    List<Runnable> handlers;
    synchronized(this) {
      if (this.completed) {
        return;
      }
      handlers = List.copyOf(this.timeoutHandlers);
    }
    notifyHandlers(handlers, Runnable::run);
  }

  /**
   * Deliver the supplied failure to the registered handlers on the calling
   * thread. Signals after completion are ignored.
   */
  public void signalError(Throwable failure) {
    Assert.notNull(failure, "Failure is required");
    List<Consumer<Throwable>> handlers;
    synchronized(this) {
      if (this.completed) {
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
