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

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import infra.beans.factory.BeanFactoryUtils;
import infra.beans.factory.BeanInitializationException;
import infra.beans.factory.annotation.DisableAllDependencyInjection;
import infra.beans.factory.annotation.Qualifier;
import infra.beans.factory.config.BeanDefinition;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.context.annotation.Role;
import infra.context.condition.ConditionalOnMissingBean;
import infra.context.expression.EmbeddedValueResolverAware;
import infra.context.support.ApplicationObjectSupport;
import infra.core.Ordered;
import infra.core.StringValueResolver;
import infra.core.conversion.Converter;
import infra.format.Formatter;
import infra.format.FormatterRegistry;
import infra.format.support.DefaultFormattingConversionService;
import infra.format.support.FormattingConversionService;
import infra.http.MediaType;
import infra.http.converter.HttpMessageConverter;
import infra.http.converter.HttpMessageConverters;
import infra.stereotype.Component;
import infra.util.Assert;
import infra.util.CollectionUtils;
import infra.util.Feature;
import infra.validation.Errors;
import infra.validation.MessageCodesResolver;
import infra.validation.Validator;
import infra.validation.beanvalidation.OptionalValidatorFactoryBean;
import infra.web.ErrorResponse;
import infra.web.HandlerAdapter;
import infra.web.HandlerExceptionHandler;
import infra.web.HandlerMapping;
import infra.web.LocaleResolver;
import infra.web.NotFoundHandler;
import infra.web.RedirectModelManager;
import infra.web.RequestToViewNameTranslator;
import infra.web.ReturnValueHandler;
import infra.web.accept.ApiVersionStrategy;
import infra.web.accept.ContentNegotiationManager;
import infra.web.async.WebAsyncManagerFactory;
import infra.web.bind.WebDataBinder;
import infra.web.bind.support.ConfigurableWebBindingInitializer;
import infra.web.bind.support.WebBindingInitializer;
import infra.web.cors.CorsConfiguration;
import infra.web.handler.AbstractHandlerMapping;
import infra.web.handler.BeanNameUrlHandlerMapping;
import infra.web.handler.CompositeHandlerExceptionHandler;
import infra.web.handler.ResponseStatusExceptionHandler;
import infra.web.handler.ReturnValueHandlerManager;
import infra.web.handler.SimpleHandlerExceptionHandler;
import infra.web.handler.SimpleUrlHandlerMapping;
import infra.web.handler.function.support.HandlerFunctionAdapter;
import infra.web.handler.function.support.RouterFunctionMapping;
import infra.web.handler.method.ControllerAdviceBean;
import infra.web.handler.method.ControllerMethodResolver;
import infra.web.handler.method.ExceptionHandlerAnnotationExceptionHandler;
import infra.web.handler.method.MvcUriComponentsBuilder;
import infra.web.handler.method.ParameterResolvingRegistry;
import infra.web.handler.method.ParameterResolvingStrategy;
import infra.web.handler.method.RequestBodyAdvice;
import infra.web.handler.method.RequestMappingHandlerAdapter;
import infra.web.handler.method.RequestMappingHandlerMapping;
import infra.web.handler.method.ResponseBodyAdvice;
import infra.web.handler.method.support.CompositeUriComponentsContributor;
import infra.web.handler.method.support.JsonViewRequestBodyAdvice;
import infra.web.handler.method.support.JsonViewResponseBodyAdvice;
import infra.web.handler.method.support.ParameterResolvingRegistryFactory;
import infra.web.i18n.AcceptHeaderLocaleResolver;
import infra.web.util.pattern.PathPatternParser;
import infra.web.view.DefaultRequestToViewNameTranslator;
import infra.web.view.InternalResourceViewResolver;
import infra.web.view.ViewResolver;
import infra.web.view.ViewResolverComposite;
import infra.web.view.ViewReturnValueHandler;

import static infra.util.FeatureDetector.isPresent;
import static infra.validation.ValidationUtils.BEAN_VALIDATION_PRESENT;

