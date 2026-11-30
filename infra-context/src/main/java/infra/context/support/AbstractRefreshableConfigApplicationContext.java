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

package infra.context.support;

import org.jspecify.annotations.Nullable;

import infra.beans.factory.BeanNameAware;
import infra.beans.factory.InitializingBean;
import infra.context.ApplicationContext;
import infra.core.env.Environment;
import infra.util.Assert;
import infra.util.StringUtils;

/**
 * {@link AbstractRefreshableApplicationContext} subclass that adds common handling
 * of specified config locations.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see #setConfigLocation
 * @see #setConfigLocations
 * @see #getDefaultConfigLocations
 * @since 1.0
 */
public abstract class AbstractRefreshableConfigApplicationContext extends AbstractRefreshableApplicationContext
        implements BeanNameAware, InitializingBean {

  private String @Nullable [] configLocations;

  private boolean setIdCalled = false;

  /**
   * Create a new AbstractRefreshableConfigApplicationContext with no parent.
   */
  public AbstractRefreshableConfigApplicationContext() { }

  /**
   * Create a new AbstractRefreshableConfigApplicationContext with the given parent context.
   *
   * @param parent the parent context
   */
  public AbstractRefreshableConfigApplicationContext(@Nullable ApplicationContext parent) {
    super(parent);
  }

  /**
   * Set the config locations for this application context in init-param style,
   * i.e. with distinct locations separated by commas, semicolons or whitespace.
   * <p>If not set, the implementation may use a default as appropriate.
   */
  public void setConfigLocation(String location) {
    setConfigLocations(StringUtils.tokenizeToStringArray(location, CONFIG_LOCATION_DELIMITERS));
  }

  /**
   * Set the config locations for this application context.
   * <p>If not set, the implementation may use a default as appropriate.
   */
  public void setConfigLocations(String @Nullable ... locations) {
    if (locations != null) {
      Assert.noNullElements(locations, "Config locations is required");
      this.configLocations = new String[locations.length];
      for (int i = 0; i < locations.length; i++) {
        this.configLocations[i] = resolvePath(locations[i]).trim();
      }
    }
    else {
      this.configLocations = null;
    }
  }

  /**
   * Return an array of resource locations, referring to the XML bean definition
   * files that this context should be built with. Can also include location
   * patterns, which will get resolved via a PatternResourceLoader.
   * <p>The default implementation returns {@code null}. Subclasses can override
   * this to provide a set of resource locations to load bean definitions from.
   *
   * @return an array of resource locations, or {@code null} if none
   * @see #getResources
   */
  protected String @Nullable [] getConfigLocations() {
    return (this.configLocations != null ? this.configLocations : getDefaultConfigLocations());
  }

  /**
   * Return the default config locations to use, for the case where no
   * explicit config locations have been specified.
   * <p>The default implementation returns {@code null},
   * requiring explicit config locations.
   *
   * @return an array of default config locations, if any
   * @see #setConfigLocations
   */
  protected String @Nullable [] getDefaultConfigLocations() {
    return null;
  }

  /**
   * Resolve the given path, replacing placeholders with corresponding
   * environment property values if necessary. Applied to config locations.
   *
   * @param path the original file path
   * @return the resolved file path
   * @see Environment#resolveRequiredPlaceholders(String)
   */
  protected String resolvePath(String path) {
    return getEnvironment().resolveRequiredPlaceholders(path);
  }

  @Override
  public void setId(String id) {
    super.setId(id);
    this.setIdCalled = true;
  }

  /**
   * Sets the id of this context to the bean name by default,
   * for cases where the context instance is itself defined as a bean.
   */
  @Override
  public void setBeanName(String name) {
    if (!this.setIdCalled) {
      super.setId(name);
      setDisplayName("ApplicationContext '" + name + "'");
    }
  }

  /**
   * Triggers {@link #refresh()} if not refreshed in the concrete context's
   * constructor already.
   */
  @Override
  public void afterPropertiesSet() {
    if (!isActive()) {
      refresh();
    }
  }

}

