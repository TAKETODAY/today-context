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

package infra.test.web.mock.client;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.function.Supplier;

import infra.context.ApplicationContext;
import infra.format.support.FormattingConversionService;
import infra.http.converter.HttpMessageConverter;
import infra.http.reactive.client.ClientHttpConnector;
import infra.test.web.mock.DispatcherCustomizer;
import infra.test.web.mock.MockMvc;
import infra.test.web.mock.MvcResult;
import infra.test.web.mock.RequestBuilder;
import infra.test.web.mock.ResultActions;
import infra.test.web.mock.ResultMatcher;
import infra.test.web.mock.setup.ConfigurableMockMvcBuilder;
import infra.test.web.mock.setup.MockMvcBuilders;
import infra.test.web.mock.setup.MockMvcConfigurer;
import infra.test.web.mock.setup.StandaloneMockMvcBuilder;
import infra.test.web.reactive.server.ExchangeResult;
import infra.test.web.reactive.server.WebTestClient;
import infra.validation.Validator;
import infra.web.Filter;
import infra.web.HandlerExceptionHandler;
import infra.web.HandlerInterceptor;
import infra.web.LocaleResolver;
import infra.web.RedirectModelManager;
import infra.web.accept.ContentNegotiationManager;
import infra.web.handler.method.ParameterResolvingStrategy;
import infra.web.handler.method.RequestMappingHandlerMapping;
import infra.web.handler.result.HandlerMethodReturnValueHandler;
import infra.web.view.View;
import infra.web.view.ViewResolver;

/**
 * The main class for testing Web MVC applications via {@link WebTestClient}
 * with {@link MockMvc} for server request handling.
 *
 * <p>Provides static factory methods and specs to initialize {@code MockMvc}
 * to which the {@code WebTestClient} connects to. For example:
 * <pre class="code">
 * WebTestClient client = MockMvcWebTestClient.bindToController(myController)
 *         .controllerAdvice(myControllerAdvice)
 *         .validator(myValidator)
 *         .build()
 * </pre>
 *
 * <p>The client itself can also be configured. For example:
 * <pre class="code">
 * WebTestClient client = MockMvcWebTestClient.bindToController(myController)
 *         .validator(myValidator)
 *         .configureClient()
 *         .baseUrl("/path")
 *         .build();
 * </pre>
 *
 * @author Rossen Stoyanchev
 * @since 1.0
 */
public interface MockMvcWebTestClient {

  /**
   * Begin creating a {@link WebTestClient} by providing the {@code @Controller}
   * instance(s) to handle requests with.
   * <p>Internally this is delegated to and equivalent to using
   * {@link MockMvcBuilders#standaloneSetup(Object...)}.
   * to initialize {@link MockMvc}.
   */
  static ControllerSpec bindToController(Object... controllers) {
    return new StandaloneMockMvcSpec(controllers);
  }

  /**
   * Begin creating a {@link WebTestClient} by providing a
   * {@link ApplicationContext} with Web MVC infrastructure and
   * controllers.
   * <p>Internally this is delegated to and equivalent to using
   * {@link MockMvcBuilders#webAppContextSetup(infra.context.ApplicationContext)}
   * to initialize {@code MockMvc}.
   */
  static MockMvcServerSpec<?> bindToApplicationContext(ApplicationContext context) {
    return new ApplicationContextMockMvcSpec(context);
  }

  /**
   * Begin creating a {@link WebTestClient} by providing an already
   * initialized {@link MockMvc} instance to use as the server.
   */
  static WebTestClient.Builder bindTo(MockMvc mockMvc) {
    ClientHttpConnector connector = new MockMvcHttpConnector(mockMvc);
    return WebTestClient.bindToServer(connector);
  }

  /**
   * This method can be used to apply further assertions on a given
   * {@link ExchangeResult} based the state of the server response.
   * <p>Normally {@link WebTestClient} is used to assert the client response
   * including HTTP status, headers, and body. That is all that is available
   * when making a live request over HTTP. However when the server is
   * {@link MockMvc}, many more assertions are possible against the server
   * response, e.g. model and output redirect model attributes.
   *
   * <p>Example:
   * <pre class="code">
   * EntityExchangeResult&lt;Void&gt; result =
   * 		webTestClient.post().uri("/people/123")
   * 				.exchange()
   * 				.expectStatus().isFound()
   * 				.expectHeader().location("/persons/Joe")
   * 				.expectBody().isEmpty();
   *
   * MockMvcWebTestClient.resultActionsFor(result)
   * 		.andExpect(model().size(1))
   * 		.andExpect(model().attributeExists("name"))
   * 		.andExpect(redirectModel().attributeCount(1))
   * 		.andExpect(redirectModel().attribute("message", "success!"));
   * </pre>
   * <p>Note: this method works only if the {@link WebTestClient} used to
   * perform the request was initialized through one of bind method in this
   * class, and therefore requests are handled by {@link MockMvc}.
   */
  static ResultActions resultActionsFor(ExchangeResult exchangeResult) {
    Object serverResult = exchangeResult.getMockServerResult();
    if (!(serverResult instanceof MvcResult mvcResult)) {
      throw new IllegalArgumentException(
              "Result from mock server exchange must be an instance of MvcResult instead of " +
                      (serverResult != null ? serverResult.getClass().getName() : "null"));
    }
    return ResultActions.forMvcResult(mvcResult);
  }

  /**
   * Base specification for configuring {@link MockMvc}, and a simple facade
   * around {@link ConfigurableMockMvcBuilder}.
   *
   * @param <B> a self reference to the builder type
   */
  interface MockMvcServerSpec<B extends MockMvcServerSpec<B>> {

