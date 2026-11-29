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

package infra.core.task;

import org.jspecify.annotations.Nullable;

import java.io.Serializable;

import infra.util.Assert;
import infra.util.ConcurrencyThrottleSupport;

/**
 * {@link TaskExecutor} implementation that executes each task <i>synchronously</i>
 * in the calling thread.
 *
 * <p>Mainly intended for testing scenarios.
 *
 * <p>Execution in the calling thread does have the advantage of participating
 * in it's thread context, for example the thread context class loader or the
 * thread's current transaction association. That said, in many cases,
 * asynchronous execution will be preferable: choose an asynchronous
 * {@code TaskExecutor} instead for such scenarios.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @see SimpleAsyncTaskExecutor
 * @since 1.0
 */
@SuppressWarnings("serial")
public class SyncTaskExecutor extends ConcurrencyThrottleSupport implements TaskExecutor, Serializable {

  private boolean rejectTasksWhenLimitReached = false;

  /**
   * Specify whether to reject tasks when the concurrency limit has been reached,
   * throwing {@link TaskRejectedException} (which extends the common
   * {@link java.util.concurrent.RejectedExecutionException})
   * on any further execution attempts.
   * <p>The default is {@code false}, blocking the caller until the submission can
   * be accepted. Switch this to {@code true} for immediate rejection instead.
   *
   * @see #setConcurrencyLimit
   */
  public void setRejectTasksWhenLimitReached(boolean rejectTasksWhenLimitReached) {
    this.rejectTasksWhenLimitReached = rejectTasksWhenLimitReached;
  }

  /**
   * Execute the given {@code task} synchronously, through direct
   * invocation of its {@link Runnable#run() run()} method.
   *
   * @throws RuntimeException if propagated from the given {@code Runnable}
   */
  @Override
  public void execute(Runnable task) {
    Assert.notNull(task, "Task is required");
    if (isThrottleActive()) {
      beforeAccess();
      try {
        task.run();
      }
      finally {
        afterAccess();
      }
    }
    else {
      task.run();
    }
  }

  /**
   * Execute the given {@code task} synchronously, through direct
   * invocation of its {@link TaskCallback#call() call()} method.
   *
   * @param <V> the returned value type, if any
   * @param <E> the exception propagated, if any
   * @throws E if propagated from the given {@code TaskCallback}
   */
  public <V extends @Nullable Object, E extends Exception> V execute(TaskCallback<V, E> task) throws E {
    Assert.notNull(task, "Task is required");
    if (isThrottleActive()) {
      beforeAccess();
      try {
        return task.call();
      }
      finally {
        afterAccess();
      }
    }
    else {
      return task.call();
    }
  }

  @Override
  protected void onLimitReached() {
    if (this.rejectTasksWhenLimitReached) {
      onAccessRejected("Concurrency limit reached: " + getConcurrencyLimit());
    }
    super.onLimitReached();
  }

  @Override
  protected void onAccessRejected(String msg) {
    throw new TaskRejectedException(msg);
  }
}
