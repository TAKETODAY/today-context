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

import java.util.concurrent.ForkJoinPool;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ScheduledThreadPoolExecutor;
import java.util.concurrent.TimeUnit;

import infra.util.Assert;
import infra.util.InfraStrategies;

/**
 * A default implementation of the {@link Scheduler} interface that provides
 * task execution and scheduling capabilities using a combination of a
 * {@link ForkJoinPool} and a {@link ScheduledExecutorService}.
 *
 * <p>This class uses the common {@link ForkJoinPool} for immediate task execution
 * and a {@link ScheduledThreadPoolExecutor} for delayed task scheduling. The core
 * pool size for the scheduled thread pool can be configured via the system property
 * {@code infra.util.concurrent.Scheduler.poolSize}.
 *
 * <p>Delayed tasks execute directly on the scheduled thread pool and should avoid
 * long-running or blocking operations. The returned {@link ScheduledFuture}
 * tracks completion of the task itself, including failures and cancellation.
 *
 * <p><b>Configuration:</b>
 *
 * <p>The scheduled thread pool size can be customized by setting
 * the system property {@code infra.util.concurrent.Scheduler.poolSize}. If not
 * specified, the default value is {@code 1}. The value must be greater than zero
 * and is read when the scheduler is created.
 *
 * <p><b>Note:</b> This class is final and cannot be extended. It is designed to provide
 * a simple and efficient default implementation of the {@code Scheduler} interface.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @see Scheduler
 * @see ForkJoinPool
 * @see ScheduledThreadPoolExecutor
 * @since 1.0
 */
final class DefaultScheduler implements Scheduler {

  /**
   * The system property key used to configure the number of threads for the
   * scheduled thread pool in the {@link DefaultScheduler} class.
   *
   * <p>This property allows customization of the number of threads that
   * can be used by the scheduled thread pool. If this property is not set, the
   * default value of {@code 1} will be used.
   *
   * <p><b>Usage Example:</b>
   *
   * <p>To configure the scheduled thread pool size, you can set the system property before
   * initializing the scheduler:
   * <pre>{@code
   * System.setProperty(PoolSize, "5");
   * Scheduler scheduler = new DefaultScheduler();
   * }</pre>
   *
   * <p>In this example, the scheduled thread pool will be configured with
   * 5 threads.
   */
  static final String PoolSize = "infra.util.concurrent.Scheduler.poolSize";

  private final ForkJoinPool forkJoinPool = ForkJoinPool.commonPool();

  private final ScheduledExecutorService scheduledThreadPool;

  DefaultScheduler() {
    int poolSize = InfraStrategies.getInt(PoolSize, 1);
    Assert.isTrue(poolSize > 0, "Scheduler pool size must be greater than zero: " + poolSize);
    var threadFactory = new CustomizableThreadFactory("infra-scheduler-");
    threadFactory.setDaemon(true);
    var executor = new ScheduledThreadPoolExecutor(poolSize, threadFactory);
    executor.setRemoveOnCancelPolicy(true);
    this.scheduledThreadPool = executor;
  }

  @Override
  public void execute(Runnable command) {
    forkJoinPool.execute(command);
  }

  @Override
  public ScheduledFuture<?> schedule(Runnable command, long delay, TimeUnit unit) {
    return scheduledThreadPool.schedule(command, delay, unit);
  }

}
