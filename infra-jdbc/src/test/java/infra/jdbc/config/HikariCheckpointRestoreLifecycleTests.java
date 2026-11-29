/*
 * Copyright 2012-present the original author or authors.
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

package infra.jdbc.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.pool.HikariPool;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import javax.sql.DataSource;

import infra.context.ConfigurableApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link HikariCheckpointRestoreLifecycle}.
 *
 * @author Christoph Strobl
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0 2023/8/13 11:44
 */
class HikariCheckpointRestoreLifecycleTests {

  private final HikariCheckpointRestoreLifecycle lifecycle;

  private final HikariDataSource dataSource;

  private final ConfigurableApplicationContext applicationContext;

  HikariCheckpointRestoreLifecycleTests() {
    HikariConfig config = new HikariConfig();
    config.setAllowPoolSuspension(true);
    config.setJdbcUrl("jdbc:hsqldb:mem:test-" + UUID.randomUUID());
    config.setPoolName("lifecycle-tests");
    this.dataSource = new HikariDataSource(config);
    this.applicationContext = mock(ConfigurableApplicationContext.class);
    this.lifecycle = new HikariCheckpointRestoreLifecycle(this.dataSource, this.applicationContext);
  }

  @AfterEach
  void closeDataSource() {
    this.dataSource.close();
  }

  @Test
  void evictsConnectionsWithoutSuspendingAPoolThatDisallowsSuspension() {
    var config = new HikariConfig();
    config.setJdbcUrl("jdbc:hsqldb:mem:test-" + UUID.randomUUID());
    config.setMinimumIdle(0);
    try (var source = new HikariDataSource(config)) {
      var lifecycle = new HikariCheckpointRestoreLifecycle(source, null);

      lifecycle.stop();

      assertThat(source.getHikariPoolMXBean().getTotalConnections()).isZero();
      assertThat(lifecycle.isRunning()).isTrue();
    }
  }

  @Test
  void reportsAnUnexpectedFailureWhileWaitingForEviction() {
    var source = mock(HikariDataSource.class);
    var pool = mock(HikariPool.class);
    var failure = new IllegalStateException("pool unavailable");
    given(source.isRunning()).willReturn(true);
    given(source.isAllowPoolSuspension()).willReturn(false);
    given(source.getConnectionTimeout()).willReturn(5000L);
    given(source.getHikariPoolMXBean()).willReturn(pool).willThrow(failure);
    var lifecycle = new HikariCheckpointRestoreLifecycle(source, null);

    assertThatExceptionOfType(IllegalStateException.class).isThrownBy(lifecycle::stop)
            .withMessage("Failed to close Hikari connections")
            .satisfies(error -> assertThat(error).getRootCause().isSameAs(failure));
    then(pool).should().softEvictConnections();
  }

  @Test
  void startedWhenStartedShouldSucceed() {
    assertThat(this.lifecycle.isRunning()).isTrue();
    this.lifecycle.start();
    assertThat(this.lifecycle.isRunning()).isTrue();
  }

  @Test
  void stopWhenStoppedShouldSucceed() {
    assertThat(this.lifecycle.isRunning()).isTrue();
    this.lifecycle.stop();
    assertThat(this.dataSource.isRunning()).isFalse();
    assertThatNoException().isThrownBy(this.lifecycle::stop);
  }

  @Test
  void whenStoppedAndStartedDataSourceShouldPauseAndResume() {
    assertThat(this.lifecycle.isRunning()).isTrue();
    this.lifecycle.stop();
    assertThat(this.dataSource.isRunning()).isFalse();
    assertThat(this.dataSource.isClosed()).isFalse();
    assertThat(this.lifecycle.isRunning()).isFalse();
    assertThat(this.dataSource.getHikariPoolMXBean().getTotalConnections()).isZero();
    this.lifecycle.start();
    assertThat(this.dataSource.isRunning()).isTrue();
    assertThat(this.dataSource.isClosed()).isFalse();
    assertThat(this.lifecycle.isRunning()).isTrue();
  }

  @Test
  void whenDataSourceIsClosedThenStartShouldThrow() {
    this.dataSource.close();
    assertThatExceptionOfType(RuntimeException.class).isThrownBy(this.lifecycle::start);
  }

  @Test
  void whenApplicationContextIsClosedThenStopShouldNotSuspendPool() {
    given(this.applicationContext.isClosed()).willReturn(true);
    assertThat(this.lifecycle.isRunning()).isTrue();
    this.lifecycle.stop();
    assertThat(this.dataSource.isRunning()).isTrue();
  }

  @Test
  void startHasNoEffectWhenDataSourceIsNotAHikariDataSource() {
    HikariCheckpointRestoreLifecycle nonHikariLifecycle = new HikariCheckpointRestoreLifecycle(
            mock(DataSource.class), mock(ConfigurableApplicationContext.class));
    assertThat(nonHikariLifecycle.isRunning()).isFalse();
    nonHikariLifecycle.start();
    assertThat(nonHikariLifecycle.isRunning()).isFalse();
  }

  @Test
  void stopHasNoEffectWhenDataSourceIsNotAHikariDataSource() {
    HikariCheckpointRestoreLifecycle nonHikariLifecycle = new HikariCheckpointRestoreLifecycle(
            mock(DataSource.class), mock(ConfigurableApplicationContext.class));
    assertThat(nonHikariLifecycle.isRunning()).isFalse();
    nonHikariLifecycle.stop();
    assertThat(nonHikariLifecycle.isRunning()).isFalse();
  }

}
