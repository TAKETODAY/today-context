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

package infra.http.client;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import infra.util.Assert;
import infra.util.ClassUtils;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.client.HttpClientConfig;
import reactor.netty.transport.ClientTransport.ResolvedAddressSelector;

/**
 * Builder for {@link ClientHttpRequestFactoryBuilder#reactor()}.
 *
 * @author Phillip Webb
 * @author Andy Wilkinson
 * @author Scott Frederick
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public final class ReactorClientHttpRequestFactoryBuilder extends AbstractClientHttpRequestFactoryBuilder<ReactorClientHttpRequestFactory> {

  private final ReactorHttpClientBuilder httpClientBuilder;

  ReactorClientHttpRequestFactoryBuilder() {
    this(null, new ReactorHttpClientBuilder());
  }

  private ReactorClientHttpRequestFactoryBuilder(@Nullable List<Consumer<ReactorClientHttpRequestFactory>> customizers, ReactorHttpClientBuilder httpClientBuilder) {
    super(customizers);
    this.httpClientBuilder = httpClientBuilder;
  }

  @Override
  public ReactorClientHttpRequestFactoryBuilder withCustomizer(Consumer<ReactorClientHttpRequestFactory> customizer) {
    return new ReactorClientHttpRequestFactoryBuilder(mergedCustomizers(customizer), this.httpClientBuilder);
  }

  @Override
  public ReactorClientHttpRequestFactoryBuilder withCustomizers(Collection<Consumer<ReactorClientHttpRequestFactory>> customizers) {
    return new ReactorClientHttpRequestFactoryBuilder(mergedCustomizers(customizers), this.httpClientBuilder);
  }

  /**
   * Return a new {@link ReactorClientHttpRequestFactoryBuilder} that uses the given
   * {@link infra.http.support.ReactorResourceFactory} to create the underlying {@link HttpClient}.
   *
   * @param reactorResourceFactory the {@link infra.http.support.ReactorResourceFactory} to use
   * @return a new {@link ReactorClientHttpRequestFactoryBuilder} instance
   */
  public ReactorClientHttpRequestFactoryBuilder withReactorResourceFactory(infra.http.support.ReactorResourceFactory reactorResourceFactory) {
    Assert.notNull(reactorResourceFactory, "'reactorResourceFactory' is required");
    return new ReactorClientHttpRequestFactoryBuilder(getCustomizers(),
            this.httpClientBuilder.withReactorResourceFactory(reactorResourceFactory));
  }

  /**
   * Return a new {@link ReactorClientHttpRequestFactoryBuilder} that uses the given
   * factory to create the underlying {@link HttpClient}.
   *
   * @param factory the factory to use
   * @return a new {@link ReactorClientHttpRequestFactoryBuilder} instance
   */
  public ReactorClientHttpRequestFactoryBuilder withHttpClientFactory(Supplier<HttpClient> factory) {
    Assert.notNull(factory, "'factory' is required");
    return new ReactorClientHttpRequestFactoryBuilder(getCustomizers(),
            this.httpClientBuilder.withHttpClientFactory(factory));
  }

  /**
   * Return a new {@link ReactorClientHttpRequestFactoryBuilder} that applies additional
   * customization to the underlying {@link HttpClient}.
   *
   * @param operator the customizer to apply
   * @return a new {@link ReactorClientHttpRequestFactoryBuilder} instance
   */
  public ReactorClientHttpRequestFactoryBuilder withHttpClientCustomizer(UnaryOperator<HttpClient> operator) {
    Assert.notNull(operator, "'httpClientCustomizer' is required");
    return new ReactorClientHttpRequestFactoryBuilder(getCustomizers(),
            this.httpClientBuilder.withHttpClientCustomizer(operator));
  }

  /**
   * Return a new {@link ReactorClientHttpRequestFactoryBuilder} that applies the given
   * customizer. This can be useful for applying pre-packaged customizations.
   *
   * @param customizer the customizer to apply
   * @return a new {@link ReactorClientHttpRequestFactoryBuilder}
   */
  public ReactorClientHttpRequestFactoryBuilder with(UnaryOperator<ReactorClientHttpRequestFactoryBuilder> customizer) {
    return customizer.apply(this);
  }

  @Override
  protected ReactorClientHttpRequestFactory createClientHttpRequestFactory(HttpClientSettings settings) {
    HttpClient httpClient = httpClientBuilder.build(settings.withTimeouts(null, null));
    ReactorClientHttpRequestFactory requestFactory = new ReactorClientHttpRequestFactory(httpClient);

    if (settings.connectTimeout() != null) {
      requestFactory.setConnectTimeout(Math.toIntExact(settings.connectTimeout().toMillis()));
    }

    if (settings.readTimeout() != null) {
      requestFactory.setReadTimeout(settings.readTimeout().toMillis());
    }

    return requestFactory;
  }

  /**
   * Return a new builder with the given resolved address selector. Use this method
   * rather than a customizer so the configured address filter can wrap the selector.
   *
   * @param resolvedAddressSelector the resolved address selector to use
   * @return a new {@link ReactorClientHttpRequestFactoryBuilder} instance
   */
  public ReactorClientHttpRequestFactoryBuilder withResolvedAddressSelector(
          ResolvedAddressSelector<? super HttpClientConfig> resolvedAddressSelector) {
    return new ReactorClientHttpRequestFactoryBuilder(getCustomizers(),
            this.httpClientBuilder.withResolvedAddressSelector(resolvedAddressSelector));
  }

  static class Classes {

    static final String HTTP_CLIENT = "reactor.netty.http.client.HttpClient";

    static boolean present(@Nullable ClassLoader classLoader) {
      return ClassUtils.isPresent(HTTP_CLIENT, classLoader);
    }

  }

}