    /**
     * Add a global filter.
     * <p>This is delegated to
     * {@link ConfigurableMockMvcBuilder#addFilters(Filter...)}.
     */
    <T extends B> T filters(Filter... filters);

    /**
     * Add a filter for specific URL patterns.
     * <p>This is delegated to
     * {@link ConfigurableMockMvcBuilder#addFilter(Filter, String...)}.
     */
    <T extends B> T filter(Filter filter, String... urlPatterns);

    /**
     * Define default request properties that should be merged into all
     * performed requests such that input from the client request override
     * the default properties defined here.
     * <p>This is delegated to
     * {@link ConfigurableMockMvcBuilder#defaultRequest(RequestBuilder)}.
     */
    <T extends B> T defaultRequest(RequestBuilder requestBuilder);

    /**
     * Define a global expectation that should <em>always</em> be applied to
     * every response.
     * <p>This is delegated to
     * {@link ConfigurableMockMvcBuilder#alwaysExpect(ResultMatcher)}.
     */
    <T extends B> T alwaysExpect(ResultMatcher resultMatcher);

    /**
     * Allow customization of {@code DispatcherHandler}.
     * <p>This is delegated to
     * {@link ConfigurableMockMvcBuilder#addDispatcherCustomizer(DispatcherCustomizer)}.
     */
    <T extends B> T dispatcherCustomizer(DispatcherCustomizer customizer);

    /**
     * Add a {@code MockMvcConfigurer} that automates MockMvc setup.
     * <p>This is delegated to
     * {@link ConfigurableMockMvcBuilder#apply(MockMvcConfigurer)}.
     */
    <T extends B> T apply(MockMvcConfigurer configurer);

    /**
     * Proceed to configure and build the test client.
     */
    WebTestClient.Builder configureClient();

    /**
     * Shortcut to build the test client.
     */
    WebTestClient build();
  }

  /**
   * Specification for configuring {@link MockMvc} to test one or more
   * controllers directly, and a simple facade around
   * {@link StandaloneMockMvcBuilder}.
   */
  interface ControllerSpec extends MockMvcServerSpec<ControllerSpec> {

    /**
     * Register {@link infra.web.annotation.ControllerAdvice}
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setControllerAdvice(Object...)}.
     */
    ControllerSpec controllerAdvice(Object... controllerAdvice);

    /**
     * Set the message converters to use.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setMessageConverters(HttpMessageConverter[])}.
     */
    ControllerSpec messageConverters(HttpMessageConverter<?>... messageConverters);

    /**
     * Provide a custom {@link Validator}.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setValidator(Validator)}.
     */
    ControllerSpec validator(Validator validator);

    /**
     * Provide a conversion service.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setConversionService(FormattingConversionService)}.
     */
    ControllerSpec conversionService(FormattingConversionService conversionService);

    /**
     * Add global interceptors.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#addInterceptors(HandlerInterceptor...)}.
     */
    ControllerSpec interceptors(HandlerInterceptor... interceptors);

    /**
     * Add interceptors for specific patterns.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#addMappedInterceptors(String[], HandlerInterceptor...)}.
     */
    ControllerSpec mappedInterceptors(
            @Nullable String[] pathPatterns, HandlerInterceptor... interceptors);

    /**
     * Set a ContentNegotiationManager.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setContentNegotiationManager(ContentNegotiationManager)}.
     */
    ControllerSpec contentNegotiationManager(ContentNegotiationManager manager);

    /**
     * Specify the timeout value for async execution.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setAsyncRequestTimeout(Duration)}.
     */
    ControllerSpec asyncRequestTimeout(Duration timeout);

    /**
     * Provide custom argument resolvers.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setCustomArgumentResolvers(ParameterResolvingStrategy...)}.
     */
    ControllerSpec customArgumentResolvers(ParameterResolvingStrategy... argumentResolvers);

    /**
     * Provide custom return value handlers.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setCustomReturnValueHandlers(HandlerMethodReturnValueHandler...)}.
     */
    ControllerSpec customReturnValueHandlers(HandlerMethodReturnValueHandler... handlers);

    /**
     * Set the HandlerExceptionHandler types to use.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setHandlerExceptionHandlers(HandlerExceptionHandler...)}.
     */
    ControllerSpec handlerExceptionHandlers(HandlerExceptionHandler... exceptionResolvers);

    /**
     * Set up view resolution.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setViewResolvers(ViewResolver...)}.
     */
    ControllerSpec viewResolvers(ViewResolver... resolvers);

    /**
     * Set up a single {@link ViewResolver} with a fixed view.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setSingleView(View)}.
     */
    ControllerSpec singleView(View view);

    /**
     * Provide the LocaleResolver to use.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setLocaleResolver(LocaleResolver)}.
     */
    ControllerSpec localeResolver(LocaleResolver localeResolver);

    /**
     * Provide a custom {@link RedirectModelManager}.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setRedirectModelManager(RedirectModelManager)}.
     */
    ControllerSpec redirectModelManager(RedirectModelManager redirectModelManager);

    /**
     * Whether to match trailing slashes.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setUseTrailingSlashPatternMatch(boolean)}.
     */
    ControllerSpec useTrailingSlashPatternMatch(boolean useTrailingSlashPatternMatch);

    /**
     * Configure placeholder values to use.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#addPlaceholderValue(String, Object)}.
     */
    ControllerSpec placeholderValue(String name, Object value);

    /**
     * Configure factory for a custom {@link RequestMappingHandlerMapping}.
     * <p>This is delegated to
     * {@link StandaloneMockMvcBuilder#setCustomHandlerMapping(Supplier)}.
     */
    ControllerSpec customHandlerMapping(Supplier<RequestMappingHandlerMapping> factory);
  }

}
