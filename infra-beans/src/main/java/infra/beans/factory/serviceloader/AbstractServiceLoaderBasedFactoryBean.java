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

package infra.beans.factory.serviceloader;

import org.jspecify.annotations.Nullable;

import java.util.ServiceLoader;

import infra.beans.factory.config.AbstractFactoryBean;
import infra.util.Assert;

/**
 * Abstract base class for FactoryBeans operating on the
 * JDK 1.6 {@link java.util.ServiceLoader} facility.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see java.util.ServiceLoader
 * @since 1.0
 */
public abstract class AbstractServiceLoaderBasedFactoryBean extends AbstractFactoryBean<Object> {

  private @Nullable Class<?> serviceType;

  /**
   * Specify the desired service type (typically the service's public API).
   */
  public void setServiceType(@Nullable Class<?> serviceType) {
    this.serviceType = serviceType;
  }

  /**
   * Return the desired service type.
   */
  public @Nullable Class<?> getServiceType() {
    return this.serviceType;
  }

  /**
   * Delegates to {@link #getObjectToExpose(java.util.ServiceLoader)}.
   *
   * @return the object to expose
   */
  @Override
  protected Object createBeanInstance() {
    Assert.notNull(getServiceType(), "Property 'serviceType' is required");
    return getObjectToExpose(ServiceLoader.load(getServiceType(), beanClassLoader));
  }

  /**
   * Determine the actual object to expose for the given ServiceLoader.
   * <p>Left to concrete subclasses.
   *
   * @param serviceLoader the ServiceLoader for the configured service class
   * @return the object to expose
   */
  protected abstract Object getObjectToExpose(ServiceLoader<?> serviceLoader);

}
