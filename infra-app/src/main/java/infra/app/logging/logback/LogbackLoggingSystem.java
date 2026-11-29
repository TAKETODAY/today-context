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

import org.jspecify.annotations.Nullable;
import org.slf4j.ILoggerFactory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.Marker;
import org.slf4j.bridge.SLF4JBridgeHandler;
import org.slf4j.helpers.SubstituteLoggerFactory;

import java.net.URL;
import java.security.CodeSource;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.logging.ConsoleHandler;
import java.util.logging.Handler;
import java.util.logging.LogManager;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.joran.JoranConfigurator;
import ch.qos.logback.classic.jul.LevelChangePropagator;
import ch.qos.logback.classic.spi.TurboFilterList;
import ch.qos.logback.classic.turbo.TurboFilter;
import ch.qos.logback.core.joran.spi.JoranException;
import ch.qos.logback.core.spi.FilterReply;
import ch.qos.logback.core.status.Status;
import ch.qos.logback.core.status.StatusUtil;
import ch.qos.logback.core.util.StatusPrinter2;
import infra.aot.AotDetector;
import infra.app.logging.AbstractLoggingSystem;
import infra.app.logging.LogFile;
import infra.app.logging.LogLevel;
import infra.app.logging.LoggerConfiguration;
import infra.app.logging.LoggingStartupContext;
import infra.app.logging.LoggingSystem;
import infra.app.logging.LoggingSystemFactory;
import infra.app.logging.LoggingSystemProperties;
import infra.beans.factory.aot.BeanFactoryInitializationAotContribution;
import infra.beans.factory.aot.BeanFactoryInitializationAotProcessor;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.core.Ordered;
import infra.core.annotation.Order;
import infra.core.env.ConfigurableEnvironment;
import infra.core.env.Environment;
import infra.core.io.ApplicationResourceLoader;
import infra.core.io.Resource;
import infra.lang.VisibleForTesting;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.StringUtils;

