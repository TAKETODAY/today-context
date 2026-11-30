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

package infra.app.logging.logback;

import org.junit.jupiter.api.Test;

import java.io.File;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.encoder.PatternLayoutEncoder;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.Appender;
import ch.qos.logback.core.ConsoleAppender;
import ch.qos.logback.core.FileAppender;
import ch.qos.logback.core.encoder.Encoder;
import ch.qos.logback.core.joran.spi.JoranException;
import ch.qos.logback.core.rolling.RollingFileAppender;
import ch.qos.logback.core.rolling.RollingPolicy;
import ch.qos.logback.core.rolling.SizeAndTimeBasedRollingPolicy;
import infra.test.classpath.resources.ResourcePath;
import infra.test.classpath.resources.WithResource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for default Logback configuration provided by {@code base.xml}.
 *
 * @author Andy Wilkinson
 * @author Eddú Meléndez
 */
class LogbackConfigurationTests {

  private static final String CUSTOM_FILE_LOG_PATTERN = """
      <configuration>
        <property name="FILE_LOG_PATTERN" value="bar" />
        <include resource="infra/app/logging/logback/base.xml" />
      </configuration>
      """;

  @Test
  @WithResource(name = "logback.xml", content = """
      <configuration>
        <property name="CONSOLE_LOG_PATTERN" value="foo" />
        <include resource="infra/app/logging/logback/base.xml" />
      </configuration>
      """)
  void consolePatternCanBeOverridden(@ResourcePath("logback.xml") File configuration) throws JoranException {
    JoranConfigurator configurator = new JoranConfigurator();
    LoggerContext context = new LoggerContext();
    configurator.setContext(context);
    configurator.doConfigure(configuration);
    Appender<ILoggingEvent> appender = context.getLogger("ROOT").getAppender("CONSOLE");
    assertThat(appender).isInstanceOf(ConsoleAppender.class);
    Encoder<?> encoder = ((ConsoleAppender<?>) appender).getEncoder();
    assertThat(encoder).isInstanceOf(PatternLayoutEncoder.class);
    assertThat(((PatternLayoutEncoder) encoder).getPattern()).isEqualTo("foo");
  }

  @Test
  @WithResource(name = "logback.xml", content = CUSTOM_FILE_LOG_PATTERN)
  void filePatternCanBeOverridden(@ResourcePath("logback.xml") File configuration) throws JoranException {
    JoranConfigurator configurator = new JoranConfigurator();
    LoggerContext context = new LoggerContext();
    configurator.setContext(context);
    configurator.doConfigure(configuration);
    Appender<ILoggingEvent> appender = context.getLogger("ROOT").getAppender("FILE");
    assertThat(appender).isInstanceOf(FileAppender.class);
    Encoder<?> encoder = ((FileAppender<?>) appender).getEncoder();
    assertThat(encoder).isInstanceOf(PatternLayoutEncoder.class);
    assertThat(((PatternLayoutEncoder) encoder).getPattern()).isEqualTo("bar");
  }

  @Test
  @WithResource(name = "logback.xml", content = CUSTOM_FILE_LOG_PATTERN)
  void defaultRollingFileNamePattern(@ResourcePath("logback.xml") File configuration) throws JoranException {
    JoranConfigurator configurator = new JoranConfigurator();
    LoggerContext context = new LoggerContext();
    configurator.setContext(context);
    configurator.doConfigure(configuration);
    Appender<ILoggingEvent> appender = context.getLogger("ROOT").getAppender("FILE");
    assertThat(appender).isInstanceOf(RollingFileAppender.class);
    RollingPolicy rollingPolicy = ((RollingFileAppender<?>) appender).getRollingPolicy();
    String fileNamePattern = ((SizeAndTimeBasedRollingPolicy<?>) rollingPolicy).getFileNamePattern();
    assertThat(fileNamePattern).endsWith("infra-app.log.%d{yyyy-MM-dd}.%i.gz");
  }

  @Test
  @WithResource(name = "logback.xml", content = """
      <configuration>
        <property name="LOGBACK_ROLLINGPOLICY_FILE_NAME_PATTERN" value="my.log.%d{yyyyMMdd}.%i.gz" />
        <include resource="infra/app/logging/logback/base.xml" />
      </configuration>
      """)
  void customRollingFileNamePattern(@ResourcePath("logback.xml") File configuration) throws JoranException {
    JoranConfigurator configurator = new JoranConfigurator();
    LoggerContext context = new LoggerContext();
    configurator.setContext(context);
    configurator.doConfigure(configuration);
    Appender<ILoggingEvent> appender = context.getLogger("ROOT").getAppender("FILE");
    assertThat(appender).isInstanceOf(RollingFileAppender.class);
    RollingPolicy rollingPolicy = ((RollingFileAppender<?>) appender).getRollingPolicy();
    String fileNamePattern = ((SizeAndTimeBasedRollingPolicy<?>) rollingPolicy).getFileNamePattern();
    assertThat(fileNamePattern).endsWith("my.log.%d{yyyyMMdd}.%i.gz");
  }

}
