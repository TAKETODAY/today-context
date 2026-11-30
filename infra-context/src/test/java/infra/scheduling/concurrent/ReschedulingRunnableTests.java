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

import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.Delayed;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeoutException;

import infra.util.ErrorHandler;

import static java.util.concurrent.TimeUnit.NANOSECONDS;
import static java.util.concurrent.TimeUnit.SECONDS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatObject;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class ReschedulingRunnableTests {

  private static final Instant NOW = Instant.parse("2026-01-01T00:00:00Z");

  private final Clock clock = Clock.fixed(NOW, ZoneOffset.UTC);

  private final ScheduledExecutorService executor = mock(ScheduledExecutorService.class);

  private final Runnable task = mock(Runnable.class);

  private final ErrorHandler errorHandler = mock(ErrorHandler.class);

  @Test
  void delegatesFutureOperationsAndComparesRemainingDelays() throws Exception {
    var runnable = new ReschedulingRunnable(task, context -> NOW.plusSeconds(3), clock, executor, errorHandler);
    ScheduledFuture<?> scheduled = mock(ScheduledFuture.class);
    given(executor.schedule(runnable, 3_000_000_000L, NANOSECONDS)).willAnswer(call -> scheduled);
    given(scheduled.getDelay(NANOSECONDS)).willReturn(3_000_000_000L);
    given(scheduled.get(1, SECONDS)).willThrow(new TimeoutException());
    given(scheduled.get()).willAnswer(call -> "completed");
    given(scheduled.cancel(true)).willReturn(true);

    assertThatObject(runnable.schedule()).isSameAs(runnable);
    assertThat(runnable.getDelay(NANOSECONDS)).isEqualTo(3_000_000_000L);
    assertThat(runnable.compareTo(runnable)).isZero();
    Delayed other = mock(Delayed.class);
    given(other.getDelay(NANOSECONDS)).willReturn(2_000_000_000L, 3_000_000_000L, 4_000_000_000L);
    assertThat(runnable.compareTo(other)).isPositive();
    assertThat(runnable.compareTo(other)).isZero();
    assertThat(runnable.compareTo(other)).isNegative();
    assertThatExceptionOfType(TimeoutException.class).isThrownBy(() -> runnable.get(1, SECONDS));
    assertThat(runnable.get()).isEqualTo("completed");
    assertThat(runnable.isDone()).isFalse();
    assertThat(runnable.cancel(true)).isTrue();
    given(scheduled.isCancelled()).willReturn(true);
    given(scheduled.isDone()).willReturn(true);
    assertThat(runnable.isCancelled()).isTrue();
    assertThat(runnable.isDone()).isTrue();
  }

  @Test
  void leavesTheExecutorUnusedWhenTheTriggerHasNoNextRun() {
    var runnable = new ReschedulingRunnable(task, context -> null, clock, executor, errorHandler);

    assertThatObject(runnable.schedule()).isNull();
    assertThatIllegalStateException().isThrownBy(runnable::isDone).withMessage("No scheduled future");
    then(executor).shouldHaveNoInteractions();
  }

}
