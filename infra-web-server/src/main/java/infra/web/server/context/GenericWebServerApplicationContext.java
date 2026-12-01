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

package infra.web.server.context;

import org.jspecify.annotations.Nullable;

import infra.beans.factory.support.StandardBeanFactory;
import infra.context.ApplicationContextException;
import infra.context.WebEnvironment;
import infra.context.availability.AvailabilityChangeEvent;
import infra.context.availability.ReadinessState;
import infra.context.support.GenericApplicationContext;
import infra.core.env.ConfigurableEnvironment;
import infra.util.StringUtils;
import infra.web.context.StandardWebEnvironment;
import infra.web.server.GenericWebServerFactory;
import infra.web.server.MissingWebServerFactoryBeanException;
import infra.web.server.WebServer;

/**
 * An application context that manages an embedded web server. The environment's
 * web mode selects the server factory to use.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class GenericWebServerApplicationContext extends GenericApplicationContext implements ConfigurableWebServerApplicationContext {

  private @Nullable String serverNamespace;

  private volatile @Nullable WebServer webServer;

  /**
   * Create a new {@link GenericWebServerApplicationContext}.
   */
  public GenericWebServerApplicationContext() {
  }

  /**
   * Create a new {@link GenericWebServerApplicationContext} with the given
   * {@code StandardBeanFactory}.
   *
   * @param beanFactory the StandardBeanFactory instance to use for this context
   */
  public GenericWebServerApplicationContext(StandardBeanFactory beanFactory) {
    super(beanFactory);
  }

  @Override
  protected ConfigurableEnvironment createEnvironment() {
    return new StandardWebEnvironment();
  }

  private boolean isReactiveEnvironment() {
    return getEnvironment() instanceof WebEnvironment environment && environment.isReactive();
  }

  @Override
  protected void cancelRefresh(Throwable cause) {
    try {
      WebServer webServer = this.webServer;
      if (webServer != null) {
        try {
          webServer.stop();
        }
        catch (RuntimeException | Error ex) {
          if (ex != cause) {
            cause.addSuppressed(ex);
          }
        }
        try {
          destroyWebServer();
        }
        catch (RuntimeException | Error ex) {
          if (ex != cause) {
            cause.addSuppressed(ex);
          }
        }
      }
    }
    finally {
      super.cancelRefresh(cause);
    }
  }

  @Override
  protected void onRefresh() {
    super.onRefresh();
    try {
      if (webServer == null) {
        WebServerStartStopLifecycle lifecycle = isReactiveEnvironment()
                ? WebServerManager.createLifecycle(this)
                : new WebServerStartStopLifecycle(this, createWebServer());
        WebServer webServer = lifecycle.getWebServer();
        this.webServer = webServer;
        beanFactory.registerSingleton("webServerGracefulShutdown", new WebServerGracefulShutdownLifecycle(webServer));
        beanFactory.registerSingleton("webServerStartStop", lifecycle);
      }
    }
    catch (Throwable ex) {
      throw new ApplicationContextException("Unable to start web server", ex);
    }
  }

  @Override
  protected void doClose() {
    try {
      if (isActive()) {
        AvailabilityChangeEvent.publish(this, ReadinessState.REFUSING_TRAFFIC);
      }
    }
    finally {
      try {
        super.doClose();
      }
      finally {
        destroyWebServer();
      }
    }
  }

  private void destroyWebServer() {
    WebServer webServer = this.webServer;
    if (webServer != null) {
      this.webServer = null;
      webServer.destroy();
    }
  }

  /**
   * Create the embedded server for non-reactive web mode.
   *
   * @return the embedded web server
   */
  protected WebServer createWebServer() {
    return getWebServerFactory().createWebServer();
  }

  /**
   * Returns the {@link GenericWebServerFactory} that should be used to create the
   * embedded {@link WebServer}. By default, this method searches for a suitable bean in
   * the context itself.
   *
   * @return a {@link GenericWebServerFactory} (never {@code null})
   */
  private GenericWebServerFactory getWebServerFactory() {
    // Use bean names so that we don't consider the hierarchy
    var beanNames = beanFactory.getBeanNamesForType(GenericWebServerFactory.class);
    if (beanNames.length == 0) {
      throw new MissingWebServerFactoryBeanException(getClass(), GenericWebServerFactory.class);
    }
    if (beanNames.length > 1) {
      throw new ApplicationContextException("Unable to start WebServerApplicationContext due to multiple WebServerFactory beans : "
              + StringUtils.arrayToCommaDelimitedString(beanNames));
    }
    return beanFactory.getBean(beanNames[0], GenericWebServerFactory.class);
  }

  /**
   * Returns the {@link WebServer} owned by this context, or {@code null} before
   * creation or after destruction.
   *
   * @return the embedded web server
   */
  @Override
  public @Nullable WebServer getWebServer() {
    return this.webServer;
  }

  @Override
  public void setServerNamespace(@Nullable String serverNamespace) {
    this.serverNamespace = serverNamespace;
  }

  @Override
  public @Nullable String getServerNamespace() {
    return serverNamespace;
  }

}
