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

package infra.app.logging;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import infra.app.logging.LoggingSystem.NoOpLoggingSystem;
import infra.app.logging.logback.LogbackLoggingSystem;
import infra.core.env.StandardEnvironment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Tests for {@link LoggingSystem}.
 *
 * @author Andy Wilkinson
 */
class LoggingSystemTests {

  private String previousLoggingSystem;

  @BeforeEach
  void captureSystemProperty() {
    this.previousLoggingSystem = System.getProperty(LoggingSystem.SYSTEM_PROPERTY);
  }

	@AfterEach
	void clearSystemProperty() {
    if (this.previousLoggingSystem == null) {
      System.clearProperty(LoggingSystem.SYSTEM_PROPERTY);
    }
    else {
      System.setProperty(LoggingSystem.SYSTEM_PROPERTY, this.previousLoggingSystem);
    }
	}

	@Test
	void logbackIsTheDefaultLoggingSystem() {
		System.clearProperty(LoggingSystem.SYSTEM_PROPERTY);
		assertThat(LoggingSystem.get(getClass().getClassLoader())).isInstanceOf(LogbackLoggingSystem.class);
	}

	@Test
	void loggingSystemCanBeDisabled() {
		System.setProperty(LoggingSystem.SYSTEM_PROPERTY, LoggingSystem.NONE);
		LoggingSystem loggingSystem = LoggingSystem.get(getClass().getClassLoader());
		assertThat(loggingSystem).isInstanceOf(NoOpLoggingSystem.class);
		loggingSystem.beforeInitialize();
		loggingSystem.setLogLevel("example", LogLevel.DEBUG);
		assertThat(loggingSystem.getLoggerConfigurations()).isEmpty();
		assertThat(loggingSystem.getLoggerConfiguration("example")).isNull();
	}

  @Test
  void explicitLoggingSystemReceivesTheProvidedClassLoader() {
    System.setProperty(LoggingSystem.SYSTEM_PROPERTY, StubLoggingSystem.class.getName());
    var loader = getClass().getClassLoader();

    assertThat(LoggingSystem.get(loader)).isInstanceOfSatisfying(StubLoggingSystem.class,
            system -> assertThat(system.classLoader).isSameAs(loader));
  }

  @Test
  void reportsAnUnknownLoggingSystemClass() {
    System.setProperty(LoggingSystem.SYSTEM_PROPERTY, "example.UnknownLoggingSystem");

    assertThatIllegalStateException().isThrownBy(() -> LoggingSystem.get(getClass().getClassLoader()))
            .withCauseInstanceOf(ClassNotFoundException.class);
  }

  @Test
  void exposesDefaultLoggingSystemCapabilities() {
    var system = new StubLoggingSystem();
    var environment = new StandardEnvironment();
    system.initialize(new LoggingStartupContext(environment), null, null);

    assertThat(system.getShutdownHandler()).isNull();
    assertThat(system.getSupportedLogLevels()).containsExactly(LogLevel.values());
    assertThat(system.getSystemProperties(environment)).isExactlyInstanceOf(LoggingSystemProperties.class);
    assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> system.setLogLevel("example", LogLevel.DEBUG));
  }

	@Test
	void getLoggerConfigurationIsUnsupported() {
		assertThatExceptionOfType(UnsupportedOperationException.class)
			.isThrownBy(() -> new StubLoggingSystem().getLoggerConfiguration("test-logger-name"));
	}

	@Test
	void listLoggerConfigurationsIsUnsupported() {
		assertThatExceptionOfType(UnsupportedOperationException.class)
			.isThrownBy(() -> new StubLoggingSystem().getLoggerConfigurations());
	}

	private static final class StubLoggingSystem extends LoggingSystem {

    private final ClassLoader classLoader;

    private StubLoggingSystem() {
      this(StubLoggingSystem.class.getClassLoader());
    }

    private StubLoggingSystem(ClassLoader classLoader) {
      this.classLoader = classLoader;
    }

		@Override
		public void beforeInitialize() {
			// Stub implementation
		}

	}

}
