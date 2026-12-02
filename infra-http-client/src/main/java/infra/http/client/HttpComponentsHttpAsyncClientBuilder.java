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

import org.apache.hc.client5.http.DnsResolver;
import org.apache.hc.client5.http.SystemDefaultDnsResolver;
import org.apache.hc.client5.http.async.HttpAsyncClient;
import org.apache.hc.client5.http.config.ConnectionConfig;
import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.cookie.StandardCookieSpec;
import org.apache.hc.client5.http.impl.async.CloseableHttpAsyncClient;
import org.apache.hc.client5.http.impl.async.HttpAsyncClientBuilder;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManager;
import org.apache.hc.client5.http.impl.nio.PoolingAsyncClientConnectionManagerBuilder;
import org.apache.hc.core5.http.nio.ssl.TlsStrategy;
import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;
import java.util.function.Function;

import infra.core.ssl.SslBundle;
import infra.util.Assert;

import static infra.http.client.HttpComponentsHttpClientBuilder.createConnectionConfig;

/**
 * Builder that can be used to create a
 * <a href="https://hc.apache.org/httpcomponents-client-ga/">Apache HttpComponents</a>
 * {@link HttpAsyncClient}.
 *
 * @author Phillip Webb
 * @author Andy Wilkinson
 * @author Scott Frederick
 * @since 1.0
 */
public final class HttpComponentsHttpAsyncClientBuilder {

  private final Consumer<HttpAsyncClientBuilder> customizer;

  private final Consumer<PoolingAsyncClientConnectionManagerBuilder> connectionManagerCustomizer;

  private final Consumer<ConnectionConfig.Builder> connectionConfigCustomizer;

  private final Consumer<RequestConfig.Builder> defaultRequestConfigCustomizer;

  private final Function<@Nullable SslBundle, @Nullable TlsStrategy> tlsStrategyFactory;

  private final DnsResolver dnsResolver;

  public HttpComponentsHttpAsyncClientBuilder() {
    this(Empty.consumer(), Empty.consumer(), Empty.consumer(), Empty.consumer(),
            HttpComponentsSslBundleTlsStrategy::get, SystemDefaultDnsResolver.INSTANCE);
  }

  private HttpComponentsHttpAsyncClientBuilder(Consumer<HttpAsyncClientBuilder> customizer,
          Consumer<PoolingAsyncClientConnectionManagerBuilder> connectionManagerCustomizer,
          Consumer<ConnectionConfig.Builder> connectionConfigCustomizer,
          Consumer<RequestConfig.Builder> defaultRequestConfigCustomizer,
          Function<@Nullable SslBundle, @Nullable TlsStrategy> tlsStrategyFactory, DnsResolver dnsResolver) {
    this.customizer = customizer;
    this.connectionManagerCustomizer = connectionManagerCustomizer;
    this.connectionConfigCustomizer = connectionConfigCustomizer;
    this.defaultRequestConfigCustomizer = defaultRequestConfigCustomizer;
    this.tlsStrategyFactory = tlsStrategyFactory;
    this.dnsResolver = dnsResolver;
  }

  /**
   * Return a new {@link HttpComponentsHttpAsyncClientBuilder} that applies additional
   * customization to the underlying {@link HttpAsyncClientBuilder}.
   *
   * @param customizer the customizer to apply
   * @return a new {@link HttpComponentsHttpAsyncClientBuilder} instance
   */
  public HttpComponentsHttpAsyncClientBuilder withCustomizer(Consumer<HttpAsyncClientBuilder> customizer) {
    Assert.notNull(customizer, "'customizer' is required");
    return new HttpComponentsHttpAsyncClientBuilder(this.customizer.andThen(customizer),
            this.connectionManagerCustomizer, this.connectionConfigCustomizer, this.defaultRequestConfigCustomizer,
            this.tlsStrategyFactory, this.dnsResolver);
  }

  /**
   * Return a new {@link HttpComponentsHttpAsyncClientBuilder} that applies additional
   * customization to the underlying {@link PoolingAsyncClientConnectionManagerBuilder}.
   *
   * @param connectionManagerCustomizer the customizer to apply
   * @return a new {@link HttpComponentsHttpAsyncClientBuilder} instance
   */
  public HttpComponentsHttpAsyncClientBuilder withConnectionManagerCustomizer(
          Consumer<PoolingAsyncClientConnectionManagerBuilder> connectionManagerCustomizer) {
    Assert.notNull(connectionManagerCustomizer, "'connectionManagerCustomizer' is required");
    return new HttpComponentsHttpAsyncClientBuilder(this.customizer,
            this.connectionManagerCustomizer.andThen(connectionManagerCustomizer), this.connectionConfigCustomizer,
            this.defaultRequestConfigCustomizer, this.tlsStrategyFactory, this.dnsResolver);
  }

  /**
   * Return a new {@link HttpComponentsHttpAsyncClientBuilder} that applies additional
   * customization to the underlying
   * {@link org.apache.hc.client5.http.config.ConnectionConfig.Builder}.
   *
   * @param connectionConfigCustomizer the customizer to apply
   * @return a new {@link HttpComponentsHttpAsyncClientBuilder} instance
   */
  public HttpComponentsHttpAsyncClientBuilder withConnectionConfigCustomizer(
          Consumer<ConnectionConfig.Builder> connectionConfigCustomizer) {
    Assert.notNull(connectionConfigCustomizer, "'connectionConfigCustomizer' is required");
    return new HttpComponentsHttpAsyncClientBuilder(this.customizer, this.connectionManagerCustomizer,
            this.connectionConfigCustomizer.andThen(connectionConfigCustomizer),
            this.defaultRequestConfigCustomizer, this.tlsStrategyFactory, this.dnsResolver);
  }

