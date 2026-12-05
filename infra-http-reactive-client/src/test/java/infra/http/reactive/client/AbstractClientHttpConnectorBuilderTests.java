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
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.Timeout;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.Duration;
import java.util.Set;
import java.util.function.Function;

import javax.net.ssl.SSLHandshakeException;

import infra.core.ssl.SslBundle;
import infra.core.ssl.SslBundleKey;
import infra.core.ssl.SslOptions;
import infra.core.ssl.jks.JksSslStoreBundle;
import infra.core.ssl.jks.JksSslStoreDetails;
import infra.http.HttpMethod;
import infra.http.HttpStatus;
import infra.http.client.AbstractWebServerSupport;
import infra.http.client.FilteredHostException;
import infra.http.client.HttpClientSettings;
import infra.http.client.HttpRedirects;
import infra.http.client.InetAddressFilter;
import infra.http.client.RedirectHandler;
import infra.test.classpath.resources.WithPackageResources;
import infra.web.server.Ssl;
import infra.web.server.WebServer;
import infra.web.server.netty.NettyWebServerFactory;
import infra.webclient.ClientRequest;
import infra.webclient.ClientResponse;
import infra.webclient.ExchangeFunctions;
import infra.webclient.WebClientRequestException;
import io.netty.channel.ChannelHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatException;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Base class for {@link ClientHttpConnectorBuilder} tests.
 *
 * @param <T> The {@link ClientHttpConnector} type
 * @author Phillip Webb
 * @author Andy Wilkinson
 */
@Timeout(60)
abstract class AbstractClientHttpConnectorBuilderTests<T extends ClientHttpConnector> extends AbstractWebServerSupport {

  private static final Function<HttpMethod, HttpStatus> ALWAYS_FOUND = (method) -> HttpStatus.FOUND;

  private final Class<T> connectorType;

  private final ClientHttpConnectorBuilder<T> builder;

  AbstractClientHttpConnectorBuilderTests(Class<T> connectorType, ClientHttpConnectorBuilder<T> builder) {
    this.connectorType = connectorType;
    this.builder = builder;
  }

  @Test
  @SuppressWarnings("NullAway") // Test null check
  void withCustomizerWhenCustomizerIsNullThrowsException() {
    assertThatIllegalArgumentException().isThrownBy(() -> this.builder.withCustomizer(null))
            .withMessage("'customizer' is required");
  }

  @Test
  void buildReturnsConnectorOfExpectedType() {
    T connector = this.builder.build();
    assertThat(connector).isInstanceOf(this.connectorType);
  }

  @Test
  void buildWhenHasConnectTimeout() {
    HttpClientSettings settings = HttpClientSettings.defaults().withConnectTimeout(Duration.ofSeconds(60));
    T connector = this.builder.build(settings);
    assertThat(connectTimeout(connector)).isEqualTo(Duration.ofSeconds(60).toMillis());
  }

  @Test
  void buildWhenHadReadTimeout() {
    HttpClientSettings settings = HttpClientSettings.defaults().withReadTimeout(Duration.ofSeconds(120));
    T connector = this.builder.build(settings);
    assertThat(readTimeout(connector)).isEqualTo(Duration.ofSeconds(120).toMillis());
  }

  @ParameterizedTest
  @WithPackageResources("test.jks")
  @ValueSource(strings = { "GET", "POST" })
  void connectWithSslBundle(String httpMethod) throws Exception {
    NettyWebServerFactory webServerFactory = createWebServerFactory();
    webServerFactory.setSsl(ssl());
    WebServer webServer = webServerFactory.createWebServer();
    try {
      webServer.start();
      int port = webServer.getPort();
      URI uri = new URI("https://localhost:%s".formatted(port));
      ClientHttpConnector insecureConnector = this.builder.build();
      ClientRequest insecureRequest = createRequest(httpMethod, uri);
      assertThatExceptionOfType(WebClientRequestException.class)
              .isThrownBy(() -> getResponse(insecureConnector, insecureRequest))
              .withCauseInstanceOf(SSLHandshakeException.class);
      ClientHttpConnector secureConnector = this.builder.build(HttpClientSettings.ofSslBundle(sslBundle()));
      ClientRequest secureRequest = createRequest(httpMethod, uri);
      ClientResponse secureResponse = getResponse(secureConnector, secureRequest);
      assertThat(secureResponse.bodyToMono(String.class).block())
              .contains("Received " + httpMethod + " request to /");
    }
    finally {
      shutdownGracefully(webServer);
    }
  }

  @ParameterizedTest
  @WithPackageResources("test.jks")
  @ValueSource(strings = { "GET", "POST" })
  void connectWithSslBundleAndOptionsMismatch(String httpMethod) throws Exception {
    NettyWebServerFactory webServerFactory = createWebServerFactory();
    webServerFactory.setSsl(ssl("TLS_AES_128_GCM_SHA256"));
    WebServer webServer = webServerFactory.createWebServer();
    try {
      webServer.start();
      int port = webServer.getPort();
      URI uri = new URI("https://localhost:%s".formatted(port));
      ClientHttpConnector secureConnector = this.builder.build(
              HttpClientSettings.ofSslBundle(sslBundle(SslOptions.of(Set.of("TLS_AES_256_GCM_SHA384"), null))));
      ClientRequest secureRequest = createRequest(httpMethod, uri);
      assertThatExceptionOfType(WebClientRequestException.class)
              .isThrownBy(() -> getResponse(secureConnector, secureRequest))
              .withCauseInstanceOf(SSLHandshakeException.class);
    }
    finally {
      shutdownGracefully(webServer);
    }
  }

