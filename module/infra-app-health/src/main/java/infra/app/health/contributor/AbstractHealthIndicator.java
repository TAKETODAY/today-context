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

package infra.app.health.contributor;

import org.jspecify.annotations.Nullable;

import java.util.function.Function;

import infra.util.Assert;
import infra.logging.Logger;
import infra.logging.LoggerFactory;
import infra.util.StringUtils;

/**
 * Base {@link HealthIndicator} implementations that encapsulates creation of
 * {@link Health} instance and error handling.
 * <p>
 * This implementation is only suitable if an {@link Exception} raised from
 * {@link #doHealthCheck(Health.Builder)} should create a {@link Status#DOWN} health
 * status.
 *
 * @author Christian Dupuis
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public abstract class AbstractHealthIndicator implements HealthIndicator {

  private static final @Nullable String NO_MESSAGE = null;

  private static final String DEFAULT_MESSAGE = "Health check failed";

  private final Logger logger = LoggerFactory.getLogger(getClass());

  private final Function<Exception, @Nullable String> healthCheckFailedMessage;

  /**
   * Create a new {@link AbstractHealthIndicator} instance with a default
   * {@code healthCheckFailedMessage}.
   */
  protected AbstractHealthIndicator() {
    this(NO_MESSAGE);
  }

  /**
   * Create a new {@link AbstractHealthIndicator} instance with a specific message to
   * log when the health check fails.
   *
   * @param healthCheckFailedMessage the message to log on health check failure
   */
  protected AbstractHealthIndicator(@Nullable String healthCheckFailedMessage) {
    this.healthCheckFailedMessage = (ex) -> healthCheckFailedMessage;
  }

  /**
   * Create a new {@link AbstractHealthIndicator} instance with a specific message to
   * log when the health check fails.
   *
   * @param healthCheckFailedMessage the message to log on health check failure
   */
  protected AbstractHealthIndicator(Function<Exception, @Nullable String> healthCheckFailedMessage) {
    Assert.notNull(healthCheckFailedMessage, "'healthCheckFailedMessage' is required");
    this.healthCheckFailedMessage = healthCheckFailedMessage;
  }

  @Override
  public final Health health() {
    Health.Builder builder = new Health.Builder();
    try {
      doHealthCheck(builder);
    }
    catch (Exception ex) {
      builder.down(ex);
    }
    logExceptionIfPresent(builder.getException());
    return builder.build();
  }

  private void logExceptionIfPresent(@Nullable Throwable throwable) {
    if (throwable != null && this.logger.isWarnEnabled()) {
      String message = (throwable instanceof Exception ex) ? this.healthCheckFailedMessage.apply(ex) : null;
      this.logger.warn(StringUtils.hasText(message) ? message : DEFAULT_MESSAGE, throwable);
    }
  }

  /**
   * Actual health check logic.
   *
   * @param builder the {@link Health.Builder} to report health status and details
   * @throws Exception any {@link Exception} that should create a {@link Status#DOWN}
   * system status.
   */
  protected abstract void doHealthCheck(Health.Builder builder) throws Exception;

}
