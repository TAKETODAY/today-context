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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Collections;
import java.util.Map;

import ch.qos.logback.classic.pattern.ThrowableProxyConverter;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.LoggingEvent;
import ch.qos.logback.core.Context;
import ch.qos.logback.core.ContextBase;
import infra.app.logging.structured.StructuredLogFormatter;
import infra.core.env.Environment;
import infra.test.mock.env.MockEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Tests for {@link StructuredLogEncoder}.
 *
 * @author Moritz Halbritter
 * @author Phillip Webb
 */
class StructuredLogEncoderTests extends AbstractStructuredLoggingTests {

  private StructuredLogEncoder encoder;

  private Context loggerContext;

  private MockEnvironment environment;

  @Override
  @BeforeEach
  void setUp() {
    super.setUp();
    this.environment = new MockEnvironment();
    this.loggerContext = new ContextBase();
    this.loggerContext.putObject(Environment.class.getName(), this.environment);
    this.encoder = new StructuredLogEncoder();
    this.encoder.setContext(this.loggerContext);
  }

  @Override
  @AfterEach
  void tearDown() {
    super.tearDown();
    this.encoder.stop();
  }

  @Test
  void supportsGelfWithTheDefaultCharsetAndNoFraming() {
    this.encoder.setFormat("gelf");
    this.encoder.setCharset(null);
    this.encoder.start();
    LoggingEvent event = new LoggingEvent();
    event.setLevel(ch.qos.logback.classic.Level.INFO);
    event.setMessage("ready — 测试");
    event.setMDCPropertyMap(Collections.emptyMap());

    assertThat(deserialize(encode(event))).containsEntry("version", "1.1")
            .containsEntry("short_message", "ready — 测试");
    assertThat(this.encoder.headerBytes()).isNull();
    assertThat(this.encoder.footerBytes()).isNull();
  }

  @Test
  void requiresAFormatAndAnEnvironmentBeforeStarting() {
    assertThatIllegalStateException().isThrownBy(this.encoder::start).withMessage("Format has not been set");
    StructuredLogEncoder encoderWithoutEnvironment = new StructuredLogEncoder();
    encoderWithoutEnvironment.setFormat("ecs");
    encoderWithoutEnvironment.setContext(new ContextBase());

    assertThatIllegalStateException().isThrownBy(encoderWithoutEnvironment::start)
            .withMessage("Unable to find Infra Environment in logger context");
    assertThat(encoderWithoutEnvironment.isStarted()).isFalse();
  }

  @Test
  void shouldSupportEcsCommonFormat() {
    this.encoder.setFormat("ecs");
    this.encoder.start();
    LoggingEvent event = createEvent();
    event.setMDCPropertyMap(Collections.emptyMap());
    String json = encode(event);
    Map<String, Object> deserialized = deserialize(json);
    assertThat(deserialized).containsKey("ecs.version");
  }

  @Test
  void shouldSupportLogstashCommonFormat() {
    this.encoder.setFormat("logstash");
    this.encoder.start();
    LoggingEvent event = createEvent();
    event.setMDCPropertyMap(Collections.emptyMap());
    String json = encode(event);
    Map<String, Object> deserialized = deserialize(json);
    assertThat(deserialized).containsKey("@version");
  }

  @Test
  void shouldSupportCustomFormat() {
    this.encoder.setFormat(CustomLogbackStructuredLoggingFormatter.class.getName());
    this.encoder.start();
    LoggingEvent event = createEvent();
    event.setMDCPropertyMap(Collections.emptyMap());
    String format = encode(event);
    assertThat(format).isEqualTo("custom-format");
  }

  @Test
  void shouldInjectCustomFormatConstructorParameters() {
    this.environment.setProperty("app.pid", "42");
    this.encoder.setFormat(CustomLogbackStructuredLoggingFormatterWithInjection.class.getName());
    this.encoder.start();
    LoggingEvent event = createEvent();
    event.setMDCPropertyMap(Collections.emptyMap());
    String format = encode(event);
    assertThat(format).isEqualTo("custom-format-with-injection pid=42 hasThrowableProxyConverter=true");
  }

  @Test
  void shouldCheckTypeArgument() {
    assertThatIllegalArgumentException().isThrownBy(() -> {
      this.encoder.setFormat(CustomLogbackStructuredLoggingFormatterWrongType.class.getName());
      this.encoder.start();
    }).withMessageContaining("must be ch.qos.logback.classic.spi.ILoggingEvent but was java.lang.String");
  }

  @Test
  void shouldCheckTypeArgumentWithRawType() {
    assertThatIllegalArgumentException().isThrownBy(() -> {
      this.encoder.setFormat(CustomLogbackStructuredLoggingFormatterRawType.class.getName());
      this.encoder.start();
    }).withMessageContaining("must be ch.qos.logback.classic.spi.ILoggingEvent but was null");
  }

  @Test
  void shouldFailIfNoCommonOrCustomFormatIsSet() {
    assertThatIllegalArgumentException().isThrownBy(() -> {
              this.encoder.setFormat("does-not-exist");
              this.encoder.start();
            })
            .withMessageContaining(
                    "Unknown format 'does-not-exist'. Values can be a valid fully-qualified class name or one of the common formats: [ecs, gelf, logstash]");
  }

  private String encode(LoggingEvent event) {
    return new String(this.encoder.encode(event), StandardCharsets.UTF_8);
  }

  static final class CustomLogbackStructuredLoggingFormatter implements StructuredLogFormatter<ILoggingEvent> {

    @Override
    public String format(ILoggingEvent event) {
      return "custom-format";
    }

  }

  static final class CustomLogbackStructuredLoggingFormatterWithInjection
          implements StructuredLogFormatter<ILoggingEvent> {

    private final Environment environment;

    private final ThrowableProxyConverter throwableProxyConverter;

    CustomLogbackStructuredLoggingFormatterWithInjection(Environment environment,
            ThrowableProxyConverter throwableProxyConverter) {
      this.environment = environment;
      this.throwableProxyConverter = throwableProxyConverter;
    }

    @Override
    public String format(ILoggingEvent event) {
      boolean hasThrowableProxyConverter = this.throwableProxyConverter != null;
      return "custom-format-with-injection pid=" + this.environment.getProperty("app.pid")
              + " hasThrowableProxyConverter=" + hasThrowableProxyConverter;
    }

  }

  static final class CustomLogbackStructuredLoggingFormatterWrongType implements StructuredLogFormatter<String> {

    @Override
    public String format(String event) {
      return event;
    }

  }

  @SuppressWarnings("rawtypes")
  static final class CustomLogbackStructuredLoggingFormatterRawType implements StructuredLogFormatter {

    @Override
    public String format(Object event) {
      return "";
    }

  }

}
