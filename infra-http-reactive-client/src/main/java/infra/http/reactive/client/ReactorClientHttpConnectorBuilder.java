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

package infra.http.reactive.client;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import infra.http.client.HttpClientSettings;
import infra.http.client.ReactorHttpClientBuilder;
import infra.http.support.ReactorResourceFactory;
import infra.util.Assert;
import infra.util.ClassUtils;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.client.HttpClientConfig;
import reactor.netty.transport.ClientTransport.ResolvedAddressSelector;

/**
 * Builder for {@link ClientHttpConnectorBuilder#reactor()}.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public final class ReactorClientHttpConnectorBuilder
        extends AbstractClientHttpConnectorBuilder<ReactorClientHttpConnector> {

  private final ReactorHttpClientBuilder httpClientBuilder;

  ReactorClientHttpConnectorBuilder() {
    this(null, new ReactorHttpClientBuilder());
  }

  private ReactorClientHttpConnectorBuilder(@Nullable List<Consumer<ReactorClientHttpConnector>> customizers,
          ReactorHttpClientBuilder httpClientBuilder) {
    super(customizers);
    this.httpClientBuilder = httpClientBuilder;
  }

  @Override
  public ReactorClientHttpConnectorBuilder withCustomizer(Consumer<ReactorClientHttpConnector> customizer) {
    return new ReactorClientHttpConnectorBuilder(mergedCustomizers(customizer), this.httpClientBuilder);
  }

  @Override
  public ReactorClientHttpConnectorBuilder withCustomizers(
          Collection<Consumer<ReactorClientHttpConnector>> customizers) {
    return new ReactorClientHttpConnectorBuilder(mergedCustomizers(customizers), this.httpClientBuilder);
  }

  /**
   * Return a new {@link ReactorClientHttpConnectorBuilder} that uses the given
   * {@link ReactorResourceFactory} to create the underlying {@link HttpClient}.
   *
   * @param reactorResourceFactory the {@link ReactorResourceFactory} to use
   * @return a new {@link ReactorClientHttpConnectorBuilder} instance
   */
  public ReactorClientHttpConnectorBuilder withReactorResourceFactory(ReactorResourceFactory reactorResourceFactory) {
    Assert.notNull(reactorResourceFactory, "'reactorResourceFactory' is required");
    return new ReactorClientHttpConnectorBuilder(getCustomizers(),
            this.httpClientBuilder.withReactorResourceFactory(reactorResourceFactory));
  }

  /**
   * Return a new {@link ReactorClientHttpConnectorBuilder} that uses the given factory
   * to create the underlying {@link HttpClient}.
   *
   * @param factory the factory to use
   * @return a new {@link ReactorClientHttpConnectorBuilder} instance
   */
  public ReactorClientHttpConnectorBuilder withHttpClientFactory(Supplier<HttpClient> factory) {
    Assert.notNull(factory, "'factory' is required");
    return new ReactorClientHttpConnectorBuilder(getCustomizers(),
            this.httpClientBuilder.withHttpClientFactory(factory));
  }

  /**
   * Return a new {@link ReactorClientHttpConnectorBuilder} that applies additional
   * customization to the underlying {@link HttpClient}.
   *
   * @param httpClientCustomizer the customizer to apply
   * @return a new {@link ReactorClientHttpConnectorBuilder} instance
   */
  public ReactorClientHttpConnectorBuilder withHttpClientCustomizer(UnaryOperator<HttpClient> httpClientCustomizer) {
    Assert.notNull(httpClientCustomizer, "'httpClientCustomizer' is required");
    return new ReactorClientHttpConnectorBuilder(getCustomizers(),
            this.httpClientBuilder.withHttpClientCustomizer(httpClientCustomizer));
  }

  /**
   * Return a new {@link ReactorClientHttpConnectorBuilder} that applies the given
   * customizer. This can be useful for applying pre-packaged customizations.
   *
   * @param customizer the customizer to apply
   * @return a new {@link ReactorClientHttpConnectorBuilder}
   */
  public ReactorClientHttpConnectorBuilder with(UnaryOperator<ReactorClientHttpConnectorBuilder> customizer) {
    return customizer.apply(this);
  }

  @Override
  protected ReactorClientHttpConnector createClientHttpConnector(HttpClientSettings settings) {
    HttpClient httpClient = this.httpClientBuilder.build(settings);
    return new ReactorClientHttpConnector(httpClient);
  }

  /**
   * Return a new builder with the given resolved address selector. Use this method
   * rather than a customizer so the configured address filter can wrap the selector.
   *
   * @param resolvedAddressSelector the resolved address selector to use
   * @return a new {@link ReactorClientHttpConnectorBuilder} instance
   */
  public ReactorClientHttpConnectorBuilder withResolvedAddressSelector(
          ResolvedAddressSelector<? super HttpClientConfig> resolvedAddressSelector) {
    return new ReactorClientHttpConnectorBuilder(getCustomizers(),
            this.httpClientBuilder.withResolvedAddressSelector(resolvedAddressSelector));
  }

  static class Classes {

    static final String HTTP_CLIENT = "reactor.netty.http.client.HttpClient";

    static final String CONNECTOR = "infra.http.reactive.client.ReactorClientHttpConnector";

    static boolean present(@Nullable ClassLoader classLoader) {
      return ClassUtils.isPresent(HTTP_CLIENT, classLoader) && ClassUtils.isPresent(CONNECTOR, classLoader);
    }

  }

}
