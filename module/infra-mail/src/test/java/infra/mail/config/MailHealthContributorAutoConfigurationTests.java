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

package infra.mail.config;

import org.junit.jupiter.api.Test;

import infra.app.health.config.contributor.HealthContributorAutoConfiguration;
import infra.test.context.runner.ApplicationContextRunner;
import infra.test.context.runner.AutoConfigurations;
import infra.mail.health.MailHealthIndicator;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link MailHealthContributorAutoConfiguration}.
 *
 * @author Phillip Webb
 */
class MailHealthContributorAutoConfigurationTests {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(MailSenderAutoConfiguration.class,
                  MailHealthContributorAutoConfiguration.class, HealthContributorAutoConfiguration.class))
          .withPropertyValues("mail.host:smtp.example.com");

  @Test
  void runShouldCreateIndicator() {
    this.contextRunner.run((context) -> assertThat(context).hasSingleBean(MailHealthIndicator.class));
  }

  @Test
  void runWhenDisabledShouldNotCreateIndicator() {
    this.contextRunner.withPropertyValues("health.mail.enabled:false")
            .run((context) -> assertThat(context).doesNotHaveBean(MailHealthIndicator.class));
  }

}
