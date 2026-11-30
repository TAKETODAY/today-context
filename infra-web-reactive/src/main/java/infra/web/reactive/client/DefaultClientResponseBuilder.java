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

package infra.web.reactive.client;

import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;

import infra.core.AttributeAccessor;
import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.HttpRequest;
import infra.http.HttpStatus;
import infra.http.HttpStatusCode;
import infra.http.ResponseCookie;
import infra.http.reactive.client.ClientHttpResponse;
import infra.lang.Constant;
import infra.util.Assert;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import reactor.core.publisher.Flux;

/**
 * Default implementation of {@link ClientResponse.Builder}.
 *
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
final class DefaultClientResponseBuilder implements ClientResponse.Builder {

  private static final HttpRequest EMPTY_REQUEST = new HttpRequest() {

    private final URI empty = URI.create("");

    @Override
    public HttpMethod getMethod() {
      return HttpMethod.GET;
    }

    @Override
    public URI getURI() {
      return this.empty;
    }

    @Override
    public Map<String, @Nullable Object> getAttributes() {
      return Map.of();
    }

    @Override
    public void copyAttributeFrom(AttributeAccessor source) {
    }

    @Override
    public void clearAttributes() {
    }

    @Override
    public boolean hasAttributes() {
      return false;
    }

    @Override
    public boolean hasAttribute(String name) {
      return false;
    }

    @Override
    public String[] getAttributeNames() {
      return Constant.EMPTY_STRING_ARRAY;
    }

    @Override
    public void setAttribute(String name, @Nullable Object value) {
    }

    @Override
    public void setAttributes(@Nullable Map<String, Object> attributes) {
    }

    @Nullable
    @Override
    public Object getAttribute(String name) {
      return null;
    }

    @Nullable
    @Override
    public Object removeAttribute(String name) {
      return null;
    }

    @Override
    public HttpHeaders getHeaders() {
      return HttpHeaders.empty();
    }
  };

  private final ExchangeStrategies strategies;

  private HttpStatusCode statusCode = HttpStatus.OK;

  @Nullable
  private HttpHeaders headers;

  @Nullable
  private MultiValueMap<String, ResponseCookie> cookies;

  private Flux<DataBuffer> body = Flux.empty();

  @Nullable
  private ClientResponse originalResponse;

  private HttpRequest request;

  DefaultClientResponseBuilder(ExchangeStrategies strategies) {
    Assert.notNull(strategies, "ExchangeStrategies is required");
    this.strategies = strategies;
    this.headers = HttpHeaders.forWritable();
    this.cookies = new LinkedMultiValueMap<>();
    this.request = EMPTY_REQUEST;
  }

  DefaultClientResponseBuilder(ClientResponse other, boolean mutate) {
    Assert.notNull(other, "ClientResponse is required");
    this.strategies = other.strategies();
    this.statusCode = other.statusCode();
    if (mutate) {
      this.body = other.bodyToFlux(DataBuffer.class);
    }
    else {
      this.headers = HttpHeaders.forWritable();
      this.headers.addAll(other.headers().asHttpHeaders());
    }
    this.originalResponse = other;
    this.request = (other instanceof DefaultClientResponse defaultClientResponse ?
            defaultClientResponse.request() : EMPTY_REQUEST);
  }

  @Override
  public DefaultClientResponseBuilder statusCode(HttpStatusCode statusCode) {
    Assert.notNull(statusCode, "StatusCode is required");
    this.statusCode = statusCode;
    return this;
  }

  @Override
  public DefaultClientResponseBuilder rawStatusCode(int statusCode) {
    return statusCode(HttpStatusCode.valueOf(statusCode));
  }

  @Override
  public ClientResponse.Builder header(String headerName, String @Nullable ... headerValues) {
    getHeaders().setOrRemove(headerName, headerValues);
    return this;
  }

  @Override
  public ClientResponse.Builder headers(Consumer<HttpHeaders> headersConsumer) {
    headersConsumer.accept(getHeaders());
    return this;
  }

  @SuppressWarnings("NullAway")
  private HttpHeaders getHeaders() {
    if (this.headers == null) {
      this.headers = HttpHeaders.copyOf(this.originalResponse.headers().asHttpHeaders());
    }
    return this.headers;
  }

  @Override
  public DefaultClientResponseBuilder cookie(String name, String... values) {
    for (String value : values) {
      getCookies().add(name, ResponseCookie.builder(name, value).build());
    }
    return this;
  }

  @Override
  public ClientResponse.Builder cookies(Consumer<MultiValueMap<String, ResponseCookie>> cookiesConsumer) {
    cookiesConsumer.accept(getCookies());
    return this;
  }

  @SuppressWarnings("NullAway")
  private MultiValueMap<String, ResponseCookie> getCookies() {
    if (this.cookies == null) {
      this.cookies = new LinkedMultiValueMap<>(this.originalResponse.cookies()).deepCopy();
    }
    return this.cookies;
  }

  @Override
  public ClientResponse.Builder body(Function<Flux<DataBuffer>, Flux<DataBuffer>> transformer) {
    this.body = transformer.apply(this.body);
    return this;
  }

  @Override
  public ClientResponse.Builder body(Flux<DataBuffer> body) {
    Assert.notNull(body, "Body is required");
    releaseBody();
    this.body = body;
    return this;
  }

  @Override
  public ClientResponse.Builder body(String body) {
    Assert.notNull(body, "Body is required");
    releaseBody();
    this.body = Flux.just(body).
            map(s -> {
              byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
              return DefaultDataBufferFactory.sharedInstance.wrap(bytes);
            });
    return this;
  }

  private void releaseBody() {
    this.body.subscribe(DataBuffer.RELEASE_CONSUMER);
  }

  @Override
  public ClientResponse.Builder request(HttpRequest request) {
    Assert.notNull(request, "Request is required");
    this.request = request;
    return this;
  }

  @Override
  public ClientResponse build() {

    ClientHttpResponse httpResponse = new BuiltClientHttpResponse(
            this.statusCode, this.headers, this.cookies, this.body, this.originalResponse);

    return new DefaultClientResponse(httpResponse, this.strategies,
            this.originalResponse != null ? this.originalResponse.logPrefix() : "",
            this.request.getMethod() + " " + this.request.getURI(),
            () -> this.request);
  }

  private record BuiltClientHttpResponse(
          HttpStatusCode statusCode, @Nullable HttpHeaders headers,
          @Nullable MultiValueMap<String, ResponseCookie> cookies,
          Flux<DataBuffer> body, @Nullable ClientResponse originalResponse) implements ClientHttpResponse {

    private BuiltClientHttpResponse(HttpStatusCode statusCode, @Nullable HttpHeaders headers,
            @Nullable MultiValueMap<String, ResponseCookie> cookies, Flux<DataBuffer> body,
            @Nullable ClientResponse originalResponse) {

      Assert.isTrue(headers != null || originalResponse != null,
              "Expected either headers or an original response with headers.");

      Assert.isTrue(cookies != null || originalResponse != null,
              "Expected either cookies or an original response with cookies.");

      this.statusCode = statusCode;
      this.headers = (headers != null ? headers.asReadOnly() : null);
      this.cookies = (cookies != null ? cookies.asReadOnly() : null);
      this.body = body;
      this.originalResponse = originalResponse;
    }

    @Override
    public HttpStatusCode getStatusCode() {
      return statusCode;
    }

    @Override
    public int getRawStatusCode() {
      return statusCode.value();
    }

    @Override
    @SuppressWarnings("NullAway")
    public HttpHeaders getHeaders() {
      return (this.headers != null ? this.headers : this.originalResponse.headers().asHttpHeaders());
    }

    @Override
    @SuppressWarnings("NullAway")
    public MultiValueMap<String, ResponseCookie> getCookies() {
      return (this.cookies != null ? this.cookies : this.originalResponse.cookies());
    }

    @Override
    public Flux<DataBuffer> getBody() {
      return this.body;
    }
  }

}
