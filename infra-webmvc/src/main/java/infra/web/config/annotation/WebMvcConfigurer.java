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

import java.util.List;

import infra.core.conversion.Converter;
import infra.core.io.Resource;
import infra.format.Formatter;
import infra.format.FormatterRegistry;
import infra.http.converter.HttpMessageConverter;
import infra.http.converter.HttpMessageConverters;
import infra.http.converter.HttpMessageConverters.ServerBuilder;
import infra.validation.Validator;
import infra.validation.beanvalidation.OptionalValidatorFactoryBean;
import infra.web.ErrorResponse;
import infra.web.HandlerExceptionHandler;
import infra.web.HandlerMapping;
import infra.web.ReturnValueHandler;
import infra.web.annotation.CrossOrigin;
import infra.web.cors.CorsConfiguration;
import infra.web.handler.ReturnValueHandlerManager;
import infra.web.handler.method.ParameterResolvingRegistry;
import infra.web.handler.method.ParameterResolvingStrategies;
import infra.web.handler.method.ParameterResolvingStrategy;
import infra.web.view.View;

/**
 * Defines callback methods to customize the Java-based configuration for
 * framework enabled via {@code @EnableWebMvc}.
 *
 * <p>{@code @EnableWebMvc}-annotated configuration classes may implement
 * this interface to be called back and given a chance to customize the
 * default configuration.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface WebMvcConfigurer {

  /**
   * Configure {@link ParameterResolvingStrategy}
   *
   * @param customizedStrategies {@link ParameterResolvingStrategy} registry
   */
  default void configureParameterResolving(ParameterResolvingStrategies customizedStrategies) {
  }

  /**
   * Configure {@link ParameterResolvingStrategy}
   * <p>
   * user can add {@link ParameterResolvingStrategy} to {@code resolvingStrategies} or
   * use {@link ParameterResolvingRegistry#getCustomizedStrategies()} or
   * use {@link ParameterResolvingRegistry#getDefaultStrategies()}
   * </p>
   *
   * @param customizedStrategies {@link ParameterResolvingStrategy} registry
   * @see ParameterResolvingRegistry#getCustomizedStrategies()
   * @see ParameterResolvingRegistry#getDefaultStrategies()
   */
  default void configureParameterResolving(ParameterResolvingRegistry registry, ParameterResolvingStrategies customizedStrategies) {
    configureParameterResolving(customizedStrategies);
  }

  /**
   * Customize the {@link ReturnValueHandlerManager} instance.
   * <p>This method allows modification of the {@link ReturnValueHandlerManager}
   * which is responsible for managing {@link ReturnValueHandler}s used to process
   * the return values of controller methods. Implementations can add, remove, or
   * reorder handlers as needed.
   *
   * @param manager the {@link ReturnValueHandlerManager} instance to customize
   * @see ReturnValueHandlerManager
   */
  default void modifyReturnValueHandlerManager(ReturnValueHandlerManager manager) {
  }

  /**
   * Configure static {@link Resource} handlers.
   * <p>This method allows customization of how static resources are served,
   * such as setting cache periods, defining resource locations, and mapping
   * URL paths to filesystem or classpath locations. It provides fine-grained
   * control over static resource handling within the application.
   *
   * @param registry the {@link ResourceHandlerRegistry} used to register
   * resource handlers
   */
  default void addResourceHandlers(ResourceHandlerRegistry registry) {
  }

  /**
   * Configure {@link HandlerExceptionHandler}
   * <p>
   * Override this method to configure the list of
   * {@link HandlerExceptionHandler HandlerExceptionHandlers} to use.
   * <p>Adding handlers to the list turns off the default resolvers that would otherwise
   * be registered by default.
   *
   * @param handlers a list to add exception handlers to (initially an empty list)
   */
  default void configureExceptionHandlers(List<HandlerExceptionHandler> handlers) {
  }

  /**
   * Override this method to extend or modify the list of
   * {@link HandlerExceptionHandler HandlerExceptionHandlers} after it has been configured.
   * <p>This may be useful for example to allow default handlers to be registered
   * and then insert a custom one through this method.
   *
   * @param handlers the list of configured resolvers to extend.
   */
  default void extendExceptionHandlers(List<HandlerExceptionHandler> handlers) {
  }

  /**
   * Configure content negotiation options.
   * <p>This method allows customization of how the framework determines
   * the media type(s) for a request, such as through file extensions,
   * query parameters, or Accept headers. It provides control over
   * strategies like favoring path extensions, using parameter-based
   * negotiation, or enabling media type mapping.
   *
   * @param configurer the {@link ContentNegotiationConfigurer} to customize
   */
  default void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
  }

  /**
   * Configure view resolvers to translate String-based view names returned from
   * controllers into concrete {@link View} implementations to perform rendering with.
   *
   */
  default void configureViewResolvers(ViewResolverRegistry registry) {
  }

  /**
   * Help with configuring {@link HandlerMapping} path matching options such as
   * whether to use parsed {@code PathPatterns} or String pattern matching
   * with {@code PathMatcher}, whether to match trailing slashes, and more.
   *
   * @see PathMatchConfigurer
   */
  default void configurePathMatch(PathMatchConfigurer configurer) {
  }

  /**
   * Configure the {@link HttpMessageConverters} instance being built.
   *
   * @param builder the builder to configure
   */
  default void configureMessageConverters(ServerBuilder builder) {
  }

  /**
   * Configure the {@link HttpMessageConverter HttpMessageConverter}s for
   * reading from the request body and for writing to the response body.
   * <p>By default, all built-in converters are configured as long as the
   * corresponding 3rd party libraries such Jackson JSON, JAXB2, and others
   * are present on the classpath.
   * <p>Note that use of this method turns off default converter
   * registration. However, in a Infra application the
   * {@code WebMvcAutoConfiguration} adds any {@code HttpMessageConverter}
   * beans as well as default converters. Hence, in a Infra application use
   * {@link HttpMessageConverters} Alternatively, for any scenario, use
   * {@link #extendMessageConverters(java.util.List)} to modify the configured
   * list of message converters.
   *
   * @param converters initially an empty list of converters
   */
  default void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
  }

  /**
   * Extend or modify the list of converters after it has been, either
   * {@link #configureMessageConverters(List) configured} or initialized with
   * a default list.
   * <p>Note that the order of converter registration is important. Especially
   * in cases where clients accept {@link infra.http.MediaType#ALL}
   * the converters configured earlier will be preferred.
   *
   * @param converters the list of configured converters to be extended
   */
  default void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
  }

  /**
   * Add {@link Converter Converters} and {@link Formatter Formatters} in addition to the ones
   * registered by default.
   *
   */
  default void addFormatters(FormatterRegistry registry) {
  }

  /**
   * Add MVC lifecycle interceptors for pre- and post-processing of
   * controller method invocations and resource handler requests.
   * Interceptors can be registered to apply to all requests or be limited
   * to a subset of URL patterns.
   *
   */
  default void addInterceptors(InterceptorRegistry registry) {
  }

  /**
   * Configure "global" cross-origin request processing. The configured CORS
   * mappings apply to annotated controllers, functional endpoints, and static
   * resources.
   * <p>Annotated controllers can further declare more fine-grained config via
   * {@link CrossOrigin @CrossOrigin}. In such cases "global" CORS configuration
   * declared here is {@link CorsConfiguration#combine(CorsConfiguration) combined}
   * with local CORS configuration defined on a controller method.
   *
   * @see CorsRegistry
   * @see CorsConfiguration#combine(CorsConfiguration)
   */
  default void addCorsMappings(CorsRegistry registry) {
  }

  /**
   * Configure simple automated controllers pre-configured with the response
   * status code and/or a view to render the response body. This is useful in
   * cases where there is no need for custom controller logic -- e.g. render a
   * home page, perform simple site URL redirects, return a 404 status with
   * HTML content, a 204 with no content, and more.
   *
   * @see ViewControllerRegistry
   */
  default void addViewControllers(ViewControllerRegistry registry) {
  }

  /**
   * Add to the list of {@link ErrorResponse.Interceptor}'s to apply when
   * rendering an RFC 7807 {@link infra.http.ProblemDetail}
   * error response.
   *
   * @param interceptors the interceptors to use
   */
  default void addErrorResponseInterceptors(List<ErrorResponse.Interceptor> interceptors) {
  }

  /**
   * Configure how RFC 9457 problem details are produced and rendered, for
   * example to render exceptions that are not handled by any
   * {@code @ExceptionHandler} method as problem details.
   * <p>Note that this applies to the default
   * {@code ExceptionHandlerAnnotationExceptionHandler}. It does not apply if
   * {@link #configureExceptionHandlers(List)} is used to replace the default handlers.
   *
   * @see #addErrorResponseInterceptors(List)
   */
  default void configureProblemDetails(ProblemDetailsConfigurer configurer) {
  }

  /**
   * Configure asynchronous request handling options.
   *
   */
  default void configureAsyncSupport(AsyncSupportConfigurer configurer) {
  }

  /**
   * Configure API versioning for the application. In order for versioning to
   * be enabled, you must configure at least one way to resolve the API
   * version from a request (e.g. via request header).
   *
   */
  default void configureApiVersioning(ApiVersionConfigurer configurer) {
  }

  /**
   * Provide a custom {@link Validator} instead of the one created by default.
   * The default implementation, assuming JSR-303 is on the classpath, is:
   * {@link OptionalValidatorFactoryBean}.
   * Leave the return value as {@code null} to keep the default.
   *
   */
  default @Nullable Validator getValidator() {
    return null;
  }

}
