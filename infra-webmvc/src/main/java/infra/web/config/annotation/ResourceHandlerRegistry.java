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

package infra.web.config.annotation;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;

import infra.beans.factory.BeanInitializationException;
import infra.context.ApplicationContext;
import infra.core.Ordered;
import infra.util.Assert;
import infra.web.HandlerMapping;
import infra.web.HttpRequestHandler;
import infra.web.NotFoundHandler;
import infra.web.accept.ContentNegotiationManager;
import infra.web.handler.SimpleUrlHandlerMapping;
import infra.web.resource.ResourceHttpRequestHandler;

/**
 * Stores registrations of resource handlers for serving static resources such
 * as images, css files and others through Web MVC including setting cache
 * headers optimized for efficient loading in a web browser. Resources can be
 * served out of locations under web application root, from the classpath, and
 * others.
 *
 * <p>To create a resource handler, use {@link #addResourceHandler(String...)}
 * providing the URL path patterns for which the handler should be invoked to
 * serve static resources (e.g. {@code "/resources/**"}).
 *
 * <p>Then use additional methods on the returned
 * {@link ResourceHandlerRegistration} to add one or more locations from which
 * to serve static content from (e.g. {{@code "/"},
 * {@code "classpath:/META-INF/public-web-resources/"}}) or to specify a cache
 * period for served resources.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class ResourceHandlerRegistry {

  private final ApplicationContext applicationContext;

  private final @Nullable ContentNegotiationManager contentNegotiationManager;

  private final List<ResourceHandlerRegistration> registrations = new ArrayList<>();

  private int order = Ordered.LOWEST_PRECEDENCE - 1;

  private @Nullable NotFoundHandler notFoundHandler;

  /**
   * Create a new resource handler registry for the given application context.
   *
   * @param context the application context
   */
  public ResourceHandlerRegistry(ApplicationContext context) {
    this(context, null);
  }

  /**
   * Create a new resource handler registry for the given application context.
   *
   * @param context the application context
   * @param contentNegotiationManager the content negotiation manager to use
   */
  public ResourceHandlerRegistry(ApplicationContext context, @Nullable ContentNegotiationManager contentNegotiationManager) {
    Assert.notNull(context, "ApplicationContext is required");
    this.applicationContext = context;
    this.contentNegotiationManager = contentNegotiationManager;
  }

  /**
   * Add a resource handler to serve static resources. The handler is invoked
   * for requests that match one of the specified URL path patterns.
   * <p>Patterns such as {@code "/static/**"} or {@code "/css/{filename:\\w+\\.css}"}
   * are supported.
   */
  public ResourceHandlerRegistration addResourceHandler(String... pathPatterns) {
    ResourceHandlerRegistration registration = new ResourceHandlerRegistration(pathPatterns);
    this.registrations.add(registration);
    return registration;
  }

  /**
   * Whether a resource handler has already been registered for the given path pattern.
   */
  public boolean hasMappingForPattern(String pathPattern) {
    for (ResourceHandlerRegistration registration : this.registrations) {
      if (Arrays.asList(registration.getPathPatterns()).contains(pathPattern)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Specify the order to use for resource handling relative to other {@link HandlerMapping HandlerRegistries}
   * configured in the MVC application context.
   * <p>The default value used is {@code Integer.MAX_VALUE-1}.
   */
  public void setOrder(int order) {
    this.order = order;
  }

  /**
   * Sets the handler to be used when a resource is not found.
   * <p>
   * This handler will be invoked whenever a requested resource cannot be located.
   *
   * @param notFoundHandler the handler to use for resource not found scenarios
   */
  public void setNotFoundHandler(@Nullable NotFoundHandler notFoundHandler) {
    this.notFoundHandler = notFoundHandler;
  }

  /**
   * Return a handler mapping with the mapped resource handlers; or {@code null} in case
   * of no registrations.
   */
  protected @Nullable SimpleUrlHandlerMapping getHandlerMapping() {
    if (registrations.isEmpty()) {
      return null;
    }
    var urlMap = new LinkedHashMap<String, HttpRequestHandler>();
    for (ResourceHandlerRegistration registration : registrations) {
      ResourceHttpRequestHandler handler = getRequestHandler(registration);
      for (String pathPattern : registration.getPathPatterns()) {
        urlMap.put(pathPattern, handler);
      }
    }
    return new SimpleUrlHandlerMapping(urlMap, this.order);
  }

  private ResourceHttpRequestHandler getRequestHandler(ResourceHandlerRegistration registration) {
    ResourceHttpRequestHandler handler = registration.getRequestHandler();
    if (contentNegotiationManager != null) {
      handler.setContentNegotiationManager(contentNegotiationManager);
    }
    if (notFoundHandler != null && registration.notFoundHandler == null) {
      handler.setNotFoundHandler(notFoundHandler);
    }
    handler.setApplicationContext(applicationContext);
    try {
      handler.afterPropertiesSet();
    }
    catch (Throwable ex) {
      throw new BeanInitializationException("Failed to init ResourceHttpRequestHandler", ex);
    }
    return handler;
  }

}
