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

package infra.scheduling.concurrent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.RejectedExecutionHandler;
import java.util.concurrent.RunnableScheduledFuture;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.ThreadFactory;

import infra.core.task.TaskRejectedException;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatObject;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class ThreadPoolTaskSchedulerConfigurationTests {

  private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

  private static final Duration INTERVAL = Duration.ofMillis(250);

  private final ThreadPoolTaskScheduler scheduler = new ThreadPoolTaskScheduler();

  @AfterEach
  void shutdown() {
    scheduler.destroy();
  }

  @Test
  void appliesPoolPoliciesBeforeInitializationAndUpdatesThemAtRuntime() {
    assertThatIllegalArgumentException().isThrownBy(() -> scheduler.setPoolSize(0));
    assertThatIllegalStateException().isThrownBy(scheduler::getScheduledExecutor)
            .withMessageContaining("not initialized");
    scheduler.setPoolSize(2);
    scheduler.setRemoveOnCancelPolicy(true);
    scheduler.setContinueExistingPeriodicTasksAfterShutdownPolicy(true);
    scheduler.setExecuteExistingDelayedTasksAfterShutdownPolicy(false);

    assertThat(scheduler.getPoolSize()).isEqualTo(2);
    assertThat(scheduler.getActiveCount()).isZero();
    assertThat(scheduler.isRemoveOnCancelPolicy()).isTrue();

    scheduler.initialize();
    var executor = scheduler.getScheduledThreadPoolExecutor();
    assertThat(executor.getCorePoolSize()).isEqualTo(2);
    assertThat(scheduler.isRemoveOnCancelPolicy()).isTrue();
    assertThat(executor.getContinueExistingPeriodicTasksAfterShutdownPolicy()).isTrue();
    assertThat(executor.getExecuteExistingDelayedTasksAfterShutdownPolicy()).isFalse();
    assertThat(scheduler.getPoolSize()).isZero();
    assertThat(scheduler.getActiveCount()).isZero();

    scheduler.setPoolSize(3);
    scheduler.setRemoveOnCancelPolicy(false);
    scheduler.setContinueExistingPeriodicTasksAfterShutdownPolicy(false);
    scheduler.setExecuteExistingDelayedTasksAfterShutdownPolicy(true);
    assertThat(executor.getCorePoolSize()).isEqualTo(3);
    assertThat(scheduler.isRemoveOnCancelPolicy()).isFalse();
    assertThat(executor.getContinueExistingPeriodicTasksAfterShutdownPolicy()).isFalse();
    assertThat(executor.getExecuteExistingDelayedTasksAfterShutdownPolicy()).isTrue();
  }

  @Test
  void translatesFixedRateAndFixedDelaySchedulesUsingTheConfiguredClock() {
    var executor = mock(ScheduledExecutorService.class);
    var custom = new ThreadPoolTaskScheduler() {
      @Override
      protected ScheduledExecutorService createExecutor(int size, ThreadFactory factory, RejectedExecutionHandler handler) {
        return executor;
      }
    };
    try {
      Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);
      custom.setClock(clock);
      custom.initialize();
      assertThat(custom.getClock()).isSameAs(clock);
      assertThatIllegalStateException().isThrownBy(custom::getScheduledThreadPoolExecutor)
              .withMessage("No ScheduledThreadPoolExecutor available");

      Runnable task = () -> { };
      Instant start = NOW.plusSeconds(2);
      ScheduledFuture<?> scheduled = mock(ScheduledFuture.class);
      given(executor.scheduleAtFixedRate(any(Runnable.class), eq(2_000_000_000L), eq(250_000_000L), eq(NANOSECONDS)))
              .willAnswer(call -> scheduled);
      given(executor.scheduleAtFixedRate(any(Runnable.class), eq(0L), eq(250_000_000L), eq(NANOSECONDS)))
              .willAnswer(call -> scheduled);
      given(executor.scheduleWithFixedDelay(any(Runnable.class), eq(2_000_000_000L), eq(250_000_000L), eq(NANOSECONDS)))
              .willAnswer(call -> scheduled);
      given(executor.scheduleWithFixedDelay(any(Runnable.class), eq(0L), eq(250_000_000L), eq(NANOSECONDS)))
              .willAnswer(call -> scheduled);

      assertThatObject(custom.scheduleAtFixedRate(task, start, INTERVAL)).isSameAs(scheduled);
      assertThatObject(custom.scheduleAtFixedRate(task, INTERVAL)).isSameAs(scheduled);
      assertThatObject(custom.scheduleWithFixedDelay(task, start, INTERVAL)).isSameAs(scheduled);
      assertThatObject(custom.scheduleWithFixedDelay(task, INTERVAL)).isSameAs(scheduled);
    }
    finally {
      custom.destroy();
    }
  }

  @Test
  void wrapsExecutorRejectionsAcrossSubmissionAndSchedulingMethods() {
    scheduler.initialize();
    scheduler.shutdown();
    Runnable task = () -> { };
    Callable<String> callable = () -> "result";
    Instant start = Instant.now();

    List<Runnable> submissions = List.of(
            () -> scheduler.execute(task),
            () -> scheduler.submit(task),
            () -> scheduler.submit(callable),
            () -> scheduler.schedule(task, trigger -> start),
            () -> scheduler.schedule(task, start),
            () -> scheduler.scheduleAtFixedRate(task, start, INTERVAL),
            () -> scheduler.scheduleAtFixedRate(task, INTERVAL),
            () -> scheduler.scheduleWithFixedDelay(task, start, INTERVAL),
            () -> scheduler.scheduleWithFixedDelay(task, INTERVAL));
    for (Runnable submission : submissions) {
      assertThatExceptionOfType(TaskRejectedException.class).isThrownBy(submission::run)
              .withCauseInstanceOf(RejectedExecutionException.class);
    }
  }

  @Test
  void decoratesNativeCallableAndPeriodicTasksWithoutChangingTheirFutureContracts() throws Exception {
    var decorated = new ThreadLocal<Boolean>();
    scheduler.setTaskDecorator(task -> () -> {
      decorated.set(true);
      try {
        task.run();
      }
      finally {
        decorated.remove();
      }
    });
    scheduler.initialize();
    var executor = scheduler.getScheduledThreadPoolExecutor();
    var callable = executor.schedule((Callable<Boolean>) decorated::get, 0, SECONDS);
    assertThat(callable.get(5, SECONDS)).isTrue();
    assertThat(callable.get()).isTrue();

    var periodicRun = new CompletableFuture<Boolean>();
    var periodic = scheduler.scheduleAtFixedRate(() -> periodicRun.complete(decorated.get()), Duration.ofDays(1));
    assertThat(periodicRun.get(5, SECONDS)).isTrue();
    assertThatObject(periodic).isInstanceOfSatisfying(RunnableScheduledFuture.class,
            future -> assertThat(future.isPeriodic()).isTrue());
    assertThat(periodic.cancel(false)).isTrue();
    assertThat(periodic.isCancelled()).isTrue();
  }

}