/**
 * {@link LoggingSystem} for <a href="https://logback.qos.ch">logback</a>.
 *
 * @author Phillip Webb
 * @author Dave Syer
 * @author Andy Wilkinson
 * @author Ben Hale
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class LogbackLoggingSystem extends AbstractLoggingSystem implements BeanFactoryInitializationAotProcessor {

  private static final String BRIDGE_HANDLER = "org.slf4j.bridge.SLF4JBridgeHandler";

  private static final String CONFIGURATION_FILE_PROPERTY = "logback.configurationFile";

  private static final LogLevels<Level> LEVELS = createLogLevels();

  @SuppressWarnings("deprecation")
  private static LogLevels<Level> createLogLevels() {
    LogLevels<Level> levels = new LogLevels<>();
    levels.map(LogLevel.TRACE, Level.TRACE);
    levels.map(LogLevel.TRACE, Level.ALL);
    levels.map(LogLevel.DEBUG, Level.DEBUG);
    levels.map(LogLevel.INFO, Level.INFO);
    levels.map(LogLevel.WARN, Level.WARN);
    levels.map(LogLevel.ERROR, Level.ERROR);
    levels.map(LogLevel.FATAL, Level.ERROR);
    levels.map(LogLevel.OFF, Level.OFF);
    return levels;
  }

  private static final TurboFilter SUPPRESS_ALL_FILTER = new TurboFilter() {

    @Override
    public FilterReply decide(Marker marker, ch.qos.logback.classic.Logger logger,
            Level level, String format, Object[] params, Throwable t) {
      return FilterReply.DENY;
    }

  };

  @VisibleForTesting
  final StatusPrinter2 statusPrinter = new StatusPrinter2();

  private boolean bridgeHandlerInstalled;

  public LogbackLoggingSystem(ClassLoader classLoader) {
    super(classLoader);
  }

  @Override
  public LoggingSystemProperties getSystemProperties(ConfigurableEnvironment environment) {
    return new LogbackLoggingSystemProperties(environment, getDefaultValueResolver(environment), null);
  }

  @Override
  protected String[] getStandardConfigLocations() {
    return new String[] { "logback-test.groovy", "logback-test.xml", "logback.groovy", "logback.xml" };
  }

  @Override
  public void beforeInitialize() {
    LoggerContext loggerContext = getLoggerContext();
    if (isAlreadyInitialized(loggerContext)) {
      return;
    }
    super.beforeInitialize();
    configureJdkLoggingBridgeHandler();
    loggerContext.getTurboFilterList().add(SUPPRESS_ALL_FILTER);
  }

  private void configureJdkLoggingBridgeHandler() {
    try {
      if (isBridgeJulIntoSlf4j()) {
        removeJdkLoggingBridgeHandler();
        SLF4JBridgeHandler.install();
        this.bridgeHandlerInstalled = true;
      }
    }
    catch (Throwable ex) {
      // Ignore. No java.util.logging bridge is installed.
    }
  }

  private boolean isBridgeJulIntoSlf4j() {
    return isBridgeHandlerAvailable() && isJulUsingASingleConsoleHandlerAtMost();
  }

  private boolean isBridgeHandlerAvailable() {
    return ClassUtils.isPresent(BRIDGE_HANDLER, getClassLoader());
  }

  private boolean isJulUsingASingleConsoleHandlerAtMost() {
    java.util.logging.Logger rootLogger = LogManager.getLogManager().getLogger("");
    Handler[] handlers = rootLogger.getHandlers();
    return handlers.length == 0 || (handlers.length == 1 && handlers[0] instanceof ConsoleHandler);
  }

  private void removeJdkLoggingBridgeHandler() {
    try {
      removeDefaultRootHandler();
      SLF4JBridgeHandler.uninstall();
    }
    catch (Throwable ex) {
      // Ignore and continue
    }
  }

  private void removeDefaultRootHandler() {
    try {
      java.util.logging.Logger rootLogger = LogManager.getLogManager().getLogger("");
      Handler[] handlers = rootLogger.getHandlers();
      if (handlers.length == 1 && handlers[0] instanceof ConsoleHandler) {
        rootLogger.removeHandler(handlers[0]);
      }
    }
    catch (Throwable ex) {
      // Ignore and continue
    }
  }

  @Override
  public void initialize(LoggingStartupContext startupContext, @Nullable String configLocation, @Nullable LogFile logFile) {
    LoggerContext loggerContext = getLoggerContext();
    putInitializationContextObjects(loggerContext, startupContext);
    if (isAlreadyInitialized(loggerContext)) {
      return;
    }

    if (!initializeFromAotGeneratedArtifactsIfPossible(startupContext, logFile)) {
      super.initialize(startupContext, configLocation, logFile);
    }
    loggerContext.getTurboFilterList().remove(SUPPRESS_ALL_FILTER);
    markAsInitialized(loggerContext);
    if (StringUtils.hasText(System.getProperty(CONFIGURATION_FILE_PROPERTY))) {
      getLogger(LogbackLoggingSystem.class.getName())
              .warn("Ignoring '{}' system property. Please use 'logging.config' instead.", CONFIGURATION_FILE_PROPERTY);
    }
  }

  private boolean initializeFromAotGeneratedArtifactsIfPossible(LoggingStartupContext startupContext, @Nullable LogFile logFile) {
    if (!AotDetector.useGeneratedArtifacts()) {
      return false;
    }
    if (startupContext != null) {
      Environment environment = startupContext.getEnvironment();
      Assert.state(environment != null, "'environment' is required");
      applySystemProperties(environment, logFile);
    }
    LoggerContext loggerContext = getLoggerContext();
    stopAndReset(loggerContext);
    withLoggingSuppressed(() -> putInitializationContextObjects(loggerContext, startupContext));
    SystemStatusListener.addTo(loggerContext);
    InfraJoranConfigurator configurator = new InfraJoranConfigurator(startupContext);
    configurator.setContext(loggerContext);
    boolean configuredUsingAotGeneratedArtifacts = configurator.configureUsingAotGeneratedArtifacts();
    if (configuredUsingAotGeneratedArtifacts) {
      reportConfigurationErrorsIfNecessary(loggerContext);
    }
    return configuredUsingAotGeneratedArtifacts;
  }

  @Override
  protected void loadDefaults(LoggingStartupContext startupContext, @Nullable LogFile logFile) {
    LoggerContext loggerContext = getLoggerContext();
    stopAndReset(loggerContext);
    withLoggingSuppressed(() -> {
      boolean debug = Boolean.getBoolean("logback.debug");
      putInitializationContextObjects(loggerContext, startupContext);
      SystemStatusListener.addTo(loggerContext, debug);
      Environment environment = startupContext.getEnvironment();
      // Apply system properties directly in case the same JVM runs multiple apps
      Assert.state(environment != null, "'environment' is required");
      new LogbackLoggingSystemProperties(environment, getDefaultValueResolver(environment), loggerContext::putProperty).apply(logFile);
      LogbackConfigurator configurator = (!debug) ? new LogbackConfigurator(loggerContext)
              : new DebugLogbackConfigurator(loggerContext);
      new DefaultLogbackConfiguration(logFile).apply(configurator);
      loggerContext.setPackagingDataEnabled(true);
      loggerContext.start();
    });
  }

  @Override
  protected void loadConfiguration(LoggingStartupContext context, String location, @Nullable LogFile logFile) {
    LoggerContext loggerContext = getLoggerContext();
    stopAndReset(loggerContext);
    withLoggingSuppressed(() -> {
      putInitializationContextObjects(loggerContext, context);
      if (context != null) {
        Environment environment = context.getEnvironment();
        Assert.state(environment != null, "'environment' is required");
        applySystemProperties(environment, logFile);
      }
      SystemStatusListener.addTo(loggerContext);
      try {
        Resource resource = ApplicationResourceLoader.of().getResource(location);
        configureByResourceUrl(context, loggerContext, resource.getURL());
      }
      catch (Exception ex) {
        throw new IllegalStateException("Could not initialize Logback logging from " + location, ex);
      }
    });
    reportConfigurationErrorsIfNecessary(loggerContext);
  }

  private void reportConfigurationErrorsIfNecessary(LoggerContext loggerContext) {
    StringBuilder errors = new StringBuilder();
    List<Throwable> suppressedExceptions = new ArrayList<>();
    for (Status status : loggerContext.getStatusManager().getCopyOfStatusList()) {
      if (status.getLevel() == Status.ERROR) {
        errors.append((!errors.isEmpty()) ? String.format("%n") : "");
        errors.append(status);
        if (status.getThrowable() != null) {
          suppressedExceptions.add(status.getThrowable());
        }
      }
    }

    if (errors.isEmpty()) {
      if (!StatusUtil.contextHasStatusListener(loggerContext)) {
        this.statusPrinter.printInCaseOfErrorsOrWarnings(loggerContext);
      }
      return;
    }
    IllegalStateException ex = new IllegalStateException(
            String.format("Logback configuration error detected: %n%s", errors));
    suppressedExceptions.forEach(ex::addSuppressed);
    throw ex;
  }

  private void configureByResourceUrl(LoggingStartupContext startupContext, LoggerContext loggerContext, URL url) throws JoranException {
    JoranConfigurator configurator = new InfraJoranConfigurator(startupContext);
    configurator.setContext(loggerContext);
    configurator.doConfigure(url);
  }

  private void stopAndReset(LoggerContext loggerContext) {
    loggerContext.stop();
    loggerContext.reset();
    if (isBridgeHandlerInstalled()) {
      addLevelChangePropagator(loggerContext);
    }
  }

  private boolean isBridgeHandlerInstalled() {
    if (!isBridgeHandlerAvailable()) {
      return false;
    }
    java.util.logging.Logger rootLogger = LogManager.getLogManager().getLogger("");
    Handler[] handlers = rootLogger.getHandlers();
    return handlers.length == 1 && handlers[0] instanceof SLF4JBridgeHandler;
  }

  private void addLevelChangePropagator(LoggerContext loggerContext) {
    LevelChangePropagator levelChangePropagator = new LevelChangePropagator();
    levelChangePropagator.setResetJUL(true);
    levelChangePropagator.setContext(loggerContext);
    loggerContext.addListener(levelChangePropagator);
  }

  @Override
  public void cleanup() {
    LoggerContext context = getLoggerContext();
    markAsUninitialized(context);
    super.cleanup();
    if (this.bridgeHandlerInstalled) {
      removeJdkLoggingBridgeHandler();
      this.bridgeHandlerInstalled = false;
    }
    context.getStatusManager().clear();
    context.getTurboFilterList().remove(SUPPRESS_ALL_FILTER);
  }

  @Override
  protected void reinitialize(LoggingStartupContext startupContext) {
    LoggerContext loggerContext = getLoggerContext();
    loggerContext.reset();
    loggerContext.getStatusManager().clear();
    loadConfiguration(startupContext, getSelfInitializationConfig(), null);
  }

  private void putInitializationContextObjects(LoggerContext loggerContext, LoggingStartupContext startupContext) {
    withLoggingSuppressed(
            () -> loggerContext.putObject(Environment.class.getName(), startupContext.getEnvironment()));
  }

  @Override
  public List<LoggerConfiguration> getLoggerConfigurations() {
    List<LoggerConfiguration> result = new ArrayList<>();
    for (var logger : getLoggerContext().getLoggerList()) {
      LoggerConfiguration configuration = getLoggerConfiguration(logger);
      if (configuration != null) {
        result.add(configuration);
      }
    }
    result.sort(createConfigurationComparator());
    return result;
  }

  @Nullable
  @Override
  public LoggerConfiguration getLoggerConfiguration(String loggerName) {
    String name = getLoggerName(loggerName);
    LoggerContext loggerContext = getLoggerContext();
    return getLoggerConfiguration(loggerContext.exists(name));
  }

  private String getLoggerName(@Nullable String name) {
    if (StringUtils.isEmpty(name) || Logger.ROOT_LOGGER_NAME.equals(name)) {
      return ROOT_LOGGER_NAME;
    }
    return name;
  }

  private @Nullable LoggerConfiguration getLoggerConfiguration(ch.qos.logback.classic.@Nullable Logger logger) {
    if (logger == null) {
      return null;
    }
    LogLevel level = LEVELS.convertNativeToSystem(logger.getLevel());
    LogLevel effectiveLevel = LEVELS.convertNativeToSystem(logger.getEffectiveLevel());
    String name = getLoggerName(logger.getName());
    return new LoggerConfiguration(name, level, effectiveLevel);
  }

  @Override
  public Set<LogLevel> getSupportedLogLevels() {
    return LEVELS.getSupported();
  }

  @Override
  public void setLogLevel(@Nullable String loggerName, LogLevel level) {
    var logger = getLogger(loggerName);
    if (logger != null) {
      logger.setLevel(LEVELS.convertSystemToNative(level));
    }
  }

  @Override
  public Runnable getShutdownHandler() {
    return () -> getLoggerContext().stop();
  }

  private ch.qos.logback.classic.Logger getLogger(@Nullable String name) {
    LoggerContext factory = getLoggerContext();
    return factory.getLogger(getLoggerName(name));
  }

  private LoggerContext getLoggerContext() {
    ILoggerFactory factory = getLoggerFactory();
    if (factory instanceof LoggerContext context) {
      return context;
    }
    throw new IllegalArgumentException(
            String.format("LoggerFactory is not a Logback LoggerContext but Logback is on "
                            + "the classpath. Either remove Logback or the competing "
                            + "implementation (%s loaded from %s). If you are using "
                            + "WebLogic you will need to add 'org.slf4j' to "
                            + "prefer-application-packages in WEB-INF/weblogic.xml",
                    factory.getClass(), getLocation(factory)));
  }

  private ILoggerFactory getLoggerFactory() {
    ILoggerFactory factory = LoggerFactory.getILoggerFactory();
    while (factory instanceof SubstituteLoggerFactory) {
      try {
        Thread.sleep(50);
      }
      catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
        throw new IllegalStateException("Interrupted while waiting for non-substitute logger factory", ex);
      }
      factory = LoggerFactory.getILoggerFactory();
    }
    return factory;
  }

  private Object getLocation(ILoggerFactory factory) {
    try {
      ProtectionDomain protectionDomain = factory.getClass().getProtectionDomain();
      CodeSource codeSource = protectionDomain.getCodeSource();
      if (codeSource != null) {
        return codeSource.getLocation();
      }
    }
    catch (SecurityException ex) {
      // Unable to determine location
    }
    return "unknown location";
  }

  private boolean isAlreadyInitialized(LoggerContext loggerContext) {
    return loggerContext.getObject(LoggingSystem.class.getName()) != null;
  }

  private void markAsInitialized(LoggerContext loggerContext) {
    loggerContext.putObject(LoggingSystem.class.getName(), new Object());
  }

  private void markAsUninitialized(LoggerContext loggerContext) {
    loggerContext.removeObject(LoggingSystem.class.getName());
  }

  @Override
  protected String getDefaultLogCorrelationPattern() {
    return "%correlationId";
  }

  @Override
  public BeanFactoryInitializationAotContribution processAheadOfTime(ConfigurableBeanFactory beanFactory) {
    String key = BeanFactoryInitializationAotContribution.class.getName();
    LoggerContext context = getLoggerContext();
    BeanFactoryInitializationAotContribution contribution = (BeanFactoryInitializationAotContribution) context
            .getObject(key);
    context.removeObject(key);
    return contribution;
  }

  private void withLoggingSuppressed(Runnable action) {
    TurboFilterList turboFilters = getLoggerContext().getTurboFilterList();
    turboFilters.add(SUPPRESS_ALL_FILTER);
    try {
      action.run();
    }
    finally {
      turboFilters.remove(SUPPRESS_ALL_FILTER);
    }
  }

  /**
   * {@link LoggingSystemFactory} that returns {@link LogbackLoggingSystem} if possible.
   */
  @Order(Ordered.LOWEST_PRECEDENCE)
  public static class Factory implements LoggingSystemFactory {

    private static final boolean PRESENT = ClassUtils.isPresent(
            "ch.qos.logback.classic.LoggerContext", Factory.class);

    @Nullable
    @Override
    public LoggingSystem getLoggingSystem(ClassLoader classLoader) {
      if (PRESENT) {
        return new LogbackLoggingSystem(classLoader);
      }
      return null;
    }

  }

}
