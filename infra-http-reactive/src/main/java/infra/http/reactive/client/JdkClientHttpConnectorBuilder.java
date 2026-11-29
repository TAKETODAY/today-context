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

import java.net.ProxySelector;
import java.net.http.HttpClient;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Executor;
import java.util.function.Consumer;
import java.util.function.UnaryOperator;

import infra.http.client.HttpClientSettings;
import infra.http.client.JdkHttpClientBuilder;
import infra.util.Assert;

/**
 * Builder for {@link ClientHttpConnectorBuilder#jdk()}.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public final class JdkClientHttpConnectorBuilder extends AbstractClientHttpConnectorBuilder<JdkClientHttpConnector> {

  private final JdkHttpClientBuilder httpClientBuilder;

  JdkClientHttpConnectorBuilder() {
    this(null, new JdkHttpClientBuilder());
  }

  private JdkClientHttpConnectorBuilder(@Nullable List<Consumer<JdkClientHttpConnector>> customizers,
          JdkHttpClientBuilder httpClientBuilder) {
    super(customizers);
    this.httpClientBuilder = httpClientBuilder;
  }

  @Override
  public JdkClientHttpConnectorBuilder withCustomizer(Consumer<JdkClientHttpConnector> customizer) {
    return new JdkClientHttpConnectorBuilder(mergedCustomizers(customizer), this.httpClientBuilder);
  }

  @Override
  public JdkClientHttpConnectorBuilder withCustomizers(Collection<Consumer<JdkClientHttpConnector>> customizers) {
    return new JdkClientHttpConnectorBuilder(mergedCustomizers(customizers), this.httpClientBuilder);
  }

  /**
   * Return a new {@link JdkClientHttpConnectorBuilder} that uses the given executor
   * with the underlying {@link java.net.http.HttpClient.Builder}.
   *
   * @param executor the executor to use
   * @return a new {@link JdkClientHttpConnectorBuilder} instance
   */
  public JdkClientHttpConnectorBuilder withExecutor(Executor executor) {
    return new JdkClientHttpConnectorBuilder(getCustomizers(), this.httpClientBuilder.withExecutor(executor));
  }

  /**
   * Return a new builder with a replacement {@link ProxySelector}.
   *
   * @param proxySelector the new proxy selector
   * @return a new {@link JdkClientHttpConnectorBuilder} instance
   */
  public JdkClientHttpConnectorBuilder withProxySelector(ProxySelector proxySelector) {
    return new JdkClientHttpConnectorBuilder(getCustomizers(), this.httpClientBuilder.withProxySelector(proxySelector));
  }

  /**
   * Return a new {@link JdkClientHttpConnectorBuilder} that applies additional
   * customization to the underlying {@link java.net.http.HttpClient.Builder}.
   *
   * @param httpClientCustomizer the customizer to apply
   * @return a new {@link JdkClientHttpConnectorBuilder} instance
   */
  public JdkClientHttpConnectorBuilder withHttpClientCustomizer(Consumer<HttpClient.Builder> httpClientCustomizer) {
    Assert.notNull(httpClientCustomizer, "'httpClientCustomizer' is required");
    return new JdkClientHttpConnectorBuilder(getCustomizers(),
            this.httpClientBuilder.withCustomizer(httpClientCustomizer));
  }

  /**
   * Return a new {@link JdkClientHttpConnectorBuilder} that applies the given
   * customizer. This can be useful for applying pre-packaged customizations.
   *
   * @param customizer the customizer to apply
   * @return a new {@link JdkClientHttpConnectorBuilder}
   */
  public JdkClientHttpConnectorBuilder with(UnaryOperator<JdkClientHttpConnectorBuilder> customizer) {
    return customizer.apply(this);
  }

  @Override
  protected JdkClientHttpConnector createClientHttpConnector(HttpClientSettings settings) {
    HttpClient httpClient = this.httpClientBuilder.build(settings.withReadTimeout(null));
    JdkClientHttpConnector connector = new JdkClientHttpConnector(httpClient);
    if (settings.readTimeout() != null) {
      connector.setReadTimeout(settings.readTimeout());
    }
    return connector;
  }

}