/**
 * This is the main class providing the configuration behind the MVC Java config.
 * It is typically imported by adding {@link EnableWebMvc @EnableWebMvc} to an
 * application {@link Configuration @Configuration} class. An alternative more
 * advanced option is to extend directly from this class and override methods as
 * necessary, remembering to add {@link Configuration @Configuration} to the
 * subclass and {@link Bean @Bean} to overridden {@link Bean @Bean} methods.
 * For more details see the javadoc of {@link EnableWebMvc @EnableWebMvc}.
 *
 * <p>This class registers the following {@link HandlerMapping HandlerMappings}:</p>
 * <ul>
 * <li>{@link RequestMappingHandlerMapping}
 * ordered at 0 for mapping requests to annotated controller methods.
 * <li>{@link HandlerMapping}
 * ordered at 1 to map URL paths directly to view names.
 * <li>{@link BeanNameUrlHandlerMapping}
 * ordered at 2 to map URL paths to controller bean names.
 * <li>{@link RouterFunctionMapping}
 * ordered at 3 to map {@linkplain infra.web.handler.function.RouterFunction router functions}.
 * <li>{@link HandlerMapping}
 * ordered at {@code Integer.MAX_VALUE-1} to serve static resource requests.
 * <li>{@link HandlerMapping}
 * ordered at {@code Integer.MAX_VALUE} to forward requests to the default handler.
 * </ul>
 *
 * <p>Registers these {@link HandlerAdapter HandlerAdapters}:
 * <ul>
 * <li>{@link RequestMappingHandlerAdapter}
 * for processing requests with annotated controller methods.
 * <li>{@link HandlerFunctionAdapter}
 * for processing requests with {@linkplain
 * infra.web.handler.function.RouterFunction router functions}.
 * </ul>
 *
 * <p>
 *   HttpRequestHandler is default handler to handle HTTP request
 *
 * <p>Registers a {@link CompositeHandlerExceptionHandler} with this chain of
 * exception handlers:
 * <ul>
 * <li>{@link ExceptionHandlerAnnotationExceptionHandler} for handling exceptions through
 * {@link infra.web.annotation.ExceptionHandler} methods.
 * <li>{@link ResponseStatusExceptionHandler} for exceptions annotated with
 * {@link infra.web.annotation.ResponseStatus}.
 * <li>{@link SimpleHandlerExceptionHandler} for resolving known Infra
 * exception types
 * </ul>
 *
 * Note that those beans can be configured with a {@link PathMatchConfigurer}.
 *
 * <p>Both the {@link RequestMappingHandlerAdapter} and the
 * {@link ExceptionHandlerAnnotationExceptionHandler} are configured with default
 * instances of the following by default:
 * <ul>
 * <li>a {@link ContentNegotiationManager}
 * <li>a {@link DefaultFormattingConversionService}
 * <li>an {@link OptionalValidatorFactoryBean}
 * if a JSR-303 implementation is available on the classpath
 * <li>a range of {@link HttpMessageConverter HttpMessageConverters} depending on the third-party
 * libraries available on the classpath.
 * </ul>
 *
 * @author Rossen Stoyanchev
 * @author Brian Clozel
 * @author Sebastien Deleuze
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see WebMvcConfigurer
 * @since 1.0
 */
@DisableAllDependencyInjection
public class WebMvcConfigurationSupport extends ApplicationObjectSupport implements EmbeddedValueResolverAware {

  private final List<Object> requestResponseBodyAdvice = new ArrayList<>();

  private @Nullable ContentNegotiationManager contentNegotiationManager;

  private @Nullable PathMatchConfigurer pathMatchConfigurer;

  private @Nullable List<HttpMessageConverter<?>> messageConverters;

  private @Nullable Map<String, CorsConfiguration> corsConfigurations;

  private @Nullable List<Object> interceptors;

  private @Nullable AsyncSupportConfigurer asyncSupportConfigurer;

  private @Nullable ProblemDetailsConfigurer problemDetailsConfigurer;

  private @Nullable List<ErrorResponse.Interceptor> errorResponseInterceptors;

  private @Nullable ApiVersionStrategy apiVersionStrategy;

  private @Nullable ControllerMethodResolver controllerMethodResolver;

  protected @Nullable StringValueResolver embeddedValueResolver;

  @Override
  public void setEmbeddedValueResolver(StringValueResolver resolver) {
    this.embeddedValueResolver = resolver;
  }

  @Override
  protected void initApplicationContext() {
    initControllerAdviceCache();
  }

  private void initControllerAdviceCache() {
    List<ControllerAdviceBean> adviceBeans = ControllerAdviceBean.findAnnotatedBeans(
            applicationContext(), RequestBodyAdvice.class, ResponseBodyAdvice.class);

    if (!adviceBeans.isEmpty()) {
      requestResponseBodyAdvice.addAll(0, adviceBeans);
    }

    if (isPresent(Feature.JACKSON)) {
      requestResponseBodyAdvice.add(new JsonViewRequestBodyAdvice());
      requestResponseBodyAdvice.add(new JsonViewResponseBodyAdvice());
    }

  }

  //---------------------------------------------------------------------
  // HttpMessageConverter
  //---------------------------------------------------------------------

  /**
   * Provides access to the shared {@link HttpMessageConverter HttpMessageConverters}
   * used by the {@link ParameterResolvingStrategy} and the
   * {@link ReturnValueHandlerManager}.
   * <p>This method cannot be overridden; use {@link #configureMessageConverters} instead.
   * Also see {@link #addDefaultHttpMessageConverters} for adding default message converters.
   */
  public final List<HttpMessageConverter<?>> getMessageConverters() {
    if (this.messageConverters == null) {
      this.messageConverters = new ArrayList<>();
      configureMessageConverters(this.messageConverters);
      if (this.messageConverters.isEmpty()) {
        addDefaultHttpMessageConverters(this.messageConverters);
      }
      extendMessageConverters(this.messageConverters);
    }
    return this.messageConverters;
  }

