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

package infra.web.util;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Collections;
import java.util.Map;

import infra.http.AbstractHttpRequest;
import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.HttpRequest;
import infra.http.server.MockServerHttpRequest;
import infra.web.mock.MockRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ForwardedHeaderUtilsTests {

  @Test
  void fromHttpRequest() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/path");
    request.setQueryString("a=1");

    MockServerHttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());
    assertThat(result.getScheme()).isEqualTo("http");
    assertThat(result.getHost()).isEqualTo("localhost");
    assertThat(result.getPort()).isEqualTo(-1);
    assertThat(result.getPath()).isEqualTo("/path");
    assertThat(result.getQuery()).isEqualTo("a=1");
  }

  @ParameterizedTest
  @ValueSource(strings = { "https", "wss" })
  void fromHttpRequestResetsPort443(String protocol) {
    MockRequest request = new MockRequest();
    request.addHeader("X-Forwarded-Proto", protocol);
    request.addHeader("X-Forwarded-Host", "84.198.58.199");
    request.addHeader("X-Forwarded-Port", 443);
    request.setScheme("http");
    request.setServerName("example.com");
    request.setServerPort(80);
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo(protocol);
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPort()).isEqualTo(-1);
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
  }

  @ParameterizedTest
  @ValueSource(strings = { "http", "ws" })
  void fromHttpRequestResetsPort80(String protocol) {
    MockRequest request = new MockRequest();
    request.addHeader("X-Forwarded-Proto", protocol);
    request.addHeader("X-Forwarded-Host", "84.198.58.199");
    request.addHeader("X-Forwarded-Port", 80);
    request.setScheme("http");
    request.setServerName("example.com");
    request.setServerPort(80);
    request.setRequestURI("/path");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo(protocol);
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPort()).isEqualTo(-1);
    assertThat(result.getPath()).isEqualTo("/path");
  }

  @Test
  void fromHttpRequestWithForwardedIPv4Host() {
    MockRequest request = new MockRequest();
    request.setScheme("https");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("Forwarded", "host=192.168.0.1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("https://192.168.0.1/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithForwardedIPv6() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("Forwarded", "host=[1abc:2abc:3abc::5ABC:6abc]");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("http://[1abc:2abc:3abc::5ABC:6abc]/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithForwardedIPv6Host() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Host", "[1abc:2abc:3abc::5ABC:6abc]");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("http://[1abc:2abc:3abc::5ABC:6abc]/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithForwardedIPv6HostAndPort() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Host", "[1abc:2abc:3abc::5ABC:6abc]:8080");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("http://[1abc:2abc:3abc::5ABC:6abc]:8080/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithForwardedInvalidIPv6Address() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Host", "2a02:918:175:ab60:45ee:c12c:dac1:808b");

    HttpRequest httpRequest = new MockServerHttpRequest(request);

    assertThatThrownBy(() -> adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders()))
            .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void fromHttpRequestWithForwardedHost() {
    MockRequest request = new MockRequest();
    request.setScheme("https");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Host", "anotherHost");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("https://anotherHost/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithForwardedHostIncludingPort() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Host", "webtest.foo.bar.com:443");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getHost()).isEqualTo("webtest.foo.bar.com");
    assertThat(result.getPort()).isEqualTo(443);
  }

  @Test
  void fromHttpRequestWithForwardedHostMultiValuedHeader() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(-1);
    request.addHeader("X-Forwarded-Host", "a.example.org, b.example.org, c.example.org");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getHost()).isEqualTo("a.example.org");
    assertThat(result.getPort()).isEqualTo(-1);
  }

  @Test
  void fromHttpRequestWithForwardedHostAndPort() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(8080);
    request.addHeader("X-Forwarded-Host", "foobarhost");
    request.addHeader("X-Forwarded-Port", "9090");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getHost()).isEqualTo("foobarhost");
    assertThat(result.getPort()).isEqualTo(9090);
  }

  @Test
  void fromHttpRequestWithForwardedHostWithDefaultPort() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(10080);
    request.addHeader("X-Forwarded-Host", "example.org");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getHost()).isEqualTo("example.org");
    assertThat(result.getPort()).isEqualTo(-1);
  }

  @Test
  void fromHttpRequestWithForwardedProtoWithDefaultPort() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("example.org");
    request.setServerPort(10080);
    request.addHeader("X-Forwarded-Proto", "https");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("example.org");
    assertThat(result.getPort()).isEqualTo(-1);
  }

  @Test
  void fromHttpRequestWithForwardedSsl() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("example.org");
    request.setServerPort(10080);
    request.addHeader("X-Forwarded-Ssl", "on");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("example.org");
    assertThat(result.getPort()).isEqualTo(-1);
  }

  @Test
  void fromHttpRequestWithForwardedHostWithForwardedScheme() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(10080);
    request.addHeader("X-Forwarded-Host", "example.org");
    request.addHeader("X-Forwarded-Proto", "https");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getHost()).isEqualTo("example.org");
    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getPort()).isEqualTo(-1);
  }

  @Test
  void fromHttpRequestWithForwardedProtoAndDefaultPort() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(80);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Proto", "https");
    request.addHeader("X-Forwarded-Host", "84.198.58.199");
    request.addHeader("X-Forwarded-Port", "443");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("https://84.198.58.199/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithForwardedPortMultiValueHeader() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(9090);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Host", "a.example.org");
    request.addHeader("X-Forwarded-Port", "80,52022");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("http://a.example.org/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithForwardedProtoMultiValueHeader() {
    MockRequest request = new MockRequest();
    request.setScheme("http");
    request.setServerName("localhost");
    request.setServerPort(8080);
    request.setRequestURI("/mvc-showcase");
    request.addHeader("X-Forwarded-Host", "a.example.org");
    request.addHeader("X-Forwarded-Port", "443");
    request.addHeader("X-Forwarded-Proto", "https,https");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromXForwardedHeaders(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.toString()).isEqualTo("https://a.example.org/mvc-showcase");
  }

  @Test
  void fromHttpRequestWithEmptyScheme() {
    HttpRequest request = new AbstractHttpRequest() {
      @Override
      public HttpMethod getMethod() {
        return HttpMethod.GET;
      }

      @Override
      public URI getURI() {
        return UriComponentsBuilder.forURIString("/").build().toURI();
      }

      @Override
      public Map<String, Object> getAttributes() {
        return Collections.emptyMap();
      }

      @Override
      public HttpHeaders getHeaders() {
        return HttpHeaders.forWritable();
      }
    };
    UriComponents result = adaptFromXForwardedHeaders(request.getURI(), request.getHeaders());

    assertThat(result.toString()).isEqualTo("/");
  }

  @Test
  void fromHttpRequestForwardedHeader() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "proto=https; host=84.198.58.199");
    request.setScheme("http");
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestForwardedHeaderQuoted() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "proto=\"https\"; host=\"84.198.58.199\"");
    request.setScheme("http");
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestMultipleForwardedHeader() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "host=84.198.58.199;proto=https");
    request.addHeader("Forwarded", "proto=ftp; host=1.2.3.4");
    request.setScheme("http");
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestMultipleForwardedHeaderComma() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "host=84.198.58.199 ;proto=https, proto=ftp; host=1.2.3.4");
    request.setScheme("http");
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestForwardedHeaderWithHostPortAndWithoutServerPort() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "proto=https; host=84.198.58.199:9090");
    request.setScheme("http");
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
    assertThat(result.getPort()).isEqualTo(9090);
    assertThat(result.toUriString()).isEqualTo("https://84.198.58.199:9090/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestForwardedHeaderWithHostPortAndServerPort() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "proto=https; host=84.198.58.199:9090");
    request.setScheme("http");
    request.setServerPort(8080);
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
    assertThat(result.getPort()).isEqualTo(9090);
    assertThat(result.toUriString()).isEqualTo("https://84.198.58.199:9090/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestForwardedHeaderWithoutHostPortAndWithServerPort() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "proto=https; host=84.198.58.199");
    request.setScheme("http");
    request.setServerPort(8080);
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("84.198.58.199");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
    assertThat(result.getPort()).isEqualTo(-1);
    assertThat(result.toUriString()).isEqualTo("https://84.198.58.199/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestForwardedHeaderWithProtoAndServerPort() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "proto=https");
    request.setScheme("http");
    request.setServerPort(8080);
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    UriComponents result = adaptFromForwardedHeader(httpRequest.getURI(), httpRequest.getHeaders());

    assertThat(result.getScheme()).isEqualTo("https");
    assertThat(result.getHost()).isEqualTo("example.com");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
    assertThat(result.getPort()).isEqualTo(-1);
    assertThat(result.toUriString()).isEqualTo("https://example.com/rest/mobile/users/1");
  }

  @Test
  void fromHttpRequestForwardedHeaderComma() {
    MockRequest request = new MockRequest();
    request.addHeader("Forwarded", "for=192.0.2.0,for=192.0.2.1;proto=https;host=192.0.2.3:9090");
    request.setScheme("http");
    request.setServerPort(8080);
    request.setServerName("example.com");
    request.setRequestURI("/rest/mobile/users/1");

    HttpRequest httpRequest = new MockServerHttpRequest(request);
    ForwardedHeaderUtils.ForwardedInfo info =
            ForwardedHeaderUtils.parseStandardHeader(httpRequest.getURI(), httpRequest.getHeaders(), null, null);

    assertThat(info.forAddress()).isNotNull();
    assertThat(info.forAddress().getHostString()).isEqualTo("192.0.2.0");

    UriComponents result = info.uriComponentsBuilder().build();
    assertThat(result.getScheme()).isEqualTo("http");
    assertThat(result.getHost()).isEqualTo("example.com");
    assertThat(result.getPath()).isEqualTo("/rest/mobile/users/1");
    assertThat(result.getPort()).isEqualTo(8080);
  }

  @Test
  void parseXForwardedHeadersUppercaseSchemeUsesHttpsDefaultPort() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-For", "203.0.113.195");

    InetSocketAddress address = ForwardedHeaderUtils.parseXForwardedHeaders(
            URI.create("HTTPS://example.com"), headers, null, null).forAddress();

    assertThat(address.getPort()).isEqualTo(443);
  }

  @Test
  void fromHttpRequestXForwardedHeaderForIpv6Formatting() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-For", "fd00:fefe:1::4, 192.168.0.1");

    InetSocketAddress address = ForwardedHeaderUtils.parseXForwardedHeaders(
            URI.create("https://example.com"), headers, null, null).forAddress();

    assertThat(address.getHostName()).isEqualTo("[fd00:fefe:1::4]");
  }

  @Test
  void parseForwardedByHeader() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "by=[fd00:fefe:1::4], 192.168.0.1");

    InetSocketAddress address = ForwardedHeaderUtils.parseStandardHeader(
            URI.create("https://example.com"), headers, null, null).byAddress();

    assertThat(address.getHostName()).isEqualTo("[fd00:fefe:1::4]");
  }

  private static UriComponents adaptFromForwardedHeader(URI uri, HttpHeaders headers) {
    return ForwardedHeaderUtils.parseStandardHeader(uri, headers, null, null)
            .uriComponentsBuilder().build();
  }

  private static UriComponents adaptFromXForwardedHeaders(URI uri, HttpHeaders headers) {
    return ForwardedHeaderUtils.parseXForwardedHeaders(uri, headers, null, null)
            .uriComponentsBuilder().build();
  }

}