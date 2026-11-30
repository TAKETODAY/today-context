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

import java.time.Instant;

import infra.beans.factory.BeanFactory;
import infra.beans.factory.HierarchicalBeanFactory;
import infra.beans.factory.config.AutowireCapableBeanFactory;
import infra.beans.factory.config.ExpressionEvaluator;
import infra.core.env.Environment;
import infra.core.env.EnvironmentCapable;
import infra.core.io.PatternResourceLoader;
import infra.core.io.ResourceLoader;

/**
 * Central interface to provide configuration for an application.
 * This is read-only while the application is running, but may be
 * reloaded if the implementation supports this.
 *
 * <p>An ApplicationContext provides:
 * <ul>
 * <li>Bean factory methods for accessing application components.
 * Inherited from {@link BeanFactory}.
 * <li>The ability to load file resources in a generic fashion.
 * Inherited from the {@link ResourceLoader} interface.
 * <li>The ability to publish events to registered listeners.
 * Inherited from the {@link ApplicationEventPublisher} interface.
 * <li>The ability to resolve messages, supporting internationalization.
 * Inherited from the {@link MessageSource} interface.
 * <li>Inheritance from a parent context. Definitions in a descendant context
 * will always take priority.
 * </ul>
 *
 * <p>In addition to standard {@link BeanFactory}
 * lifecycle capabilities, ApplicationContext implementations detect and invoke
 * {@link ApplicationContextAware} beans as well as {@link ResourceLoaderAware},
 * {@link ApplicationEventPublisherAware} and {@link MessageSourceAware} beans.
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author TODAY
 * @see ConfigurableApplicationContext
 * @see BeanFactory
 * @see ResourceLoader
 * @since 1.0
 */
public interface ApplicationContext extends HierarchicalBeanFactory, MessageSource,
        ApplicationEventPublisher, PatternResourceLoader, EnvironmentCapable {

  /**
   * @see Environment
   */
  String APPLICATION_NAME = "app.name";

  /**
   * Get {@link Environment}
   *
   * @return {@link Environment}
   */
  @Override
  Environment getEnvironment();

  /**
   * Get the bean factory associated with this context.
   *
   * @return the bean factory for this context
   */
  BeanFactory getBeanFactory();

  /**
   * unwrap bean-factory to {@code requiredType}
   *
   * @throws IllegalArgumentException bean factory not a requiredType
   * @see #getBeanFactory()
   */
  <T> T unwrapFactory(Class<T> requiredType);

  /**
   * Get the context startup time stamp
   *
   * @return startup timestamp
   */
  Instant getStartupDate();

  /**
   * Get context's state
   *
   * @return context's state
   */
  State getState();

  /**
   * Return the unique id of this application context.
   *
   * @return the unique id of the context
   */
  String getId();

  /**
   * Return a name for the deployed application that this context belongs to.
   *
   * @return a name for the deployed application, or the empty String by default
   */
  String getApplicationName();

  /**
   * Return a friendly name for this context.
   *
   * @return a display name for this context (never {@code null})
   */
  String getDisplayName();

  /**
   * Return the parent context, or {@code null} if there is no parent
   * and this is the root of the context hierarchy.
   *
   * @return the parent context, or {@code null} if there is no parent
   */
  @Nullable
  ApplicationContext getParent();

  /**
   * Expose AutowireCapableBeanFactory functionality for this context.
   * <p>This is not typically used by application code, except for the purpose of
   * initializing bean instances that live outside of the application context,
   * applying the bean lifecycle (fully or partly) to them.
   * <p>Alternatively, the internal BeanFactory exposed by the
   * {@link ConfigurableApplicationContext} interface offers access to the
   * {@link AutowireCapableBeanFactory} interface too. The present method mainly
   * serves as a convenient, specific facility on the ApplicationContext interface.
   * <p><b>NOTE: this method will consistently throw IllegalStateException
   * after the application context has been closed.</b> In current Framework
   * versions, only refreshable application contexts behave that way;
   * all application context implementations will be required to comply.
   *
   * @return the AutowireCapableBeanFactory for this context
   * @throws IllegalStateException if the context does not support the
   * {@link AutowireCapableBeanFactory} interface, or does not hold an
   * autowire-capable bean factory yet (e.g. if {@code refresh()} has
   * never been called), or if the context has been closed already
   * @see ConfigurableApplicationContext#refresh()
   * @see ConfigurableApplicationContext#getBeanFactory()
   */
  AutowireCapableBeanFactory getAutowireCapableBeanFactory() throws IllegalStateException;

  /**
   * Return the ExpressionEvaluator of this context.
   *
   * @return the ExpressionEvaluator associated with this context
   */
  ExpressionEvaluator getExpressionEvaluator();

  enum State {

    /** context instantiated */
    NONE,
    /** context is loading */
    STARTING,
    /** context is started */
    STARTED,
    /** context failed to start */
    FAILED,
    /** context is closing */
    CLOSING,
    /** context is closed */
    CLOSED
  }

}
