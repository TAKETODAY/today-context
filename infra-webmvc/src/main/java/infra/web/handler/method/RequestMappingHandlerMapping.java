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

package infra.web.handler.method;

import org.jspecify.annotations.Nullable;

import java.lang.annotation.Annotation;
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import java.util.stream.Stream;

import infra.core.MethodParameter;
import infra.core.StringValueResolver;
import infra.core.annotation.AnnotatedElementUtils;
import infra.core.annotation.MergedAnnotation;
import infra.core.annotation.MergedAnnotationPredicates;
import infra.core.annotation.MergedAnnotations;
import infra.core.annotation.MergedAnnotations.SearchStrategy;
import infra.core.annotation.RepeatableContainers;
import infra.http.HttpMethod;
import infra.http.service.annotation.HttpExchange;
import infra.lang.Constant;
import infra.stereotype.Controller;
import infra.util.Assert;
import infra.util.CollectionUtils;
import infra.util.PathMatcher;
import infra.util.StringUtils;
import infra.web.accept.ContentNegotiationManager;
import infra.web.accept.DefaultApiVersionStrategy;
import infra.web.annotation.CrossOrigin;
import infra.web.annotation.RequestBody;
import infra.web.annotation.RequestMapping;
import infra.web.cors.CorsConfiguration;
import infra.web.handler.condition.AbstractRequestCondition;
import infra.web.handler.condition.CompositeRequestCondition;
import infra.web.handler.condition.ConsumesRequestCondition;
import infra.web.handler.condition.RequestCondition;

import static infra.core.annotation.AnnotationUtils.loadAnnotationType;

