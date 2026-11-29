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

package infra.app.logging.java;

import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.LogManager;
import java.util.logging.Logger;

import infra.app.logging.AbstractLoggingSystem;
import infra.app.logging.LogFile;
import infra.app.logging.LogLevel;
import infra.app.logging.LoggerConfiguration;
import infra.app.logging.LoggingStartupContext;
import infra.app.logging.LoggingSystem;
import infra.app.logging.LoggingSystemFactory;
import infra.core.Ordered;
import infra.core.annotation.Order;
import infra.core.io.ApplicationResourceLoader;
import infra.core.io.Resource;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.StreamUtils;
import infra.util.StringUtils;

/**
 * {@link LoggingSystem} for {@link Logger java.util.logging}.
 *
 * @author Phillip Webb
 * @author Dave Syer
 * @author Andy Wilkinson
 * @author Ben Hale
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class JavaLoggingSystem extends AbstractLoggingSystem {

  private static final LogLevels<Level> LEVELS = new LogLevels<>();

  static {
    LEVELS.map(LogLevel.TRACE, Level.FINEST);
    LEVELS.map(LogLevel.DEBUG, Level.FINE);
    LEVELS.map(LogLevel.INFO, Level.INFO);
    LEVELS.map(LogLevel.WARN, Level.WARNING);
    LEVELS.map(LogLevel.ERROR, Level.SEVERE);
    LEVELS.map(LogLevel.FATAL, Level.SEVERE);
    LEVELS.map(LogLevel.OFF, Level.OFF);
  }

  private final Set<Logger> configuredLoggers = Collections.synchronizedSet(new HashSet<>());

  public JavaLoggingSystem(ClassLoader classLoader) {
    super(classLoader);
  }

  @Override
  protected String[] getStandardConfigLocations() {
    return new String[] { "logging.properties" };
  }

  @Override
  public void beforeInitialize() {
    super.beforeInitialize();
    Logger.getLogger("").setLevel(Level.SEVERE);
  }

  @Override
  protected void loadDefaults(LoggingStartupContext startupContext, @Nullable LogFile logFile) {
    if (logFile != null) {
      loadConfiguration(getPackagedConfigFile("logging-file.properties"), logFile);
    }
    else {
      loadConfiguration(getPackagedConfigFile("logging.properties"), null);
    }
  }

  @Override
  protected void loadConfiguration(LoggingStartupContext context, String location, @Nullable LogFile logFile) {
    loadConfiguration(location, logFile);
  }

  protected void loadConfiguration(String location, @Nullable LogFile logFile) {
    Assert.notNull(location, "Location is required");
    try {
      Resource resource = ApplicationResourceLoader.of().getResource(location);

      String config = StreamUtils.copyToString(resource.getInputStream());
      if (logFile != null) {
        config = config.replace("${LOG_FILE}", StringUtils.cleanPath(logFile.toString()));
      }
      LogManager.getLogManager().readConfiguration(new ByteArrayInputStream(config.getBytes()));
    }
    catch (Exception ex) {
      throw new IllegalStateException("Could not initialize Java logging from " + location, ex);
    }
  }

  @Override
  public Set<LogLevel> getSupportedLogLevels() {
    return LEVELS.getSupported();
  }

  @Override
  public void setLogLevel(@Nullable String loggerName, LogLevel level) {
    Logger logger = Logger.getLogger(loggerName(loggerName));
    if (logger != null) {
      this.configuredLoggers.add(logger);
      logger.setLevel(LEVELS.convertSystemToNative(level));
    }
  }

  @Override
  public List<LoggerConfiguration> getLoggerConfigurations() {
    ArrayList<LoggerConfiguration> result = new ArrayList<>();
    LogManager logManager = LogManager.getLogManager();
    Enumeration<String> names = logManager.getLoggerNames();
    while (names.hasMoreElements()) {
      Logger logger = logManager.getLogger(names.nextElement());
      if (logger != null) {
        result.add(getLoggerConfiguration(logger));
      }
    }
    result.sort(createConfigurationComparator());
    return Collections.unmodifiableList(result);
  }

  @Override
  public @Nullable LoggerConfiguration getLoggerConfiguration(String loggerName) {
    Logger logger = LogManager.getLogManager().getLogger(loggerName(loggerName));
    return logger != null ? getLoggerConfiguration(logger) : null;
  }

  private LoggerConfiguration getLoggerConfiguration(Logger logger) {
    LogLevel level = LEVELS.convertNativeToSystem(logger.getLevel());
    LogLevel effectiveLevel = LEVELS.convertNativeToSystem(getEffectiveLevel(logger));
    String name = StringUtils.isNotEmpty(logger.getName()) ? logger.getName() : ROOT_LOGGER_NAME;
    return new LoggerConfiguration(name, level, effectiveLevel);
  }

  private String loggerName(@Nullable String loggerName) {
    return (loggerName == null || ROOT_LOGGER_NAME.equals(loggerName)) ? "" : loggerName;
  }

  private Level getEffectiveLevel(Logger root) {
    Logger logger = root;
    while (logger.getLevel() == null) {
      logger = logger.getParent();
    }
    return logger.getLevel();
  }

  @Override
  public Runnable getShutdownHandler() {
    return () -> LogManager.getLogManager().reset();
  }

  @Override
  public void cleanup() {
    this.configuredLoggers.clear();
  }

  /**
   * {@link LoggingSystemFactory} that returns {@link JavaLoggingSystem} if possible.
   */
  @Order(Ordered.LOWEST_PRECEDENCE)
  public static class Factory implements LoggingSystemFactory {

    private static final boolean PRESENT = ClassUtils.isPresent(
            "java.util.logging.LogManager", Factory.class.getClassLoader());

    @Nullable
    @Override
    public LoggingSystem getLoggingSystem(ClassLoader classLoader) {
      if (PRESENT) {
        return new JavaLoggingSystem(classLoader);
      }
      return null;
    }

  }

}
