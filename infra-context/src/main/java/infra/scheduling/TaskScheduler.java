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

package infra.scheduling;

import org.jspecify.annotations.Nullable;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.concurrent.ScheduledFuture;

import infra.core.task.TaskExecutor;
import infra.core.task.TaskRejectedException;
import infra.scheduling.concurrent.ThreadPoolTaskScheduler;
import infra.scheduling.support.CronTrigger;

/**
 * Task scheduler interface that abstracts the scheduling of
 * {@link Runnable Runnables} based on different kinds of triggers.
 *
 * <p>This interface is separate from {@link SchedulingTaskExecutor} since it
 * usually represents for a different kind of backend, i.e. a thread pool with
 * different characteristics and capabilities. Implementations may implement
 * both interfaces if they can handle both kinds of execution characteristics.
 *
 * <p>The 'default' implementation is {@link ThreadPoolTaskScheduler},
 * wrapping a native {@link java.util.concurrent.ScheduledExecutorService}
 * and adding extended trigger capabilities.
 *
 * <p>This interface is roughly equivalent to a JSR-236
 * {@code ManagedScheduledExecutorService} as supported in Jakarta EE
 * environments but aligned with  {@code TaskExecutor} model.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see TaskExecutor
 * @see java.util.concurrent.ScheduledExecutorService
 * @see ThreadPoolTaskScheduler
 * @since 1.0
 */
public interface TaskScheduler {

  /**
   * Return the clock to use for scheduling purposes.
   *
   * @see Clock#systemDefaultZone()
   */
  default Clock getClock() {
    return Clock.systemDefaultZone();
  }

  /**
   * Schedule the given {@link Runnable}, invoking it whenever the trigger
   * indicates a next execution time.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param trigger an implementation of the {@link Trigger} interface,
   * e.g. a {@link CronTrigger} object wrapping a cron expression
   * @return a {@link ScheduledFuture} representing pending completion of the task,
   * or {@code null} if the given Trigger object never fires (i.e. returns
   * {@code null} from {@link Trigger#nextExecution})
   * @throws TaskRejectedException if the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   * @see CronTrigger
   */
  @Nullable
  ScheduledFuture<?> schedule(Runnable task, Trigger trigger);

  /**
   * Schedule the given {@link Runnable}, invoking it at the specified execution time.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param startTime the desired execution time for the task
   * (if this is in the past, the task will be executed immediately, i.e. as soon as possible)
   * @return a {@link ScheduledFuture} representing pending completion of the task
   * @throws TaskRejectedException if the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   */
  ScheduledFuture<?> schedule(Runnable task, Instant startTime);

  /**
   * Schedule the given {@link Runnable}, invoking it at the specified execution time
   * and subsequently with the given period.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param startTime the desired first execution time for the task
   * (if this is in the past, the task will be executed immediately, i.e. as soon as possible)
   * @param period the interval between successive executions of the task
   * @return a {@link ScheduledFuture} representing pending completion of the task
   * @throws TaskRejectedException if  the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   */
  ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Instant startTime, Duration period);

  /**
   * Schedule the given {@link Runnable}, starting as soon as possible and
   * invoking it with the given period.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param period the interval between successive executions of the task
   * @return a {@link ScheduledFuture} representing pending completion of the task
   * @throws TaskRejectedException if the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   */
  ScheduledFuture<?> scheduleAtFixedRate(Runnable task, Duration period);

  /**
   * Schedule the given {@link Runnable}, starting as soon as possible and
   * invoking it with the given period.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param period the interval between successive executions of the task (in milliseconds)
   * @return a {@link ScheduledFuture} representing pending completion of the task
   * @throws TaskRejectedException if the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   */
  default ScheduledFuture<?> scheduleAtFixedRate(Runnable task, long period) {
    return scheduleAtFixedRate(task, Duration.ofMillis(period));
  }

  /**
   * Schedule the given {@link Runnable}, invoking it at the specified execution time
   * and subsequently with the given delay between the completion of one execution
   * and the start of the next.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param startTime the desired first execution time for the task
   * (if this is in the past, the task will be executed immediately, i.e. as soon as possible)
   * @param delay the delay between the completion of one execution and the start of the next
   * @return a {@link ScheduledFuture} representing pending completion of the task
   * @throws TaskRejectedException if the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   */
  ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Instant startTime, Duration delay);

  /**
   * Schedule the given {@link Runnable}, starting as soon as possible and invoking it with
   * the given delay between the completion of one execution and the start of the next.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param delay the delay between the completion of one execution and the start of the next
   * @return a {@link ScheduledFuture} representing pending completion of the task
   * @throws TaskRejectedException if the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   * @see #scheduleWithFixedDelay(Runnable, long)
   */
  ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, Duration delay);

  /**
   * Schedule the given {@link Runnable}, starting as soon as possible and invoking it with
   * the given delay between the completion of one execution and the start of the next.
   * <p>Execution will end once the scheduler shuts down or the returned
   * {@link ScheduledFuture} gets cancelled.
   *
   * @param task the Runnable to execute whenever the trigger fires
   * @param delay the delay between the completion of one execution and the start of the next
   * (in milliseconds)
   * @return a {@link ScheduledFuture} representing pending completion of the task
   * @throws TaskRejectedException if the given task was not accepted
   * for internal reasons (e.g. a pool overload handling policy or a pool shutdown in progress)
   */
  default ScheduledFuture<?> scheduleWithFixedDelay(Runnable task, long delay) {
    return scheduleWithFixedDelay(task, Duration.ofMillis(delay));
  }

}