/**
 * Creates {@link RequestMappingInfo} instances from type and method-level
 * {@link RequestMapping @RequestMapping} annotations in
 * {@link Controller @Controller} classes.
 *
 * @author Arjen Poutsma
 * @author Rossen Stoyanchev
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class RequestMappingHandlerMapping extends RequestMappingInfoHandlerMapping {

  private static final HttpMethod[] EMPTY_REQUEST_METHOD_ARRAY = new HttpMethod[0];

  private Map<String, Predicate<Class<?>>> pathPrefixes = Collections.emptyMap();

  private ContentNegotiationManager contentNegotiationManager = new ContentNegotiationManager();

  private final RequestMappingInfo.BuilderConfiguration config = new RequestMappingInfo.BuilderConfiguration();

  private @Nullable ControllerMethodResolver methodResolver;

  /**
   * Configure path prefixes to apply to controller methods.
   * <p>Prefixes are used to enrich the mappings of every {@code @RequestMapping}
   * method whose controller type is matched by the corresponding
   * {@code Predicate}. The prefix for the first matching predicate is used.
   * <p>Consider using {@link HandlerTypePredicate HandlerTypePredicate}
   * to group controllers.
   *
   * @param prefixes a map with path prefixes as keys and predicates for matching
   * controller types as values
   */
  public void setPathPrefixes(Map<String, Predicate<Class<?>>> prefixes) {
    this.pathPrefixes = prefixes.isEmpty()
            ? Collections.emptyMap()
            : Collections.unmodifiableMap(new LinkedHashMap<>(prefixes));
  }

  /**
   * Return the configured path prefixes as a read-only, possibly empty map.
   *
   * @return the configured path prefixes
   */
  public Map<String, Predicate<Class<?>>> getPathPrefixes() {
    return this.pathPrefixes;
  }

  /**
   * Set the {@link ContentNegotiationManager} to use to determine requested media types.
   * If not set, the default constructor is used.
   *
   * @param contentNegotiationManager the content negotiation manager to use
   */
  public void setContentNegotiationManager(ContentNegotiationManager contentNegotiationManager) {
    Assert.notNull(contentNegotiationManager, "ContentNegotiationManager is required");
    this.contentNegotiationManager = contentNegotiationManager;
    config.setContentNegotiationManager(contentNegotiationManager);
  }

  /**
   * Return the configured {@link ContentNegotiationManager}.
   *
   * @return the configured content negotiation manager
   */
  public ContentNegotiationManager getContentNegotiationManager() {
    return this.contentNegotiationManager;
  }

  /**
   * Set the shared resolver for this MVC application context before initialization.
   *
   * @param resolver the controller method resolver to use
   */
  public void setControllerMethodResolver(ControllerMethodResolver resolver) {
    this.methodResolver = resolver;
  }

  @Override
  public void afterPropertiesSet() {
    config.setPatternParser(getPatternParser());
    config.setContentNegotiationManager(getContentNegotiationManager());
    config.setApiVersionStrategy(getApiVersionStrategy());

    this.methodResolver = ControllerMethodResolver.forRequestHandlers(this.methodResolver, getApplicationContext());
    super.afterPropertiesSet();
  }

  /**
   * Obtain a {@link RequestMappingInfo.BuilderConfiguration} that reflects
   * the internal configuration of this {@code HandlerMapping} and can be used
   * to set {@link RequestMappingInfo.Builder#options(RequestMappingInfo.BuilderConfiguration)}.
   * <p>This is useful for programmatic registration of request mappings via
   * {@link #registerHandlerMethod(Object, Method, RequestMappingInfo)}.
   *
   * @return the builder configuration that reflects the internal state
   */
  public RequestMappingInfo.BuilderConfiguration getBuilderConfiguration() {
    return this.config;
  }

  /**
   * {@inheritDoc}
   * <p>Expects a handler to have either a type-level @{@link Controller}
   * annotation or a type-level @{@link RequestMapping} annotation.
   */
  @Override
  protected boolean isHandler(Class<?> beanType) {
    var annotations = MergedAnnotations.from(beanType, SearchStrategy.TYPE_HIERARCHY, RepeatableContainers.NONE);
    return annotations.isPresent(Controller.class)
            || annotations.isPresent(RequestMapping.class);
  }

  @Override
  protected HandlerMethod createHandlerMethod(Object handler, Method method) {
    ControllerMethodResolver methodResolver = this.methodResolver;
    Assert.state(methodResolver != null, "Handler mapping has not been initialized");
    return methodResolver.createMappedHandlerMethod(handler, method, getApplicationContext());
  }

  /**
   * Uses method and type-level @{@link RequestMapping} annotations to create
   * the RequestMappingInfo.
   *
   * @return the created RequestMappingInfo, or {@code null} if the method
   * does not have a {@code @RequestMapping} annotation.
   * @see #getCustomCondition(AnnotatedElement)
   */
  @Override
  protected @Nullable RequestMappingInfo getMappingForMethod(Method method, Class<?> handlerType) {
    RequestMappingInfo info = createRequestMappingInfo(method);
    if (info != null) {
      if (info.isCombine()) {
        RequestMappingInfo typeInfo = createRequestMappingInfo(handlerType);
        if (typeInfo != null) {
          info = typeInfo.combine(info);
        }
      }

      if (info.getPathPatternsCondition().isEmptyPathMapping()) {
        info = info.mutate().paths("", "/").options(this.config).build();
      }

      String prefix = getPathPrefix(handlerType);
      if (prefix != null) {
        info = RequestMappingInfo.paths(prefix)
                .options(config)
                .build()
                .combine(info);
      }
    }
    return info;
  }

  @Nullable String getPathPrefix(Class<?> handlerType) {
    for (Map.Entry<String, Predicate<Class<?>>> entry : pathPrefixes.entrySet()) {
      if (entry.getValue().test(handlerType)) {
        String prefix = entry.getKey();
        return resolveEmbeddedVariables(prefix);
      }
    }
    return null;
  }

  /**
   * Delegates to {@link #createRequestMappingInfo(RequestMapping, RequestCondition)},
   * supplying the appropriate custom {@link RequestCondition} depending on whether
   * the supplied {@code annotatedElement} is a class or method.
   *
   * @see #getCustomCondition(AnnotatedElement)
   */
  private @Nullable RequestMappingInfo createRequestMappingInfo(AnnotatedElement element) {
    var exchangeType = loadAnnotationType("infra.http.service.annotation.HttpExchange");

    List<AnnotationDescriptor> descriptors = MergedAnnotations.from(element, SearchStrategy.TYPE_HIERARCHY, RepeatableContainers.none())
            .stream()
            .filter(MergedAnnotationPredicates.typeIn(RequestMapping.class, exchangeType))
            .filter(MergedAnnotationPredicates.firstRunOf(MergedAnnotation::getAggregateIndex))
            .map(AnnotationDescriptor::new)
            .distinct()
            .toList();

    RequestMappingInfo info = null;

    ArrayList<AnnotationDescriptor> mappingDescriptors = new ArrayList<>();
    ArrayList<AnnotationDescriptor> exchangeDescriptors = new ArrayList<>();

    for (var descriptor : descriptors) {
      if (descriptor.annotation instanceof RequestMapping) {
        mappingDescriptors.add(descriptor);
      }
      else if (exchangeType != null && exchangeType.isInstance(descriptor.annotation)) {
        exchangeDescriptors.add(descriptor);
      }
    }

    if (!mappingDescriptors.isEmpty()) {
      checkMultipleAnnotations(element, mappingDescriptors);
      info = createRequestMappingInfo((RequestMapping) mappingDescriptors.get(0).annotation, getCustomCondition(element));
    }

    if (!exchangeDescriptors.isEmpty()) {
      checkMultipleAnnotations(element, info, mappingDescriptors, exchangeDescriptors);
      info = new HttpExchangeDelegate().createRequestMappingInfo(exchangeDescriptors.get(0).annotation, getCustomCondition(element));
    }

    if (info != null && getApiVersionStrategy() instanceof DefaultApiVersionStrategy davs) {
      String version = info.getVersionCondition().getVersion();
      if (version != null) {
        davs.addMappedVersion(version);
      }
    }
    return info;
  }

  /**
   * Provide a custom method-level or type-level request condition.
   * The custom {@link RequestCondition} can be of any type so long as the
   * same condition type is returned from all calls to this method in order
   * to ensure custom request conditions can be combined and compared.
   * <p>Consider extending {@link AbstractRequestCondition} for custom
   * condition types and using {@link CompositeRequestCondition} to provide
   * multiple custom conditions.
   *
   * @param element the handler method or handler type for which to create the condition
   * @return the condition, or {@code null}
   */
  protected @Nullable RequestCondition<?> getCustomCondition(AnnotatedElement element) {
    return null;
  }

  /**
   * Create a {@link RequestMappingInfo} from the supplied
   * {@link RequestMapping @RequestMapping} annotation, which is either
   * a directly declared annotation, a meta-annotation, or the synthesized
   * result of merging annotation attributes within an annotation hierarchy.
   */
  protected RequestMappingInfo createRequestMappingInfo(RequestMapping requestMapping, @Nullable RequestCondition<?> customCondition) {
    var builder = RequestMappingInfo.paths(resolveEmbeddedValuesInPatterns(requestMapping.path()))
            .params(requestMapping.params())
            .methods(requestMapping.method())
            .combine(requestMapping.combine())
            .headers(requestMapping.headers())
            .consumes(requestMapping.consumes())
            .produces(requestMapping.produces())
            .version(requestMapping.version())
            .mappingName(requestMapping.name());

    if (customCondition != null) {
      builder.customCondition(customCondition);
    }
    return builder.options(this.config).build();
  }

  private void checkMultipleAnnotations(AnnotatedElement element, List<AnnotationDescriptor> mappingDescriptors) {
    if (logger.isWarnEnabled() && mappingDescriptors.size() > 1) {
      logger.warn("Multiple @RequestMapping annotations found on {}, but only the first will be used: {}",
              element, mappingDescriptors);
    }
  }

  private static void checkMultipleAnnotations(AnnotatedElement element, @Nullable RequestMappingInfo info,
          List<AnnotationDescriptor> mappingDescriptors, List<AnnotationDescriptor> exchangeDescriptors) {
    if (info != null) {
      throw new IllegalStateException("%s is annotated with @RequestMapping and @HttpExchange annotations, but only one is allowed: %s"
              .formatted(element, Stream.of(mappingDescriptors, exchangeDescriptors).flatMap(List::stream).toList()));
    }

    if (exchangeDescriptors.size() != 1) {
      throw new IllegalStateException("Multiple @HttpExchange annotations found on %s, but only one is allowed: %s"
              .formatted(element, exchangeDescriptors));
    }
  }

  private static String[] toStringArray(String value) {
    return StringUtils.hasText(value) ? new String[] { value } : Constant.EMPTY_STRING_ARRAY;
  }

  private static HttpMethod[] toMethodArray(String method) {
    return StringUtils.hasText(method) ?
            new HttpMethod[] { HttpMethod.valueOf(method) } : EMPTY_REQUEST_METHOD_ARRAY;
  }

  /**
   * Resolve placeholder values in the given array of patterns.
   *
   * @param patterns the patterns to resolve
   * @return a new array with updated patterns
   */
  protected String[] resolveEmbeddedValuesInPatterns(String[] patterns) {
    StringValueResolver embeddedValueResolver = this.embeddedValueResolver;
    if (embeddedValueResolver == null) {
      return patterns;
    }
    else {
      String[] resolvedPatterns = new String[patterns.length];
      for (int i = 0; i < patterns.length; i++) {
        resolvedPatterns[i] = embeddedValueResolver.resolveStringValue(patterns[i]);
      }
      return resolvedPatterns;
    }
  }

  @Override
  public void registerMapping(RequestMappingInfo mapping, Object handler, Method method) {
    registerHandlerMethod(handler, method, mapping);
  }

  /**
   * {@inheritDoc}
   * <p><strong>Note:</strong> To create the {@link RequestMappingInfo},
   * please use {@link #getBuilderConfiguration()} and set the options on
   * {@link RequestMappingInfo.Builder#options(RequestMappingInfo.BuilderConfiguration)}
   * to match how this {@code HandlerMapping} is configured. This
   * is important for example to ensure use of
   * {@link infra.web.util.pattern.PathPattern} or
   * {@link PathMatcher} based matching.
   *
   * @param handler the bean name of the handler or the handler instance
   * @param method the method to register
   * @param mapping the mapping conditions associated with the handler method
   */
  @Override
  protected HandlerMethod registerHandlerMethod(Object handler, Method method, RequestMappingInfo mapping) {
    HandlerMethod handlerMethod = super.registerHandlerMethod(handler, method, mapping);
    updateConsumesCondition(mapping, handlerMethod);
    return handlerMethod;
  }

  private void updateConsumesCondition(RequestMappingInfo info, HandlerMethod handlerMethod) {
    ConsumesRequestCondition condition = info.getConsumesCondition();
    if (!condition.isEmpty()) {
      for (MethodParameter parameter : handlerMethod.getParameters()) {
        RequestBody requestBody = parameter.getParameterAnnotation(RequestBody.class);
        if (requestBody != null) {
          condition.setBodyRequired(requestBody.required() && !parameter.isNullable());
          break;
        }
      }
    }
  }

  @Override
  protected @Nullable CorsConfiguration initCorsConfiguration(Object handler,
          HandlerMethod handlerMethod, Method method, RequestMappingInfo mappingInfo) {
    Class<?> beanType = handlerMethod.getBeanType();
    CrossOrigin typeAnnotation = AnnotatedElementUtils.findMergedAnnotation(beanType, CrossOrigin.class);
    CrossOrigin methodAnnotation = AnnotatedElementUtils.findMergedAnnotation(method, CrossOrigin.class);

    if (typeAnnotation == null && methodAnnotation == null) {
      return null;
    }

    CorsConfiguration config = new CorsConfiguration();
    updateCorsConfig(config, typeAnnotation);
    updateCorsConfig(config, methodAnnotation);

    if (CollectionUtils.isEmpty(config.getAllowedMethods())) {
      for (HttpMethod allowedMethod : mappingInfo.getMethodsCondition().getMethods()) {
        config.addAllowedMethod(allowedMethod.name());
      }
    }
    return config.applyPermitDefaultValues();
  }

  private void updateCorsConfig(CorsConfiguration config, @Nullable CrossOrigin annotation) {
    if (annotation == null) {
      return;
    }
    for (String origin : annotation.origins()) {
      config.addAllowedOrigin(resolveCorsAnnotationValue(origin));
    }
    for (String patterns : annotation.originPatterns()) {
      config.addAllowedOriginPattern(resolveCorsAnnotationValue(patterns));
    }
    for (HttpMethod method : annotation.methods()) {
      config.addAllowedMethod(method.name());
    }
    for (String header : annotation.allowedHeaders()) {
      config.addAllowedHeader(resolveCorsAnnotationValue(header));
    }
    for (String header : annotation.exposedHeaders()) {
      config.addExposedHeader(resolveCorsAnnotationValue(header));
    }

    String allowCredentials = resolveCorsAnnotationValue(annotation.allowCredentials());
    if ("true".equalsIgnoreCase(allowCredentials)) {
      config.setAllowCredentials(true);
    }
    else if ("false".equalsIgnoreCase(allowCredentials)) {
      config.setAllowCredentials(false);
    }
    else if (!allowCredentials.isEmpty()) {
      throw new IllegalStateException(
              "@CrossOrigin's allowCredentials value must be \"true\", \"false\", or an empty string (\"\"): current value is [%s]"
                      .formatted(allowCredentials));
    }

    if (annotation.maxAge() >= 0) {
      config.setMaxAge(annotation.maxAge());
    }
  }

  private String resolveCorsAnnotationValue(String value) {
    if (embeddedValueResolver != null) {
      String resolved = embeddedValueResolver.resolveStringValue(value);
      return resolved != null ? resolved : "";
    }
    else {
      return value;
    }
  }

  private static class AnnotationDescriptor {

    public final Annotation annotation;

    public final MergedAnnotation<?> root;

    AnnotationDescriptor(MergedAnnotation<Annotation> mergedAnnotation) {
      this.annotation = mergedAnnotation.synthesize();
      this.root = mergedAnnotation.getRoot();
    }

    @Override
    public boolean equals(Object obj) {
      return (obj instanceof AnnotationDescriptor that && this.annotation.equals(that.annotation));
    }

    @Override
    public int hashCode() {
      return this.annotation.hashCode();
    }

    @Override
    public String toString() {
      return this.root.synthesize().toString();
    }

  }

  private final class HttpExchangeDelegate {

    /**
     * Create a {@link RequestMappingInfo} from the supplied
     * {@link HttpExchange @HttpExchange} annotation, or meta-annotation,
     * or synthesized result of merging annotation attributes within an
     * annotation hierarchy.
     */
    public RequestMappingInfo createRequestMappingInfo(Annotation annotation, @Nullable RequestCondition<?> customCondition) {
      HttpExchange httpExchange = (HttpExchange) annotation;
      var builder = RequestMappingInfo.paths(
                      resolveEmbeddedValuesInPatterns(toStringArray(httpExchange.value())))
              .methods(toMethodArray(httpExchange.method()))
              .consumes(toStringArray(httpExchange.contentType()))
              .combine(true)
              .produces(httpExchange.accept())
              .headers(httpExchange.headers());

      if (customCondition != null) {
        builder.customCondition(customCondition);
      }

      return builder.options(config).build();
    }
  }

}
