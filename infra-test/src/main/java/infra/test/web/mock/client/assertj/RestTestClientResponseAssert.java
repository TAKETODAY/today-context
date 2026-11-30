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

package infra.test.web.mock.client.assertj;

import org.assertj.core.api.AbstractByteArrayAssert;
import org.assertj.core.api.AbstractIntegerAssert;
import org.assertj.core.api.AbstractObjectAssert;
import org.assertj.core.api.AbstractStringAssert;
import org.assertj.core.api.Assertions;
import org.assertj.core.api.ByteArrayAssert;

import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;

import infra.http.HttpHeaders;
import infra.http.HttpStatus;
import infra.http.HttpStatusCode;
import infra.http.MediaType;
import infra.http.ResponseCookie;
import infra.test.http.HttpHeadersAssert;
import infra.test.http.MediaTypeAssert;
import infra.test.json.AbstractJsonContentAssert;
import infra.test.json.JsonContent;
import infra.test.json.JsonContentAssert;
import infra.test.web.mock.assertj.CookieMapAssert;
import infra.test.web.mock.client.ExchangeResult;
import infra.util.MultiValueMap;
import infra.util.function.SingletonSupplier;
import infra.web.mock.api.Cookie;

/**
 * AssertJ {@linkplain org.assertj.core.api.Assert assertions} for the result from a
 * {@link infra.test.web.mock.client.RestTestClient} exchange.
 *
 * @author Rossen Stoyanchev
 * @since 1.0
 */
