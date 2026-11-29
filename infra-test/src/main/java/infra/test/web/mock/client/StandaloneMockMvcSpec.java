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

import java.util.Arrays;
import java.time.Duration;
import java.util.function.Supplier;

import infra.format.support.FormattingConversionService;
import infra.http.converter.HttpMessageConverter;
import infra.test.web.mock.setup.ConfigurableMockMvcBuilder;
import infra.test.web.mock.setup.MockMvcBuilders;
import infra.test.web.mock.setup.StandaloneMockMvcBuilder;
import infra.validation.Validator;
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
 * Simple wrapper around a {@link StandaloneMockMvcBuilder} that implements
 * {@link MockMvcWebTestClient.ControllerSpec}.
 *
 * @author Rossen Stoyanchev
 * @since 1.0
 */
class StandaloneMockMvcSpec extends AbstractMockMvcServerSpec<MockMvcWebTestClient.ControllerSpec>
        implements MockMvcWebTestClient.ControllerSpec {

  private final StandaloneMockMvcBuilder mockMvcBuilder;

  StandaloneMockMvcSpec(Object... controllers) {
    this.mockMvcBuilder = MockMvcBuilders.standaloneSetup(controllers);
  }

  @Override
  public StandaloneMockMvcSpec controllerAdvice(Object... controllerAdvice) {
    this.mockMvcBuilder.setControllerAdvice(controllerAdvice);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec messageConverters(HttpMessageConverter<?>... messageConverters) {
    this.mockMvcBuilder.setMessageConverters(messageConverters);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec validator(Validator validator) {
    this.mockMvcBuilder.setValidator(validator);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec conversionService(FormattingConversionService conversionService) {
    this.mockMvcBuilder.setConversionService(conversionService);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec interceptors(HandlerInterceptor... interceptors) {
    mappedInterceptors(null, interceptors);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec mappedInterceptors(
          @Nullable String[] pathPatterns, HandlerInterceptor... interceptors) {

    this.mockMvcBuilder.addMappedInterceptors(pathPatterns, interceptors);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec contentNegotiationManager(ContentNegotiationManager manager) {
    this.mockMvcBuilder.setContentNegotiationManager(manager);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec asyncRequestTimeout(Duration timeout) {
    this.mockMvcBuilder.setAsyncRequestTimeout(timeout);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec customArgumentResolvers(ParameterResolvingStrategy... argumentResolvers) {
    this.mockMvcBuilder.setCustomArgumentResolvers(argumentResolvers);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec customReturnValueHandlers(HandlerMethodReturnValueHandler... handlers) {
    this.mockMvcBuilder.setCustomReturnValueHandlers(handlers);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec handlerExceptionHandlers(HandlerExceptionHandler... exceptionResolvers) {
    this.mockMvcBuilder.setHandlerExceptionHandlers(Arrays.asList(exceptionResolvers));
    return this;
  }

  @Override
  public StandaloneMockMvcSpec viewResolvers(ViewResolver... resolvers) {
    this.mockMvcBuilder.setViewResolvers(resolvers);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec singleView(View view) {
    this.mockMvcBuilder.setSingleView(view);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec localeResolver(LocaleResolver localeResolver) {
    this.mockMvcBuilder.setLocaleResolver(localeResolver);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec redirectModelManager(RedirectModelManager redirectModelManager) {
    this.mockMvcBuilder.setRedirectModelManager(redirectModelManager);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec useTrailingSlashPatternMatch(boolean useTrailingSlashPatternMatch) {
    this.mockMvcBuilder.setUseTrailingSlashPatternMatch(useTrailingSlashPatternMatch);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec placeholderValue(String name, Object value) {
    this.mockMvcBuilder.addPlaceholderValue(name, value);
    return this;
  }

  @Override
  public StandaloneMockMvcSpec customHandlerMapping(Supplier<RequestMappingHandlerMapping> factory) {
    this.mockMvcBuilder.setCustomHandlerMapping(factory);
    return this;
  }

  @Override
  public ConfigurableMockMvcBuilder<?> getMockMvcBuilder() {
    return this.mockMvcBuilder;
  }
}
