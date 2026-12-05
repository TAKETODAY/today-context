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

package infra.webclient;

import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Predicate;

import infra.http.HttpHeaders;
import infra.http.HttpStatusCode;
import infra.http.codec.ClientCodecConfigurer;
import infra.http.reactive.client.ClientHttpConnector;
import infra.http.reactive.client.HttpComponentsClientHttpConnector;
import infra.http.reactive.client.JdkClientHttpConnector;
import infra.http.reactive.client.ReactorClientHttpConnector;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.CollectionUtils;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import infra.web.client.ApiVersionInserter;
import infra.web.util.DefaultUriBuilderFactory;
import infra.web.util.UriBuilderFactory;
import infra.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

/**
 * Default implementation of {@link WebClient.Builder}.
 *
 * @author Rossen Stoyanchev
 * @author Brian Clozel
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
final class DefaultWebClientBuilder implements WebClient.Builder {

  private static final boolean reactorClientPresent;

  private static final boolean httpComponentsClientPresent;

  static {
    ClassLoader loader = DefaultWebClientBuilder.class.getClassLoader();
    reactorClientPresent = ClassUtils.isPresent("reactor.netty.http.client.HttpClient", loader)
            && ClassUtils.isPresent("infra.http.reactive.client.ReactorClientHttpConnector", loader);
    httpComponentsClientPresent = ClassUtils.isPresent("org.apache.hc.client5.http.impl.async.CloseableHttpAsyncClient", loader)
            && ClassUtils.isPresent("org.apache.hc.core5.reactive.ReactiveDataConsumer", loader);
  }

  @Nullable
  private URI baseURI;

  @Nullable
  private Map<String, ?> defaultUriVariables;

  @Nullable
  private UriBuilderFactory uriBuilderFactory;

  @Nullable
  private HttpHeaders defaultHeaders;

  @Nullable
  private MultiValueMap<String, String> defaultCookies;

  @Nullable
  private Consumer<WebClient.RequestHeadersSpec<?>> defaultRequest;

  @Nullable
  private Map<Predicate<HttpStatusCode>, Function<ClientResponse, Mono<? extends Throwable>>> statusHandlers;

  @Nullable
  private List<ExchangeFilterFunction> filters;

  @Nullable
  private ClientHttpConnector connector;

  @Nullable
  private ExchangeStrategies strategies;

  @Nullable
  private List<Consumer<ExchangeStrategies.Builder>> strategiesConfigurers;

  @Nullable
  private ExchangeFunction exchangeFunction;

  @Nullable
  private ApiVersionInserter apiVersionInserter;

  @Nullable
  private Object defaultApiVersion;

  public DefaultWebClientBuilder() {
  }

  public DefaultWebClientBuilder(DefaultWebClientBuilder other) {
    Assert.notNull(other, "DefaultWebClientBuilder is required");

    this.baseURI = other.baseURI;
    this.defaultUriVariables = (other.defaultUriVariables != null ?
            new LinkedHashMap<>(other.defaultUriVariables) : null);
    this.uriBuilderFactory = other.uriBuilderFactory;

    this.defaultHeaders = other.defaultHeaders != null ? HttpHeaders.copyOf(other.defaultHeaders) : null;

    this.defaultRequest = other.defaultRequest;
    this.defaultApiVersion = other.defaultApiVersion;
    this.apiVersionInserter = other.apiVersionInserter;
    this.defaultCookies = (other.defaultCookies != null ? MultiValueMap.copyOf(other.defaultCookies).deepCopy() : null);
    this.statusHandlers = (other.statusHandlers != null ? new LinkedHashMap<>(other.statusHandlers) : null);
    this.filters = (other.filters != null ? new ArrayList<>(other.filters) : null);

    this.connector = other.connector;
    this.strategies = other.strategies;
    this.strategiesConfigurers = (other.strategiesConfigurers != null ?
            new ArrayList<>(other.strategiesConfigurers) : null);
    this.exchangeFunction = other.exchangeFunction;
  }

  @Override
  public WebClient.Builder baseURI(@Nullable String baseURI) {
    if (baseURI != null) {
      this.baseURI = URI.create(baseURI);
    }
    return this;
  }

  @Override
  public WebClient.Builder baseURI(@Nullable URI baseURI) {
    this.baseURI = baseURI;
    return this;
  }

  @Override
  public WebClient.Builder defaultUriVariables(@Nullable Map<String, ?> defaultUriVariables) {
    this.defaultUriVariables = defaultUriVariables;
    return this;
  }

  @Override
  public WebClient.Builder uriBuilderFactory(@Nullable UriBuilderFactory uriBuilderFactory) {
    this.uriBuilderFactory = uriBuilderFactory;
    return this;
  }

  @Override
  public WebClient.Builder defaultHeader(String header, String... values) {
    initHeaders().setOrRemove(header, values);
    return this;
  }

  @Override
  public WebClient.Builder defaultHeaders(Consumer<HttpHeaders> headersConsumer) {
    headersConsumer.accept(initHeaders());
    return this;
  }

  @Override
  public WebClient.Builder defaultHeaders(HttpHeaders headers) {
    initHeaders().setAll(headers);
    return this;
  }

  @Override
  public WebClient.Builder defaultApiVersion(Object version) {
    this.defaultApiVersion = version;
    return this;
  }

  @Override
  public WebClient.Builder apiVersionInserter(@Nullable ApiVersionInserter apiVersionInserter) {
    this.apiVersionInserter = apiVersionInserter;
    return this;
  }

  private HttpHeaders initHeaders() {
    if (this.defaultHeaders == null) {
      this.defaultHeaders = HttpHeaders.forWritable();
    }
    return this.defaultHeaders;
  }

  @Override
  public WebClient.Builder defaultCookie(String cookie, String... values) {
    initCookies().setOrRemove(cookie, values);
    return this;
  }

  @Override
  public WebClient.Builder defaultCookies(Consumer<MultiValueMap<String, String>> cookiesConsumer) {
    cookiesConsumer.accept(initCookies());
    return this;
  }

  @Override
  public WebClient.Builder defaultCookies(MultiValueMap<String, String> cookies) {
    initHeaders().setAll(cookies);
    return this;
  }

  private MultiValueMap<String, String> initCookies() {
    if (this.defaultCookies == null) {
      this.defaultCookies = new LinkedMultiValueMap<>(3);
    }
    return this.defaultCookies;
  }

  @Override
  public WebClient.Builder defaultRequest(Consumer<WebClient.RequestHeadersSpec<?>> defaultRequest) {
    if (this.defaultRequest != null) {
      this.defaultRequest = this.defaultRequest.andThen(defaultRequest);
    }
    else {
      this.defaultRequest = defaultRequest;
    }
    return this;
  }

  @Override
  public WebClient.Builder defaultStatusHandler(Predicate<HttpStatusCode> statusPredicate,
          Function<ClientResponse, Mono<? extends Throwable>> exceptionFunction) {
    if (statusHandlers == null) {
      this.statusHandlers = new LinkedHashMap<>();
    }
    statusHandlers.put(statusPredicate, exceptionFunction);
    return this;
  }

  @Override
  public WebClient.Builder filter(ExchangeFilterFunction filter) {
    Assert.notNull(filter, "ExchangeFilterFunction is required");
    initFilters().add(filter);
    return this;
  }

  @Override
  public WebClient.Builder filters(Consumer<List<ExchangeFilterFunction>> filtersConsumer) {
    filtersConsumer.accept(initFilters());
    return this;
  }

  private List<ExchangeFilterFunction> initFilters() {
    if (this.filters == null) {
      this.filters = new ArrayList<>();
    }
    return this.filters;
  }

  @Override
  public WebClient.Builder clientConnector(ClientHttpConnector connector) {
    this.connector = connector;
    return this;
  }

  @Override
  public WebClient.Builder codecs(Consumer<ClientCodecConfigurer> configurer) {
    if (this.strategiesConfigurers == null) {
      this.strategiesConfigurers = new ArrayList<>(4);
    }
    this.strategiesConfigurers.add(builder -> builder.codecs(configurer));
    return this;
  }

  @Override
  public WebClient.Builder exchangeStrategies(ExchangeStrategies strategies) {
    this.strategies = strategies;
    return this;
  }

  @Override
  public WebClient.Builder exchangeStrategies(Consumer<ExchangeStrategies.Builder> configurer) {
    if (this.strategiesConfigurers == null) {
      this.strategiesConfigurers = new ArrayList<>(4);
    }
    this.strategiesConfigurers.add(configurer);
    return this;
  }

  @Override
  public WebClient.Builder exchangeFunction(ExchangeFunction exchangeFunction) {
    this.exchangeFunction = exchangeFunction;
    return this;
  }

  @Override
  public WebClient.Builder apply(Consumer<WebClient.Builder> builderConsumer) {
    builderConsumer.accept(this);
    return this;
  }

  @Override
  public WebClient.Builder clone() {
    return new DefaultWebClientBuilder(this);
  }

  @Override
  public WebClient build() {
    ExchangeFunction exchange = exchangeFunction;
    if (exchange == null) {
      ClientHttpConnector connectorToUse = connector;
      if (connectorToUse == null) {
        connectorToUse = initConnector();
      }

      exchange = ExchangeFunctions.create(connectorToUse, initExchangeStrategies());
    }

    exchange = filterExchangeFunction(exchange);

    var defaultHeaders = this.defaultHeaders != null ? HttpHeaders.copyOf(this.defaultHeaders).asReadOnly() : null;
    var defaultCookies = this.defaultCookies != null ? MultiValueMap.copyOf(this.defaultCookies).deepCopy().asReadOnly() : null;

    return new DefaultWebClient(exchange, initUriBuilderFactory(), defaultHeaders, defaultCookies,
            this.defaultRequest, this.statusHandlers, new DefaultWebClientBuilder(this),
            apiVersionInserter, defaultApiVersion);
  }

  private ExchangeFunction filterExchangeFunction(ExchangeFunction exchange) {
    if (filters != null) {
      return filters.stream()
              .reduce(ExchangeFilterFunction::andThen)
              .map(filter -> filter.apply(exchange))
              .orElse(exchange);
    }
    return exchange;
  }

  private ClientHttpConnector initConnector() {
    if (reactorClientPresent) {
      return new ReactorClientHttpConnector();
    }
    else if (httpComponentsClientPresent) {
      return new HttpComponentsClientHttpConnector();
    }
    else {
      return new JdkClientHttpConnector();
    }
  }

  private ExchangeStrategies initExchangeStrategies() {
    if (CollectionUtils.isEmpty(this.strategiesConfigurers)) {
      return strategies != null ? strategies : ExchangeStrategies.withDefaults();
    }

    ExchangeStrategies.Builder builder = getOrCreateBuilder();
    for (Consumer<ExchangeStrategies.Builder> configurer : strategiesConfigurers) {
      configurer.accept(builder);
    }
    return builder.build();
  }

  private ExchangeStrategies.Builder getOrCreateBuilder() {
    if (strategies != null) {
      return strategies.mutate();
    }
    return ExchangeStrategies.builder();
  }

  private UriBuilderFactory initUriBuilderFactory() {
    if (this.uriBuilderFactory != null) {
      return this.uriBuilderFactory;
    }

    DefaultUriBuilderFactory factory = baseURI != null
            ? new DefaultUriBuilderFactory(UriComponentsBuilder.forURI(baseURI))
            : new DefaultUriBuilderFactory();
    factory.setDefaultUriVariables(this.defaultUriVariables);
    return factory;
  }

}
