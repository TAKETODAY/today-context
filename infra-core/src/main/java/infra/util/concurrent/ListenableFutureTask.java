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

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;
import java.util.concurrent.Callable;
import java.util.concurrent.Executor;
import java.util.concurrent.FutureTask;
import java.util.concurrent.RunnableFuture;

import infra.util.Assert;

/**
 * A cancellable asynchronous computation.
 * <p>
 * This class provides a base
 * implementation of {@link Future}, with methods to start and cancel
 * a computation, query to see if the computation is complete, and
 * retrieve the result of the computation.  The result can only be
 * retrieved when the computation has completed; the {@code get}
 * methods will block if the computation has not yet completed.  Once
 * the computation has completed, the computation cannot be restarted
 * or canceled.
 *
 * <p>A {@code FutureTask} can be used to wrap a {@link Callable} or
 * {@link Runnable} object. Because {@code FutureTask} implements
 * {@code Runnable}, a {@code FutureTask} can be submitted to an
 * {@link Executor} for execution.
 *
 * <p>In addition to serving as a standalone class, this class provides
 * {@code protected} functionality that may be useful when creating
 * customized task classes.
 *
 * @param <V> the result type returned by this Future's {@code get} method
 * @author Doug Lea
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see FutureTask
 * @since 1.0
 */
public class ListenableFutureTask<V extends @Nullable Object> extends AbstractFuture<V> implements RunnableFuture<V> {

  /** The underlying callable; nulled out after running */
  private @Nullable Callable<V> task;

  /** The thread running the callable; CASed during run() */
  private volatile @Nullable Thread runner;

  /**
   * Create a new {@code ListenableFutureTask} that will, upon running,
   * execute the given {@link Callable}.
   *
   * @param task the callable task
   * @param executor The {@link Executor} which is used to notify the {@code Future} once it is complete.
   */
  ListenableFutureTask(@Nullable Executor executor, Callable<V> task) {
    super(executor);
    Assert.notNull(task, "task is required");
    this.task = task;
  }

  @Override
  public void run() {
    if (state == NEW && RUNNER.compareAndSet(this, null, Thread.currentThread())) {
      try {
        Callable<V> c = task;
        if (c != null && state == NEW) {
          V result;
          boolean ran;
          try {
            result = c.call();
            ran = true;
          }
          catch (Throwable ex) {
            result = null;
            ran = false;
            tryFailure(ex);
          }
          if (ran) {
            trySuccess(result);
          }
        }
      }
      finally {
        // runner must be non-null until state is settled to
        // prevent concurrent calls to run()
        runner = null;
        // state must be re-read after nulling runner to prevent
        // leaked interrupts
        int s = state;
        if (s >= INTERRUPTING) {
          handlePossibleCancellationInterrupt(s);
        }
      }
    }
  }

  @Override
  protected void done() {
    super.done();
    task = null;        // to reduce footprint
  }

  @Override
  protected final void interruptTask() {
    try {
      Thread t = runner;
      if (t != null) {
        t.interrupt();
      }
    }
    finally { // final state
      super.interruptTask();
    }
  }

  /**
   * Ensures that any interrupt from a possible cancel(true) is only
   * delivered to a task while in run or runAndReset.
   */
  private void handlePossibleCancellationInterrupt(int s) {
    // It is possible for our interrupter to stall before getting a
    // chance to interrupt us.  Let's spin-wait patiently.
    if (s == INTERRUPTING) {
      while (state == INTERRUPTING) {
        Thread.yield(); // wait out pending interrupt
      }
    }
    // assert state == INTERRUPTED;

    // We want to clear any interrupt we may have received from
    // cancel(true).  However, it is permissible to use interrupts
    // as an independent mechanism for a task to communicate with
    // its caller, and there is no way to clear only the
    // cancellation interrupt.
    //
    // Thread.interrupted();
  }

  @Override
  protected String notCompletedString() {
    final Callable<?> task = this.task;
    return task == null ? "[Not completed]" : "[Not completed, task = %s]".formatted(task);
  }

  /**
   * Using internal listener notifying executor
   */
  protected ListenableFutureTask<V> execute() {
    executor.execute(this);
    return this;
  }

  //

  // VarHandle mechanics
  private static final VarHandle RUNNER;

  static {
    try {
      RUNNER = MethodHandles.lookup().findVarHandle(ListenableFutureTask.class, "runner", Thread.class);
    }
    catch (ReflectiveOperationException e) {
      throw new ExceptionInInitializerError(e);
    }
  }

}