  /**
   * Return a new {@link HttpComponentsHttpAsyncClientBuilder} with a replacement
   * {@link TlsStrategy} factory.
   *
   * @param tlsStrategyFactory the new factory used to create a {@link TlsStrategy} for
   * a given {@link SslBundle}
   * @return a new {@link HttpComponentsHttpAsyncClientBuilder} instance
   */
  public HttpComponentsHttpAsyncClientBuilder withTlsStrategyFactory(
          Function<@Nullable SslBundle, @Nullable TlsStrategy> tlsStrategyFactory) {
    Assert.notNull(tlsStrategyFactory, "'tlsStrategyFactory' is required");
    return new HttpComponentsHttpAsyncClientBuilder(this.customizer, this.connectionManagerCustomizer,
            this.connectionConfigCustomizer, this.defaultRequestConfigCustomizer, tlsStrategyFactory, this.dnsResolver);
  }

  /**
   * Return a new {@link HttpComponentsHttpAsyncClientBuilder} that applies additional
   * customization to the underlying
   * {@link org.apache.hc.client5.http.config.RequestConfig.Builder} used for default
   * requests.
   *
   * @param defaultRequestConfigCustomizer the customizer to apply
   * @return a new {@link HttpComponentsHttpAsyncClientBuilder} instance
   */
  public HttpComponentsHttpAsyncClientBuilder withDefaultRequestConfigCustomizer(
          Consumer<RequestConfig.Builder> defaultRequestConfigCustomizer) {
    Assert.notNull(defaultRequestConfigCustomizer, "'defaultRequestConfigCustomizer' is required");
    return new HttpComponentsHttpAsyncClientBuilder(this.customizer, this.connectionManagerCustomizer,
            this.connectionConfigCustomizer,
            this.defaultRequestConfigCustomizer.andThen(defaultRequestConfigCustomizer), this.tlsStrategyFactory,
            this.dnsResolver);
  }

  /**
   * Return a new builder with a replacement {@link DnsResolver}.
   *
   * @param dnsResolver the DNS resolver to use
   * @return a new {@link HttpComponentsHttpAsyncClientBuilder} instance
   */
  public HttpComponentsHttpAsyncClientBuilder withDnsResolver(DnsResolver dnsResolver) {
    Assert.notNull(dnsResolver, "DnsResolver is required");
    return new HttpComponentsHttpAsyncClientBuilder(this.customizer, this.connectionManagerCustomizer,
            this.connectionConfigCustomizer, this.defaultRequestConfigCustomizer, this.tlsStrategyFactory, dnsResolver);
  }

  /**
   * Build a new {@link HttpAsyncClient} instance with the given settings applied.
   *
   * @param settings the settings to apply
   * @return a new {@link CloseableHttpAsyncClient} instance
   */
  public CloseableHttpAsyncClient build(@Nullable HttpClientSettings settings) {
    settings = (settings != null) ? settings : HttpClientSettings.defaults();
    HttpAsyncClientBuilder builder = HttpAsyncClientBuilder.create()
            .useSystemProperties()
            .setRedirectStrategy(HttpComponentsRedirectStrategy.get(settings.redirects()))
            .setConnectionManager(createConnectionManager(settings))
            .setDefaultRequestConfig(createDefaultRequestConfig(settings));
    this.customizer.accept(builder);
    return builder.build();
  }

  private PoolingAsyncClientConnectionManager createConnectionManager(HttpClientSettings settings) {
    var builder = PoolingAsyncClientConnectionManagerBuilder.create()
            .useSystemProperties();

    if (settings.sslBundle() != null) {
      TlsStrategy strategy = tlsStrategyFactory.apply(settings.sslBundle());
      if (strategy != null) {
        builder.setTlsStrategy(strategy);
      }
    }

    builder.setDefaultConnectionConfig(createConnectionConfig(settings, connectionConfigCustomizer));
    this.connectionManagerCustomizer.accept(builder);
    if (settings.inetAddressFilter() != null) {
      builder.setDnsResolver(new HttpComponentsFilteredDnsResolver(this.dnsResolver, settings.inetAddressFilter()));
    }
    else if (this.dnsResolver != SystemDefaultDnsResolver.INSTANCE) {
      builder.setDnsResolver(this.dnsResolver);
    }
    return builder.build();
  }

  private RequestConfig createDefaultRequestConfig(HttpClientSettings settings) {
    RequestConfig.Builder builder = RequestConfig.custom();
    if (settings.cookieHandling() != null) {
      String cookieSpec = switch (settings.cookieHandling()) {
        case ENABLE_WHEN_POSSIBLE, ENABLE -> StandardCookieSpec.STRICT;
        case DISABLE -> StandardCookieSpec.IGNORE;
      };
      builder.setCookieSpec(cookieSpec);
    }
    this.defaultRequestConfigCustomizer.accept(builder);
    return builder.build();
  }

}