@SuppressWarnings({ "UnusedReturnValue", "unused" })
public class RestTestClientResponseAssert
        extends AbstractObjectAssert<RestTestClientResponseAssert, RestTestClientResponse> {

  private final Supplier<MediaTypeAssert> contentTypeAssertSupplier;

  private final Supplier<HttpHeadersAssert> headersAssertSupplier;

  private final Supplier<AbstractIntegerAssert<?>> statusAssert;

  RestTestClientResponseAssert(RestTestClientResponse actual) {
    super(actual, RestTestClientResponseAssert.class);

    this.contentTypeAssertSupplier = SingletonSupplier.of(() ->
            new MediaTypeAssert(getExchangeResult().getResponseHeaders().getContentType()));

    this.headersAssertSupplier = SingletonSupplier.of(() ->
            new HttpHeadersAssert(getExchangeResult().getResponseHeaders()));

    this.statusAssert = SingletonSupplier.of(() ->
            Assertions.assertThat(getExchangeResult().getStatus().value()).as("HTTP status code"));
  }

  /**
   * Verify that the HTTP status is equal to the specified status code.
   *
   * @param status the expected HTTP status code
   */
  public RestTestClientResponseAssert hasStatus(int status) {
    status().isEqualTo(status);
    return this.myself;
  }

  /**
   * Verify that the HTTP status is equal to the specified
   * {@linkplain HttpStatus status}.
   *
   * @param status the expected HTTP status code
   */
  public RestTestClientResponseAssert hasStatus(HttpStatus status) {
    return hasStatus(status.value());
  }

  /**
   * Verify that the HTTP status is equal to {@link HttpStatus#OK}.
   *
   * @see #hasStatus(HttpStatus)
   */
  public RestTestClientResponseAssert hasStatusOk() {
    return hasStatus(HttpStatus.OK);
  }

  /**
   * Verify that the HTTP status code is in the 1xx range.
   *
   * @see <a href="https://datatracker.ietf.org/doc/html/rfc2616#section-10.1">RFC 2616</a>
   */
  public RestTestClientResponseAssert hasStatus1xxInformational() {
    return hasStatusSeries(HttpStatus.Series.INFORMATIONAL);
  }

  /**
   * Verify that the HTTP status code is in the 2xx range.
   *
   * @see <a href="https://datatracker.ietf.org/doc/html/rfc2616#section-10.2">RFC 2616</a>
   */
  public RestTestClientResponseAssert hasStatus2xxSuccessful() {
    return hasStatusSeries(HttpStatus.Series.SUCCESSFUL);
  }

  /**
   * Verify that the HTTP status code is in the 3xx range.
   *
   * @see <a href="https://datatracker.ietf.org/doc/html/rfc2616#section-10.3">RFC 2616</a>
   */
  public RestTestClientResponseAssert hasStatus3xxRedirection() {
    return hasStatusSeries(HttpStatus.Series.REDIRECTION);
  }

  /**
   * Verify that the HTTP status code is in the 4xx range.
   *
   * @see <a href="https://datatracker.ietf.org/doc/html/rfc2616#section-10.4">RFC 2616</a>
   */
  public RestTestClientResponseAssert hasStatus4xxClientError() {
    return hasStatusSeries(HttpStatus.Series.CLIENT_ERROR);
  }

  /**
   * Verify that the HTTP status code is in the 5xx range.
   *
   * @see <a href="https://datatracker.ietf.org/doc/html/rfc2616#section-10.5">RFC 2616</a>
   */
  public RestTestClientResponseAssert hasStatus5xxServerError() {
    return hasStatusSeries(HttpStatus.Series.SERVER_ERROR);
  }

  private RestTestClientResponseAssert hasStatusSeries(HttpStatus.Series series) {
    HttpStatusCode status = getExchangeResult().getStatus();
    Assertions.assertThat(HttpStatus.Series.resolve(status.value())).as("HTTP status series").isEqualTo(series);
    return this.myself;
  }

  private AbstractIntegerAssert<?> status() {
    return this.statusAssert.get();
  }

  /**
   * Return a new {@linkplain HttpHeadersAssert assertion} object that uses
   * {@link HttpHeaders} as the object to test. The returned assertion object
   * provides all the regular {@linkplain org.assertj.core.api.AbstractMapAssert
   * map assertions}, with headers mapped by header name.
   * Examples: <pre><code class="java">
   * // Check for the presence of the Accept header:
   * assertThat(response).headers().containsHeader(HttpHeaders.ACCEPT);
   *
   * // Check for the absence of the Content-Length header:
   * assertThat(response).headers().doesNotContainsHeader(HttpHeaders.CONTENT_LENGTH);
   * </code></pre>
   */
  public HttpHeadersAssert headers() {
    return this.headersAssertSupplier.get();
  }

  /**
   * Verify that the response contains a header with the given {@code name}.
   *
   * @param name the name of an expected HTTP header
   */
  public RestTestClientResponseAssert containsHeader(String name) {
    headers().containsHeader(name);
    return this.myself;
  }

  /**
   * Verify that the response does not contain a header with the given {@code name}.
   *
   * @param name the name of an HTTP header that should not be present
   */
  public RestTestClientResponseAssert doesNotContainHeader(String name) {
    headers().doesNotContainHeader(name);
    return this.myself;
  }

  /**
   * Verify that the response contains a header with the given {@code name}
   * and primary {@code value}.
   *
   * @param name the name of an expected HTTP header
   * @param value the expected value of the header
   */
  public RestTestClientResponseAssert hasHeader(String name, String value) {
    headers().hasValue(name, value);
    return this.myself;
  }

  /**
   * Return a new {@linkplain MediaTypeAssert assertion} object that uses the
   * response's {@linkplain MediaType content type} as the object to test.
   */
  public MediaTypeAssert contentType() {
    return this.contentTypeAssertSupplier.get();
  }

  /**
   * Verify that the response's {@code Content-Type} is equal to the given value.
   *
   * @param contentType the expected content type
   */
  public RestTestClientResponseAssert hasContentType(MediaType contentType) {
    contentType().isEqualTo(contentType);
    return this.myself;
  }

  /**
   * Verify that the response's {@code Content-Type} is equal to the given
   * string representation.
   *
   * @param contentType the expected content type
   */
  public RestTestClientResponseAssert hasContentType(String contentType) {
    contentType().isEqualTo(contentType);
    return this.myself;
  }

  /**
   * Verify that the response's {@code Content-Type} is
   * {@linkplain MediaType#isCompatibleWith(MediaType) compatible} with the
   * given value.
   *
   * @param contentType the expected compatible content type
   */
  public RestTestClientResponseAssert hasContentTypeCompatibleWith(MediaType contentType) {
    contentType().isCompatibleWith(contentType);
    return this.myself;
  }

  /**
   * Verify that the response's {@code Content-Type} is
   * {@linkplain MediaType#isCompatibleWith(MediaType) compatible} with the
   * given string representation.
   *
   * @param contentType the expected compatible content type
   */
  public RestTestClientResponseAssert hasContentTypeCompatibleWith(String contentType) {
    contentType().isCompatibleWith(contentType);
    return this.myself;
  }

  /**
   * Return a new {@linkplain CookieMapAssert assertion} object that uses the
   * response's {@linkplain Cookie cookies} as the object to test.
   */
  public CookieMapAssert cookies() {
    return new CookieMapAssert(getCookies());
  }

  private Cookie[] getCookies() {
    List<Cookie> cookies = new ArrayList<>();
    MultiValueMap<String, ResponseCookie> responseCookies = getExchangeResult().getResponseCookies();
    for (String name : responseCookies.keySet()) {
      for (ResponseCookie responseCookie : responseCookies.get(name)) {
        Cookie cookie = new Cookie(name, responseCookie.getValue());
        if (!responseCookie.getMaxAge().isNegative()) {
          cookie.setMaxAge((int) responseCookie.getMaxAge().getSeconds());
        }
        if (responseCookie.getDomain() != null) {
          cookie.setDomain(responseCookie.getDomain());
        }
        if (responseCookie.getPath() != null) {
          cookie.setPath(responseCookie.getPath());
        }
        if (responseCookie.getSameSite() != null) {
          cookie.setAttribute("SameSite", responseCookie.getSameSite());
        }
        cookie.setSecure(responseCookie.isSecure());
        cookie.setHttpOnly(responseCookie.isHttpOnly());
        if (responseCookie.isPartitioned()) {
          cookie.setAttribute("Partitioned", "");
        }
        cookies.add(cookie);
      }
    }
    return cookies.toArray(new Cookie[0]);
  }

  /**
   * Return a new {@linkplain AbstractByteArrayAssert assertion} object that
   * uses the response body as the object to test.
   *
   * @see #bodyText()
   * @see #bodyJson()
   */
  public AbstractByteArrayAssert<?> body() {
    return new ByteArrayAssert(getExchangeResult().getResponseBodyContent());
  }

  /**
   * Return a new {@linkplain AbstractStringAssert assertion} object that uses
   * the response body converted to text as the object to test.
   * <p>Examples: <pre><code class="java">
   * // Check that the response body is equal to "Hello World":
   * assertThat(response).bodyText().isEqualTo("Hello World");
   * </code></pre>
   */
  public AbstractStringAssert<?> bodyText() {
    return Assertions.assertThat(readBody());
  }

  /**
   * Verify that the response body is equal to the given value.
   */
  public RestTestClientResponseAssert hasBodyTextEqualTo(String bodyText) {
    bodyText().isEqualTo(bodyText);
    return this.myself;
  }

  /**
   * Return a new {@linkplain AbstractJsonContentAssert assertion} object that
   * uses the response body converted to text as the object to test. Compared
   * to {@link #bodyText()}, the assertion object provides dedicated JSON
   * support.
   * <p>Examples: <pre><code class="java">
   * // Check that the response body is strictly equal to the content of
   * // "/com/acme/sample/person-created.json":
   * assertThat(response).bodyJson()
   *         .isStrictlyEqualToJson("/com/acme/sample/person-created.json");
   *
   * // Check that the response is strictly equal to the content of the
   * // specified file located in the same package as the PersonController:
   * assertThat(response).bodyJson().withResourceLoadClass(PersonController.class)
   *         .isStrictlyEqualToJson("person-created.json");
   * </code></pre>
   * The returned assert object also supports JSON path expressions.
   * <p>Examples: <pre><code class="java">
   * // Check that the JSON document does not have an "error" element
   * assertThat(response).bodyJson().doesNotHavePath("$.error");
   *
   * // Check that the JSON document as a top level "message" element
   * assertThat(response).bodyJson()
   *         .extractingPath("$.message").asString().isEqualTo("hello");
   * </code></pre>
   */
  public AbstractJsonContentAssert<?> bodyJson() {
    return new JsonContentAssert(new JsonContent(readBody(), getExchangeResult().getJsonConverterDelegate()));
  }

  private String readBody() {
    return new String(getExchangeResult().getResponseBodyContent(), getCharset());
  }

  private Charset getCharset() {
    ExchangeResult result = getExchangeResult();
    MediaType contentType = result.getResponseHeaders().getContentType();
    Charset charset = (contentType != null ? contentType.getCharset() : null);
    return (charset != null ? charset : StandardCharsets.UTF_8);
  }

  private ExchangeResult getExchangeResult() {
    return this.actual.getExchangeResult();
  }

}
