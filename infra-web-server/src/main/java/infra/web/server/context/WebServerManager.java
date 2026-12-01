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

package infra.web.server.context;

import java.util.function.Supplier;

import infra.beans.factory.support.StandardBeanFactory;
import infra.context.ApplicationContextException;
import infra.http.reactive.server.HttpHandler;
import infra.http.reactive.server.ServerHttpRequest;
import infra.http.reactive.server.ServerHttpResponse;
import infra.util.StringUtils;
import infra.web.server.MissingWebServerFactoryBeanException;
import infra.web.server.WebServer;
import infra.web.server.reactive.ReactiveWebServerFactory;
import reactor.core.publisher.Mono;

/**
 * Creates a reactive web server and defers {@link HttpHandler} resolution until
 * the lifecycle starts the server or, for a lazy factory, until a request arrives.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @author Andy Wilkinson
 * @since 1.0
 */
final class WebServerManager {

  private WebServerManager() {
  }

  static WebServerStartStopLifecycle createLifecycle(GenericWebServerApplicationContext context) {
    StandardBeanFactory beanFactory = context.getBeanFactory();
    // Use local beans only so a parent context cannot supply this server's factory or handler.
    String[] factoryNames = beanFactory.getBeanNamesForType(ReactiveWebServerFactory.class);
    if (factoryNames.length == 0) {
      throw new MissingWebServerFactoryBeanException(context.getClass(), ReactiveWebServerFactory.class);
    }
    if (factoryNames.length > 1) {
      throw new ApplicationContextException("Unable to start reactive web server due to multiple ReactiveWebServerFactory beans : "
              + StringUtils.arrayToCommaDelimitedString(factoryNames));
    }
    String factoryName = factoryNames[0];
    ReactiveWebServerFactory factory = beanFactory.getBean(factoryName, ReactiveWebServerFactory.class);
    boolean lazyInit = beanFactory.containsBeanDefinition(factoryName)
            && beanFactory.getBeanDefinition(factoryName).isLazyInit();
    var handler = new DelayedInitializationHttpHandler(() -> getHttpHandler(beanFactory), lazyInit);
    WebServer webServer = factory.createWebServer(handler);
    return new WebServerStartStopLifecycle(context, webServer, handler::initializeHandler);
  }

  private static HttpHandler getHttpHandler(StandardBeanFactory beanFactory) {
    String[] names = beanFactory.getBeanNamesForType(HttpHandler.class);
    if (names.length == 0) {
      throw new ApplicationContextException("Unable to start reactive web server due to missing HttpHandler bean.");
    }
    if (names.length > 1) {
      throw new ApplicationContextException("Unable to start reactive web server due to multiple HttpHandler beans : "
              + StringUtils.arrayToCommaDelimitedString(names));
    }
    return beanFactory.getBean(names[0], HttpHandler.class);
  }

  /**
   * A delayed {@link HttpHandler} that doesn't initialize things too early.
   */
  private static final class DelayedInitializationHttpHandler implements HttpHandler {

    private final Supplier<HttpHandler> handlerSupplier;

    private final boolean lazyInit;

    volatile HttpHandler delegate = this::handleUninitialized;

    private DelayedInitializationHttpHandler(Supplier<HttpHandler> handlerSupplier, boolean lazyInit) {
      this.handlerSupplier = handlerSupplier;
      this.lazyInit = lazyInit;
    }

    private Mono<Void> handleUninitialized(ServerHttpRequest request, ServerHttpResponse response) {
      throw new IllegalStateException("The HttpHandler has not yet been initialized");
    }

    @Override
    public Mono<Void> handle(ServerHttpRequest request, ServerHttpResponse response) {
      return delegate.handle(request, response);
    }

    void initializeHandler() {
      this.delegate = lazyInit ? new LazyHttpHandler(handlerSupplier) : handlerSupplier.get();
    }

  }

  /**
   * {@link HttpHandler} that initializes its delegate on first request.
   */
  private static final class LazyHttpHandler implements HttpHandler {

    private final Mono<HttpHandler> delegate;

    private LazyHttpHandler(Supplier<HttpHandler> handlerSupplier) {
      this.delegate = Mono.fromSupplier(handlerSupplier);
    }

    @Override
    public Mono<Void> handle(ServerHttpRequest request, ServerHttpResponse response) {
      return delegate.flatMap(handler -> handler.handle(request, response));
    }

  }

}