  /**
   * Override this method to create a custom {@link HttpMessageConverters}.
   * Converters will be used with the
   * {@link RequestMappingHandlerAdapter} and the {@link HandlerExceptionHandler}.
   * <p>By default, this will create an instance with default message converters registered,
   * if present on the classpath.
   *
   */
  protected HttpMessageConverters createDefaultMessageConverters() {
    HttpMessageConverters.ServerBuilder serverBuilder = HttpMessageConverters.forServer().registerDefaults();
    configureMessageConverters(serverBuilder);
    return serverBuilder.build();
  }

  /**
   * Override this method to configure the message converters on the given
   * {@link HttpMessageConverters.Builder builder}.
   *
   * @param builder the {@code HttpMessageConverters} builder to configure
   */
  protected void configureMessageConverters(HttpMessageConverters.ServerBuilder builder) {
  }

  /**
   * Override this method to add custom {@link HttpMessageConverter HttpMessageConverters}
   * to use with the {@link ParameterResolvingStrategy} and the
   * {@link ReturnValueHandlerManager}.
   * <p>Adding converters to the list turns off the default converters that would
   * otherwise be registered by default. Also see {@link #addDefaultHttpMessageConverters}
   * for adding default message converters.
   *
   * @param converters a list to add message converters to (initially an empty list)
   */
  protected void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
  }

  /**
   * Override this method to extend or modify the list of converters after it has
   * been configured. This may be useful for example to allow default converters
   * to be registered and then insert a custom converter through this method.
   *
   * @param converters the list of configured converters to extend
   */
  protected void extendMessageConverters(List<HttpMessageConverter<?>> converters) {
  }

  /**
   * Adds a set of default HttpMessageConverter instances to the given list.
   * Subclasses can call this method from {@link #configureMessageConverters}.
   *
   * @param messageConverters the list to add the default message converters to
   */
  protected final void addDefaultHttpMessageConverters(List<HttpMessageConverter<?>> messageConverters) {
    HttpMessageConverters converters = createDefaultMessageConverters();
    messageConverters.addAll(converters.asList());
  }

  // Async

  /**
   * WebAsyncManager Factory
   */
  @Component
  @ConditionalOnMissingBean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public WebAsyncManagerFactory webAsyncManagerFactory() {
    WebAsyncManagerFactory factory = new WebAsyncManagerFactory();
    AsyncSupportConfigurer configurer = getAsyncSupportConfigurer();
    if (configurer.taskExecutor != null) {
      factory.setTaskExecutor(configurer.taskExecutor);
    }

    factory.setAsyncRequestTimeout(configurer.timeout);
    factory.setCallableInterceptors(configurer.callableInterceptors);
    factory.setDeferredResultInterceptors(configurer.deferredResultInterceptors);

    return factory;
  }

  //---------------------------------------------------------------------
  // ContentNegotiation
  //---------------------------------------------------------------------

  /**
   * Return a {@link ContentNegotiationManager} instance to use to determine
   * requested {@linkplain MediaType media types} in a given request.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  @ConditionalOnMissingBean(ContentNegotiationManager.class)
  public ContentNegotiationManager mvcContentNegotiationManager() {
    if (contentNegotiationManager == null) {
      ContentNegotiationConfigurer configurer = createNegotiationConfigurer();
      configurer.mediaTypes(getDefaultMediaTypes());
      configureContentNegotiation(configurer);
      this.contentNegotiationManager = configurer.buildContentNegotiationManager();
    }
    return contentNegotiationManager;
  }

  private ContentNegotiationConfigurer createNegotiationConfigurer() {
    return new ContentNegotiationConfigurer();
  }

  protected Map<String, MediaType> getDefaultMediaTypes() {
    HashMap<String, MediaType> map = new HashMap<>(4);
    Set<MediaType> supportedMediaTypes = getMessageConverters().stream()
            .flatMap(converter -> converter.getSupportedMediaTypes().stream())
            .collect(Collectors.toSet());
    if (supportedMediaTypes.contains(MediaType.APPLICATION_ATOM_XML)) {
      map.put("atom", MediaType.APPLICATION_ATOM_XML);
    }
    if (supportedMediaTypes.contains(MediaType.APPLICATION_RSS_XML)) {
      map.put("rss", MediaType.APPLICATION_RSS_XML);
    }
    MediaType xmlUtf8MediaType = new MediaType("application", "xml", StandardCharsets.UTF_8);
    if (supportedMediaTypes.contains(MediaType.APPLICATION_XML)
            || supportedMediaTypes.contains(xmlUtf8MediaType)) {
      map.put("xml", MediaType.APPLICATION_XML);
    }
    if (supportedMediaTypes.contains(MediaType.APPLICATION_JSON)) {
      map.put("json", MediaType.APPLICATION_JSON);
    }
    MediaType smileMediaType = new MediaType("application", "x-jackson-smile");
    if (supportedMediaTypes.contains(smileMediaType)) {
      map.put("smile", smileMediaType);
    }
    if (supportedMediaTypes.contains(MediaType.APPLICATION_CBOR)) {
      map.put("cbor", MediaType.APPLICATION_CBOR);
    }
    if (supportedMediaTypes.contains(MediaType.APPLICATION_YAML)) {
      map.put("yaml", MediaType.APPLICATION_YAML);
    }
    return map;
  }

  /**
   * Override this method to configure content negotiation.
   */
  protected void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
  }

  //---------------------------------------------------------------------
  // PathMatchConfigurer
  //---------------------------------------------------------------------

  /**
   * Callback for building the {@link PathMatchConfigurer}.
   * Delegates to {@link #configurePathMatch}.
   */
  protected PathMatchConfigurer getPathMatchConfigurer() {
    if (this.pathMatchConfigurer == null) {
      this.pathMatchConfigurer = new PathMatchConfigurer();
      configurePathMatch(this.pathMatchConfigurer);
    }
    return this.pathMatchConfigurer;
  }

  /**
   * Override this method to configure path matching options.
   *
   * @see PathMatchConfigurer
   */
  protected void configurePathMatch(PathMatchConfigurer configurer) {
  }

  /**
   * Register a {@link ViewResolverComposite} that contains a chain of view resolvers
   * to use for view resolution.
   * By default this resolver is ordered at 0 unless content negotiation view
   * resolution is used in which case the order is raised to
   * {@link Ordered#HIGHEST_PRECEDENCE Ordered.HIGHEST_PRECEDENCE}.
   * <p>If no other resolvers are configured,
   * {@link ViewResolverComposite#resolveViewName(String, Locale)} returns null in order
   * to allow other potential {@link ViewResolver} beans to resolve views.
   */
  @Nullable
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public ViewResolver mvcViewResolver(@Qualifier("mvcContentNegotiationManager") ContentNegotiationManager contentNegotiationManager) {
    var registry = new ViewResolverRegistry(contentNegotiationManager, applicationContext);
    configureViewResolvers(registry);
    var viewResolvers = new ArrayList<>(registry.getViewResolvers());
    if (applicationContext != null && viewResolvers.isEmpty()) {
      var names = BeanFactoryUtils.beanNamesForTypeIncludingAncestors(
              applicationContext, ViewResolver.class, true, false);
      if (names.length == 1) {
        // add default
        viewResolvers.add(new InternalResourceViewResolver());
        configureDefaultViewResolvers(viewResolvers);
      }
    }

    if (viewResolvers.isEmpty()) {
      return null;
    }

    ViewResolverComposite composite = new ViewResolverComposite();

    composite.setOrder(registry.getOrder());
    composite.setViewResolvers(viewResolvers);
    return composite;
  }

  /**
   * Override this method to configure view resolution.
   *
   * @see ViewResolverRegistry
   */
  protected void configureDefaultViewResolvers(List<ViewResolver> viewResolvers) {
  }

  /**
   * Override this method to configure view resolution.
   *
   * @see ViewResolverRegistry
   */
  protected void configureViewResolvers(ViewResolverRegistry registry) {
  }

  @Component(name = LocaleResolver.BEAN_NAME)
  @ConditionalOnMissingBean(name = LocaleResolver.BEAN_NAME)
  public LocaleResolver mvcLocaleResolver() {
    return new AcceptHeaderLocaleResolver();
  }

  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  @ConditionalOnMissingBean(ViewReturnValueHandler.class)
  public ViewReturnValueHandler viewReturnValueHandler(
          @Qualifier(LocaleResolver.BEAN_NAME) LocaleResolver localeResolver, List<ViewResolver> viewResolvers) {
    ViewResolver viewResolver;
    if (viewResolvers.size() == 1) {
      viewResolver = CollectionUtils.firstElement(viewResolvers);
      Assert.state(viewResolver != null, "No ViewResolver");
    }
    else {
      ViewResolverComposite composite = new ViewResolverComposite();
      composite.setViewResolvers(viewResolvers);
      viewResolver = composite;
    }

    return new ViewReturnValueHandler(viewResolver, localeResolver);
  }

  /**
   * default {@link ReturnValueHandler} registry
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  @ConditionalOnMissingBean(ReturnValueHandlerManager.class)
  public ReturnValueHandlerManager returnValueHandlerManager(
          ViewReturnValueHandler viewHandler, @Nullable RedirectModelManager redirectModelManager,
          @Qualifier("mvcContentNegotiationManager") ContentNegotiationManager contentNegotiationManager) {

    var manager = new ReturnValueHandlerManager(getMessageConverters());

    manager.setApplicationContext(applicationContext);
    manager.setRedirectModelManager(redirectModelManager);

    AsyncSupportConfigurer configurer = getAsyncSupportConfigurer();
    if (configurer.taskExecutor != null) {
      manager.setTaskExecutor(configurer.taskExecutor);
    }

    manager.setContentNegotiationManager(contentNegotiationManager);
    manager.setViewReturnValueHandler(viewHandler);
    manager.addRequestResponseBodyAdvice(requestResponseBodyAdvice);
    manager.setErrorResponseInterceptors(getErrorResponseInterceptors());
    manager.setErrorResponseViewResolver(getProblemDetailsConfigurer().getViewResolver());
    manager.registerDefaultHandlers();

    modifyReturnValueHandlerManager(manager);

    return manager;
  }

  protected void modifyReturnValueHandlerManager(ReturnValueHandlerManager manager) {
  }

  /**
   * default {@link ParameterResolvingStrategy} registry
   */
  @Component
  @ConditionalOnMissingBean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public ParameterResolvingRegistry parameterResolvingRegistry(
          ParameterResolvingStrategy @Nullable [] strategies, @Nullable RedirectModelManager redirectModelManager,
          @Qualifier("mvcContentNegotiationManager") ContentNegotiationManager contentNegotiationManager) {

    var registry = ParameterResolvingRegistryFactory.create(applicationContext(), getMessageConverters(),
            contentNegotiationManager, redirectModelManager, requestResponseBodyAdvice);
    registry.addCustomizedStrategies(strategies);

    modifyParameterResolvingRegistry(registry);
    return registry;
  }

  protected void modifyParameterResolvingRegistry(ParameterResolvingRegistry registry) {
  }

  private synchronized ControllerMethodResolver getControllerMethodResolver(ParameterResolvingRegistry registry) {
    if (this.applicationContext == null) {
      return new ControllerMethodResolver(null, registry);
    }
    if (this.controllerMethodResolver == null) {
      this.controllerMethodResolver = new ControllerMethodResolver(applicationContext(), registry);
    }
    return this.controllerMethodResolver;
  }

  // HandlerExceptionHandler

  /**
   * Returns a {@link CompositeHandlerExceptionHandler} containing a list of exception
   * resolvers obtained either through {@link #configureExceptionHandlers} or
   * through {@link #addDefaultHandlerExceptionHandlers}.
   * <p><strong>Note:</strong> This method cannot be made final due to CGLIB constraints.
   * Rather than overriding it, consider overriding {@link #configureExceptionHandlers}
   * which allows for providing a list of resolvers.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public HandlerExceptionHandler handlerExceptionHandler(ParameterResolvingRegistry registry,
          @Qualifier("mvcContentNegotiationManager") ContentNegotiationManager contentNegotiationManager) {
    var handlers = new ArrayList<HandlerExceptionHandler>();
    configureExceptionHandlers(handlers);
    if (handlers.isEmpty()) {
      addDefaultHandlerExceptionHandlers(handlers, registry, contentNegotiationManager);
    }
    extendExceptionHandlers(handlers);
    if (handlers.size() == 1) {
      return handlers.get(0);
    }
    CompositeHandlerExceptionHandler composite = new CompositeHandlerExceptionHandler(handlers);
    composite.setOrder(0);
    return composite;
  }

  /**
   * Override this method to configure the list of
   * {@link HandlerExceptionHandler HandlerExceptionHandlers} to use.
   * <p>Adding resolvers to the list turns off the default resolvers that would otherwise
   * be registered by default. Also see {@link #addDefaultHandlerExceptionHandlers}
   * that can be used to add the default exception resolvers.
   *
   * @param handlers a list to add exception handlers to (initially an empty list)
   */
  protected void configureExceptionHandlers(List<HandlerExceptionHandler> handlers) {
  }

  /**
   * Override this method to extend or modify the list of
   * {@link HandlerExceptionHandler HandlerExceptionHandlers} after it has been configured.
   * <p>This may be useful for example to allow default resolvers to be registered
   * and then insert a custom one through this method.
   *
   * @param handlers the list of configured resolvers to extend.
   */
  protected void extendExceptionHandlers(List<HandlerExceptionHandler> handlers) {
  }

  /**
   * A method available to subclasses for adding default
   * {@link HandlerExceptionHandler HandlerExceptionHandlers}.
   * <p>Adds the following exception resolvers:
   * <ul>
   * <li>{@link ExceptionHandlerAnnotationExceptionHandler} for handling exceptions through
   * {@link infra.web.annotation.ExceptionHandler} methods.
   * <li>{@link ResponseStatusExceptionHandler} for exceptions annotated with
   * {@link infra.web.annotation.ResponseStatus}.
   * <li>{@link SimpleHandlerExceptionHandler} for resolving known Framework exception types
   * </ul>
   */
  protected final void addDefaultHandlerExceptionHandlers(List<HandlerExceptionHandler> handlers,
          ParameterResolvingRegistry registry, ContentNegotiationManager contentNegotiationManager) {
    var handler = createAnnotationExceptionHandler();

    if (this.applicationContext != null) {
      handler.setApplicationContext(this.applicationContext);
    }

    handler.setControllerMethodResolver(getControllerMethodResolver(registry));
    handler.setContentNegotiationManager(contentNegotiationManager);
    ProblemDetailsConfigurer problemDetails = getProblemDetailsConfigurer();
    handler.setRenderUnhandledExceptionsAsProblemDetails(problemDetails.isRenderUnhandledExceptions());
    handler.afterPropertiesSet();
    handlers.add(handler);

    var statusExceptionHandler = new ResponseStatusExceptionHandler();
    statusExceptionHandler.setMessageSource(this.applicationContext);
    handlers.add(statusExceptionHandler);

    handlers.add(new SimpleHandlerExceptionHandler());
  }

  /**
   * Protected method for plugging in a custom subclass of
   * {@link ExceptionHandlerAnnotationExceptionHandler}.
   */
  protected ExceptionHandlerAnnotationExceptionHandler createAnnotationExceptionHandler() {
    return new ExceptionHandlerAnnotationExceptionHandler();
  }

  // HandlerRegistry

  /**
   * core {@link HandlerMapping} to register handler
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  @ConditionalOnMissingBean(RequestMappingHandlerMapping.class)
  public RequestMappingHandlerMapping requestMappingHandlerMapping(
          @Qualifier("mvcContentNegotiationManager") ContentNegotiationManager contentNegotiationManager,
          @Qualifier("mvcApiVersionStrategy") @Nullable ApiVersionStrategy apiVersionStrategy,
          ParameterResolvingRegistry parameterResolvingRegistry) {

    var mapping = createRequestMappingHandlerMapping();
    mapping.setOrder(0);
    mapping.setContentNegotiationManager(contentNegotiationManager);
    mapping.setControllerMethodResolver(getControllerMethodResolver(parameterResolvingRegistry));
    mapping.setApiVersionStrategy(apiVersionStrategy);

    initHandlerMapping(mapping);

    PathMatchConfigurer pathConfig = getPathMatchConfigurer();
    if (pathConfig.getPathPrefixes() != null) {
      mapping.setPathPrefixes(pathConfig.getPathPrefixes());
    }
    return mapping;
  }

  /**
   * Protected method for plugging in a custom subclass of
   * {@link RequestMappingHandlerMapping}.
   */
  protected RequestMappingHandlerMapping createRequestMappingHandlerMapping() {
    return new RequestMappingHandlerMapping();
  }

  /**
   * Return a {@link BeanNameUrlHandlerMapping} ordered at 2 to map URL
   * paths to controller bean names.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public BeanNameUrlHandlerMapping beanNameHandlerMapping() {
    BeanNameUrlHandlerMapping mapping = new BeanNameUrlHandlerMapping();
    mapping.setOrder(2);

    initHandlerMapping(mapping);
    return mapping;
  }

  /**
   * Return a {@link RouterFunctionMapping} ordered at 3 to map
   * {@linkplain infra.web.handler.function.RouterFunction router functions}.
   * Consider overriding one of these other more fine-grained methods:
   * <ul>
   * <li>{@link #addInterceptors} for adding handler interceptors.
   * <li>{@link #addCorsMappings} to configure cross origin requests processing.
   * <li>{@link #configureMessageConverters} for adding custom message converters.
   * <li>{@link #configurePathMatch(PathMatchConfigurer)} for customizing the {@link PathPatternParser}.
   * </ul>
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public RouterFunctionMapping routerFunctionMapping(@Qualifier("mvcApiVersionStrategy") @Nullable ApiVersionStrategy versionStrategy) {

    RouterFunctionMapping mapping = new RouterFunctionMapping();
    mapping.setOrder(3);
    mapping.setMessageConverters(getMessageConverters());
    mapping.setApiVersionStrategy(versionStrategy);

    initHandlerMapping(mapping);
    return mapping;
  }

  public void initHandlerMapping(@Nullable AbstractHandlerMapping mapping) {
    if (mapping != null) {
      mapping.setInterceptors(getInterceptors());
      mapping.setCorsConfigurations(getCorsConfigurations());

      PathMatchConfigurer configurer = getPathMatchConfigurer();

      Boolean useTrailingSlashMatch = configurer.isUseTrailingSlashMatch();
      if (useTrailingSlashMatch != null) {
        mapping.setUseTrailingSlashMatch(useTrailingSlashMatch);
      }

      Boolean useCaseSensitiveMatch = configurer.isUseCaseSensitiveMatch();
      if (useCaseSensitiveMatch != null) {
        mapping.setUseCaseSensitiveMatch(useCaseSensitiveMatch);
      }
    }
  }

  /**
   * Return a handler mapping ordered at Integer.MAX_VALUE-1 with mapped
   * resource handlers. To configure resource handling, override
   * {@link #addResourceHandlers}.
   */
  @Nullable
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public HandlerMapping resourceHandlerMapping(@Nullable NotFoundHandler notFoundHandler,
          @Qualifier("mvcContentNegotiationManager") ContentNegotiationManager contentNegotiationManager) {
    var context = applicationContext();
    var registry = new ResourceHandlerRegistry(context, contentNegotiationManager);

    registry.setNotFoundHandler(notFoundHandler);
    addResourceHandlers(registry);

    SimpleUrlHandlerMapping handlerMapping = registry.getHandlerMapping();
    initHandlerMapping(handlerMapping);
    return handlerMapping;
  }

  /**
   * Return a handler mapping ordered at 1 to map URL paths directly to
   * view names. To configure view controllers, override
   * {@link #addViewControllers}.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public @Nullable HandlerMapping viewControllerHandlerMapping() {
    var context = applicationContext();
    ViewControllerRegistry registry = new ViewControllerRegistry(context);
    addViewControllers(registry);

    AbstractHandlerMapping mapping = registry.buildHandlerMapping();
    initHandlerMapping(mapping);
    return mapping;
  }

  /**
   * Override this method to add view controllers.
   *
   * @see ViewControllerRegistry
   */
  protected void addViewControllers(ViewControllerRegistry registry) {
  }

  /**
   * Override this method to add resource handlers for serving static resources.
   *
   * @see ResourceHandlerRegistry
   */
  protected void addResourceHandlers(ResourceHandlerRegistry registry) {
  }

  /**
   * Return the registered {@link CorsConfiguration} objects,
   * keyed by path pattern.
   */
  protected final Map<String, CorsConfiguration> getCorsConfigurations() {
    if (this.corsConfigurations == null) {
      CorsRegistry registry = new CorsRegistry();
      addCorsMappings(registry);
      this.corsConfigurations = registry.getCorsConfigurations();
    }
    return this.corsConfigurations;
  }

  /**
   * Override this method to configure cross origin requests processing.
   *
   * @see CorsRegistry
   */
  protected void addCorsMappings(CorsRegistry registry) {
  }

  /**
   * Provide access to the shared handler interceptors used to configure
   * {@link HandlerMapping} instances with.
   * <p>This method cannot be overridden; use {@link #addInterceptors} instead.
   */
  protected final Object[] getInterceptors() {
    if (this.interceptors == null) {
      InterceptorRegistry registry = new InterceptorRegistry();
      addInterceptors(registry);
      this.interceptors = registry.getInterceptors();
    }
    return this.interceptors.toArray();
  }

  /**
   * Override this method to add Framework MVC interceptors for
   * pre- and post-processing of controller invocation.
   *
   * @see InterceptorRegistry
   */
  protected void addInterceptors(InterceptorRegistry registry) {
  }

  /**
   * Return a {@link FormattingConversionService} for use with annotated controllers.
   * <p>See {@link #addFormatters} as an alternative to overriding this method.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public FormattingConversionService mvcConversionService() {
    var conversionService = new DefaultFormattingConversionService(embeddedValueResolver, true);
    addFormatters(conversionService);
    return conversionService;
  }

  /**
   * Override this method to add custom {@link Converter} and/or {@link Formatter}
   * delegates to the common {@link FormattingConversionService}.
   *
   * @see #mvcConversionService()
   */
  protected void addFormatters(FormatterRegistry registry) {
  }

  /**
   * Returns a {@link RequestMappingHandlerAdapter} for processing requests
   * through annotated controller methods. Consider overriding one of these
   * other more fine-grained methods:
   * <ul>
   * <li>{@link #modifyParameterResolvingRegistry(ParameterResolvingRegistry)} for adding custom argument resolvers.
   * <li>{@link #modifyReturnValueHandlerManager(ReturnValueHandlerManager)} for adding custom return value handlers.
   * <li>{@link #configureMessageConverters} for adding custom message converters.
   * </ul>
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public RequestMappingHandlerAdapter requestMappingHandlerAdapter(
          @Nullable RedirectModelManager redirectModelManager,
          @Nullable WebBindingInitializer webBindingInitializer,
          ParameterResolvingRegistry parameterResolvingRegistry,
          @Qualifier("mvcValidator") Validator validator,
          @Qualifier("mvcConversionService") FormattingConversionService conversionService) {

    var adapter = createRequestMappingHandlerAdapter();

    adapter.setRedirectModelManager(redirectModelManager);
    adapter.setControllerMethodResolver(getControllerMethodResolver(parameterResolvingRegistry));
    if (webBindingInitializer == null) {
      webBindingInitializer = createWebBindingInitializer(conversionService, validator);
    }
    adapter.setWebBindingInitializer(webBindingInitializer);

    return adapter;
  }

  /**
   * Protected method for plugging in a custom subclass of
   * {@link RequestMappingHandlerAdapter}.
   */
  protected RequestMappingHandlerAdapter createRequestMappingHandlerAdapter() {
    return new RequestMappingHandlerAdapter();
  }

  /**
   * Returns a {@link HandlerFunctionAdapter} for processing requests through
   * {@linkplain infra.web.handler.function.HandlerFunction handler functions}.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public HandlerFunctionAdapter handlerFunctionAdapter() {
    return new HandlerFunctionAdapter();
  }

  /**
   * Return the {@link WebBindingInitializer} to use for
   * initializing all {@link WebDataBinder} instances.
   */
  protected WebBindingInitializer createWebBindingInitializer(FormattingConversionService mvcConversionService, Validator mvcValidator) {
    var initializer = new ConfigurableWebBindingInitializer();
    initializer.setConversionService(mvcConversionService);
    initializer.setValidator(mvcValidator);
    MessageCodesResolver messageCodesResolver = getMessageCodesResolver();
    if (messageCodesResolver != null) {
      initializer.setMessageCodesResolver(messageCodesResolver);
    }
    return initializer;
  }

  /**
   * Return a global {@link Validator} instance for example for validating
   * {@code @ModelAttribute} and {@code @RequestBody} method arguments.
   * Delegates to {@link #getValidator()} first and if that returns {@code null}
   * checks the classpath for the presence of a JSR-303 implementations
   * before creating a {@code OptionalValidatorFactoryBean}.If a JSR-303
   * implementation is not available, a no-op {@link Validator} is returned.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public Validator mvcValidator() {
    Validator validator = getValidator();
    if (validator == null) {
      if (BEAN_VALIDATION_PRESENT) {
        try {
          validator = new OptionalValidatorFactoryBean();
        }
        catch (Throwable ex) {
          throw new BeanInitializationException("Failed to create default validator", ex);
        }
      }
      else {
        validator = new NoOpValidator();
      }
    }
    return validator;
  }

  /**
   * Provide a custom {@link MessageCodesResolver} for building message codes
   * from data binding and validation error codes. Leave the return value as
   * {@code null} to keep the default.
   */
  protected @Nullable MessageCodesResolver getMessageCodesResolver() {
    return null;
  }

  /**
   * Override this method to provide a custom {@link Validator}.
   */
  protected @Nullable Validator getValidator() {
    return null;
  }

  /**
   * Callback for building the {@link AsyncSupportConfigurer}.
   * Delegates to {@link #configureAsyncSupport(AsyncSupportConfigurer)}.
   */
  protected AsyncSupportConfigurer getAsyncSupportConfigurer() {
    if (asyncSupportConfigurer == null) {
      this.asyncSupportConfigurer = new AsyncSupportConfigurer();
      configureAsyncSupport(asyncSupportConfigurer);
    }
    return asyncSupportConfigurer;
  }

  /**
   * Override this method to configure asynchronous request processing options.
   *
   * @see AsyncSupportConfigurer
   */
  protected void configureAsyncSupport(AsyncSupportConfigurer configurer) {
  }

  /**
   * Return an instance of {@link CompositeUriComponentsContributor} for use with
   * {@link MvcUriComponentsBuilder}.
   */
  @Component
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public CompositeUriComponentsContributor mvcUriComponentsContributor(ParameterResolvingRegistry registry,
          @Qualifier("mvcConversionService") FormattingConversionService conversionService) {
    var strategies = new ArrayList<>(registry.getCustomizedStrategies().getStrategies());
    strategies.addAll(registry.getDefaultStrategies().getStrategies());
    return new CompositeUriComponentsContributor(strategies, conversionService);
  }

  /**
   * Provide access to the list of {@link ErrorResponse.Interceptor}'s to apply
   * when rendering error responses.
   * <p>This method cannot be overridden; use {@link #configureErrorResponseInterceptors(List)} instead.
   *
   */
  protected final List<ErrorResponse.Interceptor> getErrorResponseInterceptors() {
    if (this.errorResponseInterceptors == null) {
      this.errorResponseInterceptors = new ArrayList<>();
      configureErrorResponseInterceptors(this.errorResponseInterceptors);
    }
    return this.errorResponseInterceptors;
  }

  /**
   * Return the {@link ProblemDetailsConfigurer}, as prepared by
   * {@link #customizeProblemDetails(ProblemDetailsConfigurer)}.
   *
   */
  protected final ProblemDetailsConfigurer getProblemDetailsConfigurer() {
    if (this.problemDetailsConfigurer == null) {
      this.problemDetailsConfigurer = new ProblemDetailsConfigurer();
      customizeProblemDetails(this.problemDetailsConfigurer);
    }
    return this.problemDetailsConfigurer;
  }

  /**
   * Override this method to configure how RFC 9457 problem details are
   * produced and rendered by the default
   * {@code ExceptionHandlerAnnotationExceptionHandler}.
   *
   * @see ProblemDetailsConfigurer
   */
  protected void customizeProblemDetails(ProblemDetailsConfigurer configurer) {
  }

  /**
   * Override this method for control over the {@link ErrorResponse.Interceptor}'s
   * to apply when rendering error responses.
   *
   * @param interceptors the list to add handlers to
   */
  protected void configureErrorResponseInterceptors(List<ErrorResponse.Interceptor> interceptors) {
  }

  /**
   * Return the central strategy to manage API versioning with, or {@code null}
   * if the application does not use versioning.
   *
   */
  @Component
  @ConditionalOnMissingBean(name = "mvcApiVersionStrategy")
  public @Nullable ApiVersionStrategy mvcApiVersionStrategy() {
    if (this.apiVersionStrategy == null) {
      ApiVersionConfigurer configurer = new ApiVersionConfigurer();
      configureApiVersioning(configurer);
      ApiVersionStrategy strategy = configurer.getApiVersionStrategy();
      if (strategy != null) {
        this.apiVersionStrategy = strategy;
      }
    }
    return this.apiVersionStrategy;
  }

  @Component
  @ConditionalOnMissingBean
  public RequestToViewNameTranslator viewNameTranslator() {
    return new DefaultRequestToViewNameTranslator();
  }

  /**
   * Override this method to configure API versioning.
   *
   */
  protected void configureApiVersioning(ApiVersionConfigurer configurer) {
  }

  private static final class NoOpValidator implements Validator {

    @Override
    public boolean supports(Class<?> clazz) {
      return false;
    }

    @Override
    public void validate(@Nullable Object target, Errors errors) {
    }

  }

}