  @ParameterizedTest
  @ValueSource(strings = { "GET", "POST", "PUT", "PATCH", "DELETE" })
  void redirectDefault(String httpMethod) throws Exception {
    testRedirect(null, HttpMethod.valueOf(httpMethod), this::getExpectedRedirect);
  }

  @ParameterizedTest
  @ValueSource(strings = { "GET", "POST", "PUT", "PATCH", "DELETE" })
  void redirectFollow(String httpMethod) throws Exception {
    HttpClientSettings settings = HttpClientSettings.defaults().withRedirects(HttpRedirects.FOLLOW);
    testRedirect(settings, HttpMethod.valueOf(httpMethod), this::getExpectedRedirect);
  }

  @ParameterizedTest
  @ValueSource(strings = { "GET", "POST", "PUT", "PATCH", "DELETE" })
  void redirectDontFollow(String httpMethod) throws Exception {
    HttpClientSettings settings = HttpClientSettings.defaults().withRedirects(HttpRedirects.DONT_FOLLOW);
    testRedirect(settings, HttpMethod.valueOf(httpMethod), ALWAYS_FOUND);
  }

  protected final void testRedirect(@Nullable HttpClientSettings settings, HttpMethod httpMethod,
          Function<HttpMethod, HttpStatus> expectedStatusForMethod) throws URISyntaxException {
    HttpStatus expectedStatus = expectedStatusForMethod.apply(httpMethod);
    NettyWebServerFactory webServerFactory = createWebServerFactory();
    WebServer webServer = webServerFactory.createWebServer();
    try {
      webServer.start();
      int port = webServer.getPort();
      URI uri = new URI("http://localhost:%s".formatted(port) + "/redirect");
      ClientHttpConnector connector = this.builder.build(settings);
      ClientRequest request = createRequest(httpMethod, uri);
      ClientResponse response = getResponse(connector, request);
      assertThat(response.statusCode()).isEqualTo(expectedStatus);
      if (expectedStatus == HttpStatus.OK) {
        assertThat(response.bodyToMono(String.class).block()).contains("request to /redirected");
      }
    }
    finally {
      shutdownGracefully(webServer);
    }
  }

  @Test
  void filteredInetAddress() throws Exception {
    WebServer webServer = createWebServerFactory().createWebServer();
    try {
      webServer.start();
      URI uri = new URI("http://localhost:%s/redirect".formatted(webServer.getPort()));
      HttpClientSettings settings = HttpClientSettings.defaults().withInetAddressFilter(InetAddressFilter.externalAddresses());
      ClientHttpConnector connector = this.builder.build(settings);
      ClientRequest request = createRequest("GET", uri);
      assertThatException().isThrownBy(() -> getResponse(connector, request))
              .matches(ex -> ex instanceof FilteredHostException || ex.getCause() instanceof FilteredHostException);
    }
    finally {
      webServer.stop();
    }
  }

  private ClientRequest createRequest(String httpMethod, URI uri) {
    return createRequest(HttpMethod.valueOf(httpMethod), uri);
  }

  private ClientRequest createRequest(HttpMethod httpMethod, URI uri) {
    return ClientRequest.create(httpMethod, uri).build();
  }

  private ClientResponse getResponse(ClientHttpConnector connector, ClientRequest request) {
    ClientResponse response = ExchangeFunctions.create(connector).exchange(request).block();
    assertThat(response).isNotNull();
    return response;
  }

  private Ssl ssl(String... ciphers) {
    Ssl ssl = new Ssl();
    ssl.clientAuth = (Ssl.ClientAuth.WANT);
    ssl.keyPassword = ("password");
    ssl.keyStore = ("classpath:test.jks");
    ssl.trustStore = ("classpath:test.jks");
    if (ciphers.length > 0) {
      ssl.ciphers = (ciphers);
    }
    return ssl;
  }

  protected final SslBundle sslBundle() {
    return sslBundle(SslOptions.NONE);
  }

  protected final SslBundle sslBundle(SslOptions sslOptions) {
    JksSslStoreDetails storeDetails = JksSslStoreDetails.forLocation("classpath:test.jks");
    JksSslStoreBundle stores = new JksSslStoreBundle(storeDetails, storeDetails);
    return SslBundle.of(stores, SslBundleKey.of("password"), sslOptions);
  }

  protected HttpStatus getExpectedRedirect(HttpMethod httpMethod) {
    return HttpStatus.OK;
  }

  @Override
  protected ChannelHandler createHttpTrafficHandler() {
    return new RedirectHandler();
  }

  protected abstract long connectTimeout(T connector);

  protected abstract long readTimeout(T connector);

}
