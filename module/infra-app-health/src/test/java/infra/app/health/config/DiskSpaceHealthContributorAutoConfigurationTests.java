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

package infra.app.health.config;

import org.junit.jupiter.api.Test;

import infra.app.health.DiskSpaceHealthIndicator;
import infra.app.health.config.contributor.HealthContributorAutoConfiguration;
import infra.test.context.runner.ApplicationContextRunner;
import infra.test.context.runner.AutoConfigurations;
import infra.util.DataSize;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link DiskSpaceHealthContributorAutoConfiguration}.
 *
 * @author Phillip Webb
 * @author Stephane Nicoll
 */
class DiskSpaceHealthContributorAutoConfigurationTests {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(DiskSpaceHealthContributorAutoConfiguration.class,
                  HealthContributorAutoConfiguration.class));

  @Test
  void runShouldCreateIndicator() {
    this.contextRunner.run((context) -> assertThat(context).hasSingleBean(DiskSpaceHealthIndicator.class));
  }

  @Test
  void thresholdMustBePositive() {
    this.contextRunner.withPropertyValues("health.diskspace.threshold=-10MB")
            .run((context) -> assertThat(context).hasFailed()
                    .getFailure()
                    .rootCause()
                    .hasMessage("'threshold' must be greater than or equal to 0"));
  }

  @Test
  void thresholdCanBeCustomized() {
    this.contextRunner.withPropertyValues("health.diskspace.threshold=20MB").run((context) -> {
      assertThat(context).hasSingleBean(DiskSpaceHealthIndicator.class);
      assertThat(context.getBean(DiskSpaceHealthIndicator.class)).hasFieldOrPropertyWithValue("threshold",
              DataSize.ofMegabytes(20));
    });
  }

  @Test
  void runWhenPathDoesNotExistShouldCreateIndicator() {
    this.contextRunner.withPropertyValues("health.diskspace.path=does/not/exist")
            .run((context) -> assertThat(context).hasSingleBean(DiskSpaceHealthIndicator.class));
  }

  @Test
  void runWhenDisabledShouldNotCreateIndicator() {
    this.contextRunner.withPropertyValues("health.diskspace.enabled:false")
            .run((context) -> assertThat(context).doesNotHaveBean(DiskSpaceHealthIndicator.class));
  }

}
