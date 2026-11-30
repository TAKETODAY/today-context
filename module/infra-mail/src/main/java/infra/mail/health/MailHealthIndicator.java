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

package infra.mail.health;

import infra.app.health.contributor.AbstractHealthIndicator;
import infra.app.health.contributor.Health;
import infra.app.health.contributor.HealthIndicator;
import infra.mail.javamail.JavaMailSenderImpl;
import infra.util.StringUtils;

/**
 * {@link HealthIndicator} for configured SMTP server(s).
 *
 * @author Johannes Edmeier
 * @author Scott Frederick
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public class MailHealthIndicator extends AbstractHealthIndicator {

  private final JavaMailSenderImpl mailSender;

  public MailHealthIndicator(JavaMailSenderImpl mailSender) {
    super("Mail health check failed");
    this.mailSender = mailSender;
  }

  @Override
  protected void doHealthCheck(Health.Builder builder) throws Exception {
    String host = this.mailSender.getHost();
    int port = this.mailSender.getPort();
    StringBuilder location = new StringBuilder((host != null) ? host : "");
    if (port != JavaMailSenderImpl.DEFAULT_PORT) {
      location.append(":").append(port);
    }
    if (StringUtils.isNotEmpty(location)) {
      builder.withDetail("location", location.toString());
    }
    this.mailSender.testConnection();
    builder.up();
  }

}
