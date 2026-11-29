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

package infra.aop.framework.autoproxy.target;

import org.jspecify.annotations.Nullable;

import java.util.HashMap;

import infra.aop.AopInfrastructureBean;
import infra.aop.TargetSource;
import infra.aop.framework.autoproxy.TargetSourceCreator;
import infra.aop.target.AbstractBeanFactoryTargetSource;
import infra.beans.factory.BeanFactory;
import infra.beans.factory.BeanFactoryAware;
import infra.beans.factory.DisposableBean;
import infra.beans.factory.config.BeanDefinition;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.beans.factory.support.AbstractBeanFactory;
import infra.beans.factory.support.GenericBeanDefinition;
import infra.beans.factory.support.StandardBeanFactory;
import infra.logging.Logger;
import infra.logging.LoggerFactory;
import infra.util.Assert;

/**
 * Convenient superclass for {@link TargetSourceCreator}
 * implementations that require creating multiple instances of a prototype bean.
 *
 * <p>Uses an internal BeanFactory to manage the target instances,
 * copying the original bean definition to this internal factory.
 * This is necessary because the original BeanFactory will just
 * contain the proxy instance created through auto-proxying.
 *
 * <p>Requires running in an
 * {@link AbstractBeanFactory}.
 *
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see AbstractBeanFactoryTargetSource
 * @see AbstractBeanFactory
 * @since 1.0
 */
public abstract class AbstractBeanFactoryTargetSourceCreator implements TargetSourceCreator, BeanFactoryAware, DisposableBean {

  private static final Logger log = LoggerFactory.getLogger(AbstractBeanFactoryTargetSourceCreator.class);

  @Nullable
  private ConfigurableBeanFactory beanFactory;

  /** Internally used StandardBeanFactory instances, keyed by bean name. */
  private final HashMap<String, StandardBeanFactory> internalBeanFactories = new HashMap<>();

  @Override
  public final void setBeanFactory(BeanFactory beanFactory) {
    if (!(beanFactory instanceof ConfigurableBeanFactory)) {
      throw new IllegalStateException("Cannot do auto-TargetSource creation with a BeanFactory " +
              "that doesn't implement ConfigurableBeanFactory: " + beanFactory.getClass());
    }
    this.beanFactory = (ConfigurableBeanFactory) beanFactory;
  }

  /**
   * Return the BeanFactory that this TargetSourceCreators runs in.
   */
  @Nullable
  protected final BeanFactory getBeanFactory() {
    return this.beanFactory;
  }

  private ConfigurableBeanFactory getConfigurableBeanFactory() {
    Assert.state(this.beanFactory != null, "BeanFactory not set");
    return this.beanFactory;
  }
  //---------------------------------------------------------------------
  // Implementation of the TargetSourceCreator interface
  //---------------------------------------------------------------------

  @Override
  @Nullable
  public final TargetSource getTargetSource(Class<?> beanClass, String beanName) {
    AbstractBeanFactoryTargetSource targetSource = createBeanFactoryTargetSource(beanClass, beanName);
    if (targetSource == null) {
      return null;
    }

    if (log.isDebugEnabled()) {
      log.debug("Configuring AbstractBeanFactoryTargetSource: {}", targetSource);
    }

    StandardBeanFactory internalBeanFactory = getInternalBeanFactoryForBean(beanName);
    // We need to override just this bean definition, as it may reference other beans
    // and we're happy to take the parent's definition for those.
    // Always use prototype scope if demanded.
    BeanDefinition bd = getConfigurableBeanFactory().getMergedBeanDefinition(beanName);
    GenericBeanDefinition bdCopy = new GenericBeanDefinition(bd);
    if (isPrototypeBased()) {
      bdCopy.setScope(BeanDefinition.SCOPE_PROTOTYPE);
    }
    internalBeanFactory.registerBeanDefinition(beanName, bdCopy);

    // Complete configuring the PrototypeTargetSource.
    targetSource.setTargetBeanName(beanName);
    targetSource.setBeanFactory(internalBeanFactory);

    return targetSource;
  }

  /**
   * Return the internal BeanFactory to be used for the specified bean.
   *
   * @param beanName the name of the target bean
   * @return the internal BeanFactory to be used
   */
  protected StandardBeanFactory getInternalBeanFactoryForBean(String beanName) {
    synchronized(this.internalBeanFactories) {
      return this.internalBeanFactories.computeIfAbsent(
              beanName, name -> buildInternalBeanFactory(getConfigurableBeanFactory()));
    }
  }

  /**
   * Build an internal BeanFactory for resolving target beans.
   *
   * @param containingFactory the containing BeanFactory that originally defines the beans
   * @return an independent internal BeanFactory to hold copies of some target beans
   */
  protected StandardBeanFactory buildInternalBeanFactory(ConfigurableBeanFactory containingFactory) {
    // Set parent so that references (up container hierarchies) are correctly resolved.
    StandardBeanFactory internalBeanFactory = new StandardBeanFactory(containingFactory);

    // Required so that all BeanPostProcessors, Scopes, etc become available.
    internalBeanFactory.copyConfigurationFrom(containingFactory);

    // Filter out BeanPostProcessors that are part of the AOP infrastructure,
    // since those are only meant to apply to beans defined in the original factory.
    internalBeanFactory.getBeanPostProcessors().removeIf(beanPostProcessor ->
            beanPostProcessor instanceof AopInfrastructureBean);

    return internalBeanFactory;
  }

  /**
   * Destroys the internal BeanFactory on shutdown of the TargetSourceCreator.
   *
   * @see #getInternalBeanFactoryForBean
   */
  @Override
  public void destroy() {
    synchronized(this.internalBeanFactories) {
      for (StandardBeanFactory bf : this.internalBeanFactories.values()) {
        bf.destroySingletons();
      }
    }
  }

  //---------------------------------------------------------------------
  // Template methods to be implemented by subclasses
  //---------------------------------------------------------------------

  /**
   * Return whether this TargetSourceCreator is prototype-based.
   * The scope of the target bean definition will be set accordingly.
   * <p>Default is "true".
   *
   * @see BeanDefinition#isSingleton()
   */
  protected boolean isPrototypeBased() {
    return true;
  }

  /**
   * Subclasses must implement this method to return a new AbstractPrototypeTargetSource
   * if they wish to create a custom TargetSource for this bean, or {@code null} if they are
   * not interested it in, in which case no special target source will be created.
   * Subclasses should not call {@code setTargetBeanName} or {@code setBeanFactory}
   * on the AbstractPrototypeTargetSource: This class' implementation of
   * {@code getTargetSource()} will do that.
   *
   * @param beanClass the class of the bean to create a TargetSource for
   * @param beanName the name of the bean
   * @return the AbstractPrototypeBasedTargetSource, or {@code null} if we don't match this
   */
  @Nullable
  protected abstract AbstractBeanFactoryTargetSource createBeanFactoryTargetSource(Class<?> beanClass, String beanName);

}
