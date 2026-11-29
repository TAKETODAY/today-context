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

package infra.web.reactive.server;

import org.junit.jupiter.api.Test;

import java.net.InetSocketAddress;
import java.net.URI;

import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.reactive.server.ServerHttpRequest;
import infra.web.testfixture.http.server.reactive.MockServerHttpRequest;
import infra.web.util.ForwardedHeaderUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ForwardedHeaderTransformerTests {

  private static final String BASE_URL = "https://example.com/path";

  @Test
  void removeOnly() {
    ForwardedHeaderTransformer requestMutator = new ForwardedHeaderTransformer(true);
    requestMutator.setRemoveOnly(true);

    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "for=192.0.2.60;proto=http;by=203.0.113.43");
    headers.add("X-Forwarded-Host", "example.com");
    headers.add("X-Forwarded-Port", "8080");
    headers.add("X-Forwarded-Proto", "http");
    headers.add("X-Forwarded-Prefix", "prefix");
    headers.add("X-Forwarded-Ssl", "on");
    headers.add("X-Forwarded-For", "203.0.113.195");
    ServerHttpRequest request = requestMutator.apply(getRequest(headers));

    assertThat(requestMutator.isRemoveOnly()).isTrue();
    assertThat(request.getURI()).isEqualTo(URI.create(BASE_URL));
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void returnsOriginalRequestIfNoForwardingHeadersArePresent() {
    var transformer = new ForwardedHeaderTransformer(true);
    MockServerHttpRequest request = MockServerHttpRequest.get(BASE_URL).header("X-Request-Id", "test").build();

    assertThat(transformer.apply(request)).isSameAs(request);
  }

  @Test
  void appliesForwardedHostWithoutChangingPathWhenPrefixIsAbsent() {
    var transformer = new ForwardedHeaderTransformer(true);
    transformer.setUseForwardedPrefix(true);
    MockServerHttpRequest request = MockServerHttpRequest.get(BASE_URL)
            .header("Forwarded", "host=public.example;proto=https").build();

    ServerHttpRequest transformed = transformer.apply(request);

    assertThat(transformed.getURI()).isEqualTo(URI.create("https://public.example/path"));
    assertThat(transformed.getPath().contextPath().value()).isEmpty();
    assertForwardedHeadersRemoved(transformed);
  }

  @Test
  void xForwardedHeaders() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Host", "84.198.58.199");
    headers.add("X-Forwarded-Port", "443");
    headers.add("X-Forwarded-Proto", "https");
    headers.add("foo", "bar");

    ServerHttpRequest request = new ForwardedHeaderTransformer(false).apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://84.198.58.199/path"));
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void forwardedHeader() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "host=84.198.58.199;proto=https");
    ServerHttpRequest request = new ForwardedHeaderTransformer(true).apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://84.198.58.199/path"));
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void xForwardedPrefix() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Prefix", "/prefix");
    ForwardedHeaderTransformer transformer = new ForwardedHeaderTransformer(false);
    transformer.setUseForwardedPrefix(true);
    ServerHttpRequest request = transformer.apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://example.com/prefix/path"));
    assertThat(request.getPath().value()).isEqualTo("/prefix/path");
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void standardModeIgnoresXForwardedHeaders() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "host=standard.example;proto=http");
    headers.add("X-Forwarded-Host", "other.example");
    headers.add("X-Forwarded-Proto", "https");
    headers.add("X-Forwarded-For", "203.0.113.10");
    headers.add("X-Forwarded-Prefix", "/untrusted");

    ServerHttpRequest request = new ForwardedHeaderTransformer(true).apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("http://standard.example/path"));
    assertThat(request.getRemoteAddress()).isNull();
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void standardModeDoesNotFallBackToXForwardedHeaders() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Host", "other.example");
    headers.add("X-Forwarded-Proto", "http");

    ServerHttpRequest request = new ForwardedHeaderTransformer(true).apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create(BASE_URL));
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void xForwardedModeIgnoresStandardHeader() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "host=standard.example;proto=http;for=203.0.113.10");
    headers.add("X-Forwarded-Host", "other.example");

    ServerHttpRequest request = new ForwardedHeaderTransformer(false).apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://other.example/path"));
    assertThat(request.getRemoteAddress()).isNull();
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void xForwardedPrefixShouldNotLeadToDecodedPath() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Prefix", "/prefix");
    ServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, URI.create("https://example.com/a%20b?q=a%2Bb"))
            .headers(headers)
            .build();

    ForwardedHeaderTransformer transformer = new ForwardedHeaderTransformer(false);
    transformer.setUseForwardedPrefix(true);
    request = transformer.apply(request);

    assertThat(request.getURI()).isEqualTo(URI.create("https://example.com/prefix/a%20b?q=a%2Bb"));
    assertThat(request.getPath().value()).isEqualTo("/prefix/a%20b");
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void xForwardedPrefixTrailingSlash() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Prefix", "/prefix////");
    ForwardedHeaderTransformer transformer = new ForwardedHeaderTransformer(false);
    transformer.setUseForwardedPrefix(true);
    ServerHttpRequest request = transformer.apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://example.com/prefix/path"));
    assertThat(request.getPath().value()).isEqualTo("/prefix/path");
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void shouldNotDoubleEncode() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "host=84.198.58.199;proto=https");

    ServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, URI.create("https://example.com/a%20b?q=a%2Bb"))
            .headers(headers)
            .build();

    request = new ForwardedHeaderTransformer(true).apply(request);

    assertThat(request.getURI()).isEqualTo(URI.create("https://84.198.58.199/a%20b?q=a%2Bb"));
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void shouldHandleUnencodedUri() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "host=84.198.58.199;proto=https");
    ServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, URI.create("https://example.com/a?q=1+1=2"))
            .headers(headers)
            .build();

    request = new ForwardedHeaderTransformer(true).apply(request);

    assertThat(request.getURI()).isEqualTo(URI.create("https://84.198.58.199/a?q=1+1=2"));
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void shouldConcatenatePrefixes() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Prefix", "/first,/second");
    ForwardedHeaderTransformer transformer = new ForwardedHeaderTransformer(false);
    transformer.setUseForwardedPrefix(true);
    ServerHttpRequest request = transformer.apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://example.com/first/second/path"));
    assertThat(request.getPath().value()).isEqualTo("/first/second/path");
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void shouldConcatenatePrefixesWithTrailingSlashes() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Prefix", "/first/,/second//");
    ForwardedHeaderTransformer transformer = new ForwardedHeaderTransformer(false);
    transformer.setUseForwardedPrefix(true);
    ServerHttpRequest request = transformer.apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://example.com/first/second/path"));
    assertThat(request.getPath().value()).isEqualTo("/first/second/path");
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void shouldRemoveSingleTrailingSlash() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("X-Forwarded-Prefix", "/prefix,/");
    ForwardedHeaderTransformer transformer = new ForwardedHeaderTransformer(false);
    transformer.setUseForwardedPrefix(true);
    ServerHttpRequest request = transformer.apply(getRequest(headers));

    assertThat(request.getURI()).isEqualTo(URI.create("https://example.com/prefix/path"));
    assertThat(request.getPath().value()).isEqualTo("/prefix/path");
    assertForwardedHeadersRemoved(request);
  }

  @Test
  void forwardedForNotPresent() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "host=84.198.58.199;proto=https");

    InetSocketAddress remoteAddress = new InetSocketAddress("example.client", 47011);

    ServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, URI.create("https://example.com/a%20b?q=a%2Bb"))
            .remoteAddress(remoteAddress)
            .headers(headers)
            .build();

    request = new ForwardedHeaderTransformer(true).apply(request);
    assertThat(request.getRemoteAddress()).isEqualTo(remoteAddress);
  }

  @Test
  void forwardedFor() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "for=\"203.0.113.195:4711\";host=84.198.58.199;proto=https");

    InetSocketAddress remoteAddress = new InetSocketAddress("example.client", 47011);

    ServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, URI.create("https://example.com/a%20b?q=a%2Bb"))
            .remoteAddress(remoteAddress)
            .headers(headers)
            .build();

    request = new ForwardedHeaderTransformer(true).apply(request);
    assertThat(request.getRemoteAddress()).isNotNull();
    assertThat(request.getRemoteAddress().getHostName()).isEqualTo("203.0.113.195");
    assertThat(request.getRemoteAddress().getPort()).isEqualTo(4711);
  }

  @Test
  void xForwardedFor() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("x-forwarded-for", "203.0.113.195, 70.41.3.18, 150.172.238.178");

    ServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, URI.create("https://example.com/a%20b?q=a%2Bb"))
            .headers(headers)
            .build();

    request = new ForwardedHeaderTransformer(false).apply(request);
    assertThat(request.getRemoteAddress()).isNotNull();
    assertThat(request.getRemoteAddress().getHostName()).isEqualTo("203.0.113.195");
  }

  @Test
  void forwardedBy() {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.add("Forwarded", "by=\"203.0.113.195:4711\";host=84.198.58.199;proto=https");

    InetSocketAddress localAddress = new InetSocketAddress("example.client", 47011);

    ServerHttpRequest request = MockServerHttpRequest
            .method(HttpMethod.GET, URI.create("https://example.com/a%20b?q=a%2Bb"))
            .localAddress(localAddress)
            .headers(headers)
            .build();

    request = new ForwardedHeaderTransformer(true).apply(request);
    assertThat(request.getLocalAddress()).isNotNull();
    assertThat(request.getLocalAddress().getHostName()).isEqualTo("203.0.113.195");
    assertThat(request.getLocalAddress().getPort()).isEqualTo(4711);
  }

  private MockServerHttpRequest getRequest(HttpHeaders headers) {
    return MockServerHttpRequest.get(BASE_URL).headers(headers).build();
  }

  private void assertForwardedHeadersRemoved(ServerHttpRequest request) {
    ForwardedHeaderUtils.FORWARDED_HEADER_NAMES
            .forEach(name -> assertThat(request.containsHeader(name)).isFalse());
  }

}
