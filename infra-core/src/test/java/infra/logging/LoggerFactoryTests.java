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

package infra.logging;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;

import infra.test.classpath.ClassPathExclusions;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 5.0 2025/11/7 21:36
 */
class LoggerFactoryTests {

  @Test
  void shouldGetLoggerByClass() {
    Logger logger = LoggerFactory.getLogger(LoggerFactoryTests.class);

    assertThat(logger).isNotNull();
    assertThat(logger.getName()).isEqualTo(LoggerFactoryTests.class.getName());
  }

  @Test
  void shouldGetLoggerByName() {
    String loggerName = "test.logger.name";
    Logger logger = LoggerFactory.getLogger(loggerName);

    assertThat(logger).isNotNull();
    assertThat(logger.getName()).isEqualTo(loggerName);
  }

  @Test
  void shouldReturnSameLoggerInstanceForSameName() {
    String loggerName = "test.same.instance";
    Logger logger1 = LoggerFactory.getLogger(loggerName);
    Logger logger2 = LoggerFactory.getLogger(loggerName);

    assertThat(logger1).isEqualTo(logger2);
    assertThat(logger1).isEqualTo(logger1);
    assertThat(logger1).isNotEqualTo(1);
  }

  @Test
  void shouldCreateSlf4jLoggerFactoryWhenAvailable() {
    Logger logger = LoggerFactory.getLogger("test.factory");

    assertThat(logger).isInstanceOf(Slf4jLogger.class);
  }

  @Test
  @ClassPathExclusions("slf4j-api-*.jar")
  void shouldFallBackToLog4j2WhenSlf4jIsAbsent() {
    assertThat(LoggerFactory.getLogger("test.fallback.log4j2")).isInstanceOf(Log4j2Logger.class);
  }

  @Test
  @ClassPathExclusions({ "slf4j-api-*.jar", "log4j-api-*.jar" })
  void shouldFallBackToJavaLoggingFactory() {
    Logger logger = LoggerFactory.getLogger("test.fallback");

    assertThat(logger).isInstanceOf(JavaLoggingLogger.class);
    assertThat(logger.getName()).isEqualTo("test.fallback");
  }

  @Test
  void usesAnExplicitLoggerFactoryBeforeDetectingBackends() throws Exception {
    withFactoryProperty(ConfiguredFactory.class.getName(), factory -> {
      Object logger = factory.getMethod("getLogger", String.class).invoke(null, "test.explicit");
      assertThat(logger.getClass().getName()).isEqualTo(NoOpLogger.class.getName());
    });
  }

  @Test
  void reportsAnInvalidFactoryAndStillDetectsTheDefaultBackend() throws Exception {
    var error = new ByteArrayOutputStream();
    PrintStream previous = System.err;
    try (var capture = new PrintStream(error, true, StandardCharsets.UTF_8)) {
      System.setErr(capture);
      withFactoryProperty("example.MissingLoggerFactory", factory -> {
        Object logger = factory.getMethod("getLogger", String.class).invoke(null, "test.fallback");
        assertThat(factory.getClassLoader().loadClass(Slf4jLogger.class.getName()).isInstance(logger)).isTrue();
      });
    }
    finally {
      System.setErr(previous);
    }
    assertThat(error.toString(StandardCharsets.UTF_8)).contains("Could not find valid log-type",
            LoggerFactory.LOG_TYPE_SYSTEM_PROPERTY, "example.MissingLoggerFactory");
  }

  private void withFactoryProperty(String value, FactoryAction action) throws Exception {
    String key = LoggerFactory.LOG_TYPE_SYSTEM_PROPERTY;
    URL[] locations = { LoggerFactory.class.getProtectionDomain().getCodeSource().getLocation(),
            getClass().getProtectionDomain().getCodeSource().getLocation() };
    String previous = System.setProperty(key, value);
    try (var loader = new URLClassLoader(locations, getClass().getClassLoader()) {
      @Override
      protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.startsWith("infra.logging.")) {
          Class<?> loaded = findLoadedClass(name);
          return loaded != null ? loaded : findClass(name);
        }
        return super.loadClass(name, resolve);
      }
    }) {
      action.run(loader.loadClass(LoggerFactory.class.getName()));
    }
    finally {
      if (previous != null) {
        System.setProperty(key, previous);
      }
      else {
        System.clearProperty(key);
      }
    }
  }

  @FunctionalInterface
  private interface FactoryAction {
    void run(Class<?> factory) throws Exception;
  }

  public static class ConfiguredFactory extends LoggerFactory {

    @Override
    protected Logger createLogger(String name) {
      return new NoOpLogger();
    }

  }

}
