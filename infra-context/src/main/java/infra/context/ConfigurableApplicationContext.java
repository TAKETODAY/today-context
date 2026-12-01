/*
 * Copyright 2002-present the original author or authors.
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

package infra.context;

import org.jspecify.annotations.Nullable;

import java.util.concurrent.Executor;

import infra.beans.factory.config.BeanFactoryPostProcessor;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.context.event.ContextClosedEvent;
import infra.context.event.ContextRefreshedEvent;
import infra.core.conversion.ConversionService;
import infra.core.env.ConfigurableEnvironment;
import infra.core.io.DefaultResourceLoader;
import infra.core.io.ProtocolResolver;
import infra.core.metrics.ApplicationStartup;
import infra.core.task.TaskExecutor;

/**
 * SPI interface to be implemented by most if not all application contexts.
 * Provides facilities to configure an application context in addition
 * to the application context client methods in the
 * {@link infra.context.ApplicationContext} interface.
 *
 * <p>Configuration and lifecycle methods are encapsulated here to avoid
 * making them obvious to ApplicationContext client code. The present
 * methods should only be used by startup and shutdown code.
 *
 * @author Juergen Hoeller
 * @author Chris Beams
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface ConfigurableApplicationContext extends ApplicationContext, Lifecycle, AutoCloseable {

  /**
   * Any number of these characters are considered delimiters between
   * multiple context config paths in a single String value.
   */
  String CONFIG_LOCATION_DELIMITERS = ",; \t\n";

  /**
   * Name of the ConversionService bean in the factory.
   * If none is supplied, default conversion rules apply.
   *
   * @see ConversionService
   */
  String CONVERSION_SERVICE_BEAN_NAME = "conversionService";

  /**
   * Name of the LoadTimeWeaver bean in the factory. If such a bean is supplied,
   * the context will use a temporary ClassLoader for type matching, in order
   * to allow the LoadTimeWeaver to process all actual bean classes.
   *
   */
  String LOAD_TIME_WEAVER_BEAN_NAME = "loadTimeWeaver";

  /**
   * {@link Thread#getName() Name} of the {@linkplain #registerShutdownHook()
   * shutdown hook} thread: {@value}.
   *
   * @see #registerShutdownHook()
   */
  String SHUTDOWN_HOOK_THREAD_NAME = "ContextShutdownHook";

  /**
   * The name of the {@link Executor bootstrap executor} bean in the context.
   * If none is supplied, no background bootstrapping will be active.
   *
   * @see java.util.concurrent.Executor
   * @see TaskExecutor
   * @see ConfigurableBeanFactory#setBootstrapExecutor
   */
  String BOOTSTRAP_EXECUTOR_BEAN_NAME = "bootstrapExecutor";

  /**
   * Name of the {@link ApplicationStartup} bean in the factory: {@value}.
   *
   */
  String APPLICATION_STARTUP_BEAN_NAME = "applicationStartup";

  /**
   * Return the {@code Environment} for this application context in configurable
   * form, allowing for further customization.
   *
   */
  @Override
  ConfigurableEnvironment getEnvironment();

  /**
   * Get AbstractBeanFactory
   *
   * @return A bean factory
   */
  @Override
  ConfigurableBeanFactory getBeanFactory();

  /**
   * Add a new BeanFactoryPostProcessor that will get applied to the internal bean
   * factory of this application context on refresh, before any of the bean
   * definitions get evaluated. To be invoked during context configuration.
   *
   * @param postProcessor the factory processor to register
   */
  void addBeanFactoryPostProcessor(BeanFactoryPostProcessor postProcessor);

  /**
   * Set the unique id of this application context.
   *
   */
  void setId(String id);

  /**
   * Set the optional parent of this application context.
   * <p>If the parent is not available at construction time, set it during
   * context configuration, before {@link #refresh()}. Do not change the
   * parent once it has been set.
   *
   * @param parent the parent context, or {@code null} for a standalone context
   */
  void setParent(@Nullable ApplicationContext parent);

  /**
   * Set the {@code Environment} for this application context.
   *
   * @param environment the new environment
   */
  void setEnvironment(ConfigurableEnvironment environment);

  /**
   * Register the given protocol resolver with this application context,
   * allowing for additional resource protocols to be handled.
   * <p>Any such resolver will be invoked ahead of this context's standard
   * resolution rules. It may therefore also override any default rules.
   *
   */
  void addProtocolResolver(ProtocolResolver resolver);

  /**
   * Specify the ClassLoader to load class path resources and bean classes with.
   * <p>This context class loader will be passed to the internal bean factory.
   *
   * @see DefaultResourceLoader#DefaultResourceLoader(ClassLoader)
   */
  void setClassLoader(ClassLoader classLoader);

  /**
   * Load or refresh the persistent representation of the configuration, which
   * might be from Java-based configuration or some other format.
   * <p>As this is a startup method, it should destroy already created singletons
   * if it fails, to avoid dangling resources. In other words, after invocation
   * of this method, either all or no singletons at all should be instantiated.
   *
   * @throws ApplicationContextException if the bean factory could not be initialized
   * @throws IllegalStateException if already initialized and multiple refresh
   * attempts are not supported
   */
  void refresh() throws ApplicationContextException;

  /**
   * Pause all beans in this application context if necessary, and subsequently
   * restart all auto-startup beans, effectively restoring the lifecycle state
   * after {@link #refresh()} (typically after a preceding {@link #pause()} call
   * when a full {@link #start()} of even lazy-starting beans is to be avoided).
   *
   * @see #pause()
   * @see #start()
   * @see SmartLifecycle#isAutoStartup()
   */
  void restart();

  /**
   * Stop all beans in this application context unless they explicitly opt out of
   * pausing through {@link SmartLifecycle#isPausable()} returning {@code false}.
   *
   * @see #restart()
   * @see #stop()
   * @see SmartLifecycle#isPausable()
   */
  void pause();

  /**
   * Register a shutdown hook with the JVM runtime, closing this context
   * on JVM shutdown unless it has already been closed at that time.
   * <p>This method can be called multiple times. Only one shutdown hook
   * (at max) will be registered for each context instance.
   * <p>The {@linkplain Thread#getName() name} of the shutdown hook thread
   * should be {@link #SHUTDOWN_HOOK_THREAD_NAME}.
   *
   * @see java.lang.Runtime#addShutdownHook
   * @see #close()
   */
  void registerShutdownHook();

  /**
   * Close this application context, releasing all resources and locks that the
   * implementation might hold. This includes destroying all cached singleton beans.
   * <p>Note: Does <i>not</i> invoke {@code close} on a parent context;
   * parent contexts have their own, independent lifecycle.
   * <p>This method can be called multiple times without side effects: Subsequent
   * {@code close} calls on an already closed context will be ignored.
   */
  @Override
  void close();

  /**
   * Return whether this context has been closed already, that is,
   * whether {@link #close()} has been called on an active context
   * in order to initiate its shutdown.
   * <p>Note: This does not indicate whether context shutdown has completed.
   * Use {@link #isActive()} for differentiating between those scenarios:
   * a context becomes inactive once it has been fully shut down and the
   * original {@code close()} call has returned.
   *
   */
  boolean isClosed();

  /**
   * Add a new ApplicationListener that will be notified on context events
   * such as context refresh and context shutdown.
   * <p>Note that any ApplicationListener registered here will be applied
   * on refresh if the context is not active yet, or on the fly with the
   * current event multicaster in case of a context that is already active.
   *
   * @param listener the ApplicationListener to register
   * @see ContextRefreshedEvent
   * @see ContextClosedEvent
   */
  void addApplicationListener(ApplicationListener<?> listener);

  /**
   * Remove the given ApplicationListener from this context's set of listeners,
   * assuming it got registered via {@link #addApplicationListener} before.
   *
   * @param listener the ApplicationListener to deregister
   */
  void removeApplicationListener(ApplicationListener<?> listener);

  /**
   * Determine whether this application context is active, that is,
   * whether it has been refreshed at least once and has not been closed yet.
   *
   * @return whether the context is still active
   * @see #refresh()
   * @see #close()
   * @see #getBeanFactory()
   */
  boolean isActive();

  /**
   * Returns BootstrapContext
   *
   * @return Returns BootstrapContext
   */
  BootstrapContext getBootstrapContext();

  /**
   * Set the {@link ApplicationStartup} for this application context.
   * <p>This allows the application context to record metrics
   * during startup.
   *
   * @param applicationStartup the new context event factory
   */
  void setApplicationStartup(ApplicationStartup applicationStartup);

  /**
   * Return the {@link ApplicationStartup} for this application context.
   *
   */
  ApplicationStartup getApplicationStartup();

}
