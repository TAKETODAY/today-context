package infra.web.filter;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.net.UnixDomainSocketAddress;
import java.util.Enumeration;

import infra.http.HttpStatus;
import infra.web.Filter;
import infra.web.FilterChain;
import infra.web.ServerHttpExchange;
import infra.web.mock.MockFilterChain;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.mock.MockServerHttpExchange;
import infra.web.mock.api.MockDispatchType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 5.0 2026/7/25 10:01
 */
class ForwardedHeaderFilterTests {

  private static final String FORWARDED = "forwarded";

  private static final String X_FORWARDED_PROTO = "x-forwarded-proto";

  private static final String X_FORWARDED_HOST = "x-forwarded-host";

  private static final String X_FORWARDED_PORT = "x-forwarded-port";

  private static final String X_FORWARDED_SSL = "x-forwarded-ssl";

  private static final String X_FORWARDED_PREFIX = "x-forwarded-prefix";

  private static final String X_FORWARDED_FOR = "x-forwarded-for";

  private final MockFilterChain filterChain = new MockFilterChain();

  private MockRequest request;

  @BeforeEach
  void setup() {
    this.request = new MockRequest();
    this.request.setScheme("http");
    this.request.setServerName("localhost");
    this.request.setServerPort(80);
  }

  @Test
  void shouldFilter() {
    testShouldFilter(FORWARDED);
    testShouldFilter(X_FORWARDED_HOST);
    testShouldFilter(X_FORWARDED_PORT);
    testShouldFilter(X_FORWARDED_PROTO);
    testShouldFilter(X_FORWARDED_SSL);
    testShouldFilter(X_FORWARDED_PREFIX);
    testShouldFilter(X_FORWARDED_FOR);
  }

  private void testShouldFilter(String headerName) {
    MockRequest request = new MockRequest();
    request.addHeader(headerName, "1");
    assertThat(new ForwardedHeaderFilter(false).shouldNotFilter(new MockServerHttpExchange(request))).isFalse();
  }

  @Test
  void shouldNotFilter() {
    assertThat(new ForwardedHeaderFilter(false).shouldNotFilter(new MockServerHttpExchange(request))).isTrue();
  }

  @ParameterizedTest
  @ValueSource(strings = { "https", "wss" })
  void forwardedRequest(String protocol) throws Exception {
    this.request.setRequestURI("/mvc-showcase");
    this.request.addHeader(X_FORWARDED_PROTO, protocol);
    this.request.addHeader(X_FORWARDED_HOST, "84.198.58.199");
    this.request.addHeader(X_FORWARDED_PORT, "443");
    this.request.addHeader("foo", "bar");
    this.request.addHeader(X_FORWARDED_FOR, "[203.0.113.195]");

    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.doFilter(new MockServerHttpExchange(request), this.filterChain);
    ServerHttpExchange actual = this.filterChain.getContext();

    assertThat(actual).isNotNull();
    assertThat(actual.getRequestURL().toString()).isEqualTo(protocol + "://84.198.58.199/mvc-showcase");
    assertThat(actual.getScheme()).isEqualTo(protocol);
    assertThat(actual.getServerName()).isEqualTo("84.198.58.199");
    assertThat(actual.getServerPort()).isEqualTo(443);
    assertThat(actual.isSecure()).isTrue();

    assertThat(actual.getHeader(X_FORWARDED_PROTO)).isNull();
    assertThat(actual.getHeader(X_FORWARDED_HOST)).isNull();
    assertThat(actual.getHeader(X_FORWARDED_PORT)).isNull();
    assertThat(actual.getHeader(X_FORWARDED_FOR)).isNull();
    assertThat(actual.getHeader("foo")).isEqualTo("bar");
  }

  @Test
  void forwardedRequestWithUppercaseProtocol() throws Exception {
    this.request.setRequestURI("/mvc-showcase");
    this.request.addHeader(X_FORWARDED_PROTO, "HTTPS");
    this.request.addHeader(X_FORWARDED_HOST, "84.198.58.199");

    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.doFilter(new MockServerHttpExchange(request), this.filterChain);
    ServerHttpExchange actual = this.filterChain.getContext();

    assertThat(actual.getScheme()).isEqualTo("HTTPS");
    assertThat(actual.getServerPort()).isEqualTo(443);
    assertThat(actual.isSecure()).isTrue();
    assertThat(actual.getRequestURL()).isEqualTo("HTTPS://84.198.58.199/mvc-showcase");
  }

  @Test
  void forwardedRequestInRemoveOnlyMode() throws Exception {
    this.request.setRequestURI("/mvc-showcase");
    this.request.addHeader(X_FORWARDED_PROTO, "https");
    this.request.addHeader(X_FORWARDED_HOST, "84.198.58.199");
    this.request.addHeader(X_FORWARDED_PORT, "443");
    this.request.addHeader(X_FORWARDED_SSL, "on");
    this.request.addHeader("foo", "bar");
    this.request.addHeader(X_FORWARDED_FOR, "203.0.113.195");

    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.setRemoveOnly(true);
    filter.doFilter(new MockServerHttpExchange(request), this.filterChain);
    MockRequest actual = this.filterChain.getRequest();

    ServerHttpExchange context = filterChain.getContext();

    assertThat(actual).isNotNull();
    assertThat(context.getRequestURL()).isEqualTo("http://localhost/mvc-showcase");
    assertThat(context.getScheme()).isEqualTo("http");
    assertThat(context.getServerName()).isEqualTo("localhost");
    assertThat(context.getServerPort()).isEqualTo(80);
    assertThat(context.isSecure()).isFalse();
    assertThat(context.getRemoteAddress()).isEqualTo(MockRequest.DEFAULT_REMOTE_ADDR);

    assertThat(context.getHeader(X_FORWARDED_PROTO)).isNull();
    assertThat(context.getHeader(X_FORWARDED_HOST)).isNull();
    assertThat(context.getHeader(X_FORWARDED_PORT)).isNull();
    assertThat(context.getHeader(X_FORWARDED_SSL)).isNull();
    assertThat(context.getHeader(X_FORWARDED_FOR)).isNull();
    assertThat(context.getHeader("foo")).isEqualTo("bar");
  }

  @Test
  void forwardedRequestWithSsl() throws Exception {
    this.request.setRequestURI("/mvc-showcase");
    this.request.addHeader(X_FORWARDED_SSL, "on");
    this.request.addHeader(X_FORWARDED_HOST, "84.198.58.199");
    this.request.addHeader(X_FORWARDED_PORT, "443");
    this.request.addHeader("foo", "bar");

    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.doFilter(new MockServerHttpExchange(request), this.filterChain);
    MockRequest actual = this.filterChain.getRequest();

    ServerHttpExchange context = filterChain.getContext();
    assertThat(actual).isNotNull();
    assertThat(context.getRequestURL()).isEqualTo("https://84.198.58.199/mvc-showcase");
    assertThat(context.getScheme()).isEqualTo("https");
    assertThat(context.getServerName()).isEqualTo("84.198.58.199");
    assertThat(context.getServerPort()).isEqualTo(443);
    assertThat(context.isSecure()).isTrue();

    assertThat(context.getHeader(X_FORWARDED_SSL)).isNull();
    assertThat(context.getHeader(X_FORWARDED_HOST)).isNull();
    assertThat(context.getHeader(X_FORWARDED_PORT)).isNull();
    assertThat(context.getHeader("foo")).isEqualTo("bar");
  }

  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void hidesForwardedHeadersFromAllAccessors(boolean removeOnly) throws Exception {
    this.request.addHeader(X_FORWARDED_PROTO, "https");
    this.request.addHeader(FORWARDED, "proto=https");
    this.request.addHeader("foo", "bar");
    MockServerHttpExchange original = new MockServerHttpExchange(this.request);
    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.setRemoveOnly(removeOnly);
    filter.doFilter(original, this.filterChain);
    ServerHttpExchange actual = this.filterChain.getContext();

    for (String name : new String[] { FORWARDED, X_FORWARDED_PROTO }) {
      assertThat(actual.getHeader(name)).isNull();
      assertThat(actual.getHeaders(name)).isEmpty();
      assertThat(actual.getHeaderNames()).doesNotContain(name);
      assertThat(actual.getHeaders().contains(name)).isFalse();
      assertThat(actual.requestHeaders().contains(name)).isFalse();
      assertThat(actual.containsHeader(name)).isFalse();
      assertThat(actual.containsHeaderValue(name, original.getHeader(name))).isFalse();
      assertThat(original.containsHeader(name)).isTrue();
    }
    assertThat(actual.getHeaders().getFirst("foo")).isEqualTo("bar");
    assertThat(actual.containsHeaderValue("foo", "bar")).isTrue();
    assertThatThrownBy(() -> actual.getHeaders().add("foo", "baz"))
            .isInstanceOf(UnsupportedOperationException.class);
    assertThat(original.getHeaders("foo")).containsExactly("bar");
  }

  @Test
  void uriAndRequestPathUseForwardedOriginAndPrefix() throws Exception {
    this.request.setRequestURI("/items/a%2Fb");
    this.request.setQueryString("q=a%2Bb&next=%2Fhome");
    this.request.addHeader(X_FORWARDED_PROTO, "https");
    this.request.addHeader(X_FORWARDED_HOST, "example.org");
    this.request.addHeader(X_FORWARDED_PREFIX, "/edge%20app");
    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.setUseForwardedPrefix(true);
    filter.doFilter(new MockServerHttpExchange(this.request), this.filterChain);
    ServerHttpExchange actual = this.filterChain.getContext();

    assertThat(actual.getURI().toString())
            .isEqualTo("https://example.org/edge%20app/items/a%2Fb?q=a%2Bb&next=%2Fhome");
    assertThat(actual.getRequestPath().value()).isEqualTo("/edge%20app/items/a%2Fb");
    assertThat(actual.getRequestPath().contextPath().value()).isEqualTo("/edge%20app");
    assertThat(actual.getRequestPath().pathWithinApplication().value()).isEqualTo("/items/a%2Fb");
  }

  @Test
  void supportsNonInetLocalAddress() throws Exception {
    this.request.addHeader(X_FORWARDED_PROTO, "https");
    var localAddress = UnixDomainSocketAddress.of("infra.sock");
    MockServerHttpExchange original = new MockServerHttpExchange(this.request) {
      @Override
      public SocketAddress localAddress() {
        return localAddress;
      }
    };
    new ForwardedHeaderFilter(false).doFilter(original, this.filterChain);

    assertThat(this.filterChain.getContext()).isNotNull();
    assertThat(this.filterChain.getContext().localAddress()).isEqualTo(localAddress);
  }

  @Test
  void uriAndRequestPathTrackForwardDispatch() throws Exception {
    this.request.setRequestURI("/before");
    this.request.addHeader(X_FORWARDED_PROTO, "https");
    this.request.addHeader(X_FORWARDED_PREFIX, "/edge");
    MockServerHttpExchange original = new MockServerHttpExchange(this.request) {
      @Override
      public String getRequestURI() {
        return request.getRequestURI();
      }
    };
    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.setUseForwardedPrefix(true);
    filter.doFilter(original, this.filterChain);
    ServerHttpExchange actual = this.filterChain.getContext();
    assertThat(actual.getURI().getRawPath()).isEqualTo("/edge/before");
    assertThat(actual.getRequestPath().pathWithinApplication().value()).isEqualTo("/before");

    this.request.setRequestURI("/after%20forward");

    assertThat(actual.getURI().toString()).isEqualTo("https://localhost/edge/after%20forward");
    assertThat(actual.getRequestPath().value()).isEqualTo("/edge/after%20forward");
    assertThat(actual.getRequestPath().pathWithinApplication().value()).isEqualTo("/after%20forward");
  }

  @Test
  void uriIgnoresMalformedQuery() throws Exception {
    this.request.setRequestURI("/path%20name");
    this.request.setQueryString("q=bad%query");
    this.request.addHeader(X_FORWARDED_PROTO, "https");
    new ForwardedHeaderFilter(false).doFilter(new MockServerHttpExchange(this.request), this.filterChain);

    assertThat(this.filterChain.getContext().getURI().toString()).isEqualTo("https://localhost/path%20name");
  }

  @Test
  void forwardedRequestWithForwardDispatch() throws Exception {
    this.request.setRequestURI("/foo");
    this.request.addHeader(X_FORWARDED_PROTO, "https");
    this.request.addHeader(X_FORWARDED_HOST, "www.mycompany.example");
    this.request.addHeader(X_FORWARDED_PORT, "443");

    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(false);
    filter.doFilter(new MockServerHttpExchange(request), this.filterChain);
    MockRequest wrappedRequest = this.filterChain.getRequest();

    this.request.setDispatchType(MockDispatchType.FORWARDED);
    this.request.setRequestURI("/bar");
    this.filterChain.reset();

    filter.doFilter(new MockServerHttpExchange(wrappedRequest), this.filterChain);
    MockRequest actual = this.filterChain.getRequest();

    ServerHttpExchange context = filterChain.getContext();

    assertThat(actual).isNotNull();
    assertThat(context.getRequestURI()).isEqualTo("/bar");
    assertThat(context.getRequestURL()).isEqualTo("https://www.mycompany.example/bar");
  }

  @Nested
  class InvalidRequests {

    @Test
    void shouldRejectInvalidForwardedForIpv4() throws Exception {
      request.addHeader(FORWARDED, "for=127.0.0.1:");

      MockResponse response = new MockResponse();
      new ForwardedHeaderFilter(true).doFilter(new MockServerHttpExchange(request, response), filterChain);
      assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void shouldRejectInvalidForwardedForIpv6() throws Exception {
      request.addHeader(FORWARDED, "for=\"2a02:918:175:ab60:45ee:c12c:dac1:808b\"");

      MockResponse response = new MockResponse();
      new ForwardedHeaderFilter(true).doFilter(new MockServerHttpExchange(request, response), filterChain);
      assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

    @Test
    void shouldRejectInvalidForwardedPort() throws Exception {
      request.addHeader(X_FORWARDED_PORT, "invalid");

      MockResponse response = new MockResponse();
      new ForwardedHeaderFilter(false).doFilter(new MockServerHttpExchange(request, response), filterChain);
      assertThat(response.getStatus()).isEqualTo(HttpStatus.BAD_REQUEST.value());
    }

  }

  @Nested
  class ForwardedPrefix {

    @Test
    void contextPathPreserveEncoding() throws Exception {
      request.setRequestURI("/app%20/path/");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRequestURI()).isEqualTo("/app%20/path/");
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/app%20/path/");
    }

    @Test
    void requestUri() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/");
      request.setRequestURI("/app/path");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRequestURI()).isEqualTo("/app/path");
    }

    @Test
    void requestUriWithTrailingSlash() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/");
      request.setRequestURI("/app/path/");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRequestURI()).isEqualTo("/app/path/");
    }

    @Test
    void requestUriPreserveEncoding() throws Exception {
      request.setRequestURI("/app/path%20with%20spaces/");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);

      assertThat(actual.getRequestURI()).isEqualTo("/app/path%20with%20spaces/");
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/app/path%20with%20spaces/");
    }

    @Test
    void requestUriRootUrl() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/");
      request.setRequestURI("/app");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRequestURI()).isEqualTo("/app");
    }

    @Test
    void requestUriPreserveSemicolonContent() throws Exception {
      request.setRequestURI("/path;a=b/with/semicolon");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);

      assertThat(actual.getRequestURI()).isEqualTo("/path;a=b/with/semicolon");
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/path;a=b/with/semicolon");
    }

    @Test
    void caseInsensitiveForwardedPrefix() throws Exception {
      request = new MockRequest() {

        @Override
        public String getHeader(String header) {
          Enumeration<String> names = getHeaderNames();
          while (names.hasMoreElements()) {
            String name = names.nextElement();
            if (name.equals(header)) {
              return super.getHeader(header);
            }
          }
          return null;
        }
      };
      request.addHeader(X_FORWARDED_PREFIX, "/prefix");
      request.setRequestURI("/path");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRequestURI()).isEqualTo("/prefix/path");
    }

    @Test
    void requestUriWithForwardedPrefix() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/prefix");
      request.setRequestURI("/mvc-showcase");

      ServerHttpExchange actual = filterAndGetWrappedRequest(false);
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/prefix/mvc-showcase");
    }

    @Test
    void requestUriWithPrefixWithoutLeadingSlash() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "prefix");
      request.setRequestURI("/mvc-showcase");

      ServerHttpExchange actual = filterAndGetWrappedRequest(false);
      assertThat(actual.getRequestURI()).isEqualTo("/prefix/mvc-showcase");
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/prefix/mvc-showcase");
    }

    @Test
    void requestUriWithForwardedPrefixTrailingSlash() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/prefix/");
      request.setRequestURI("/mvc-showcase");

      ServerHttpExchange actual = filterAndGetWrappedRequest(false);
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/prefix/mvc-showcase");
    }

    @Test
    void shouldConcatenatePrefixes() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/first,/second");
      request.setRequestURI("/mvc-showcase");

      ServerHttpExchange actual = filterAndGetWrappedRequest(false);
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/first/second/mvc-showcase");
    }

    @Test
    void shouldConcatenatePrefixesWithTrailingSlashes() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/first/,/second//");
      request.setRequestURI("/mvc-showcase");

      ServerHttpExchange actual = filterAndGetWrappedRequest(false);
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/first/second/mvc-showcase");
    }

    @Test
    void shouldRemoveSingleTrailingSlash() throws Exception {
      request.addHeader(X_FORWARDED_PREFIX, "/prefix,/");
      request.setRequestURI("/mvc-showcase");

      ServerHttpExchange actual = filterAndGetWrappedRequest(false);
      assertThat(actual.getRequestURL()).isEqualTo("http://localhost/prefix/mvc-showcase");
    }

  }

  @Nested
  class ForwardedFor {

    @Test
    void xForwardedForEmpty() throws Exception {
      request.addHeader(X_FORWARDED_FOR, "");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRemoteAddress()).isEqualTo(MockRequest.DEFAULT_REMOTE_ADDR);
      assertThat(actual.getRemotePort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

    @Test
    void xForwardedForSingleIdentifier() throws Exception {
      request.addHeader(X_FORWARDED_FOR, "203.0.113.195");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRemoteAddress()).isEqualTo("203.0.113.195");
      assertThat(actual.getRemotePort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

    @Test
    void xForwardedForMultipleIdentifiers() throws Exception {
      request.addHeader(X_FORWARDED_FOR, "203.0.113.195, 70.41.3.18, 150.172.238.178");
      ServerHttpExchange actual = filterAndGetWrappedRequest(false);

      assertThat(actual.getRemoteAddress()).isEqualTo("203.0.113.195");
      assertThat(actual.getRemotePort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

    @Test
    void forwardedForIpV4Identifier() throws Exception {
      request.addHeader(FORWARDED, "for=203.0.113.195");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);

      assertThat(actual.getRemoteAddress()).isEqualTo("203.0.113.195");
      assertThat(actual.getRemotePort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

    @Test
    void forwardedForIpV6Identifier() throws Exception {
      request.addHeader(FORWARDED, "for=\"[2001:db8:cafe::17]\"");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);

      assertThat(actual.getRemoteAddress()).isEqualTo("[2001:db8:cafe::17]");
      assertThat(actual.getRemotePort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

    @Test
    void forwardedForIpV4IdentifierWithPort() throws Exception {
      request.addHeader(FORWARDED, "for=\"203.0.113.195:47011\"");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);

      assertThat(actual.getRemoteAddress()).isEqualTo("203.0.113.195");
      assertThat(actual.getRemotePort()).isEqualTo(47011);
    }

    @Test
    void forwardedForIpV6IdentifierWithPort() throws Exception {
      request.addHeader(FORWARDED, "For=\"[2001:db8:cafe::17]:47011\"");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);

      assertThat(actual.getRemoteAddress()).isEqualTo("[2001:db8:cafe::17]");
      assertThat(actual.getRemotePort()).isEqualTo(47011);
    }

    @Test
    void forwardedForMultipleIdentifiers() throws Exception {
      request.addHeader(FORWARDED, "for=203.0.113.195;proto=http, for=\"[2001:db8:cafe::17]\", for=unknown");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);

      assertThat(actual.getRemoteAddress()).isEqualTo("203.0.113.195");
      assertThat(actual.getRemotePort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

  }

  @Nested
  class ForwardedBy {

    @Test
    void forwardedByIpV4Identifier() throws Exception {
      request.addHeader(FORWARDED, "By=203.0.113.195");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);
      InetSocketAddress localAddress = (InetSocketAddress) actual.localAddress();

      assertThat(localAddress.getHostString()).isEqualTo("203.0.113.195");
      assertThat(localAddress.getPort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

    @Test
    void forwardedByIpV6Identifier() throws Exception {
      request.addHeader(FORWARDED, "By=\"[2001:db8:cafe::17]\"");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);
      InetSocketAddress localAddress = (InetSocketAddress) actual.localAddress();

      assertThat(localAddress.getHostString()).isEqualTo("[2001:db8:cafe::17]");
      assertThat(localAddress.getPort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

    @Test
    void forwardedByIpV4IdentifierWithPort() throws Exception {
      request.addHeader(FORWARDED, "By=\"203.0.113.195:47011\"");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);
      InetSocketAddress localAddress = (InetSocketAddress) actual.localAddress();
      assertThat(localAddress.getHostString()).isEqualTo("203.0.113.195");
      assertThat(localAddress.getPort()).isEqualTo(47011);
    }

    @Test
    void forwardedByIpV6IdentifierWithPort() throws Exception {
      request.addHeader(FORWARDED, "By=\"[2001:db8:cafe::17]:47011\"");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);
      InetSocketAddress localAddress = (InetSocketAddress) actual.localAddress();
      assertThat(localAddress.getHostString()).isEqualTo("[2001:db8:cafe::17]");
      assertThat(localAddress.getPort()).isEqualTo(47011);
    }

    @Test
    void forwardedByMultipleIdentifiers() throws Exception {
      request.addHeader(FORWARDED, "by=203.0.113.195;proto=http, by=\"[2001:db8:cafe::17]\", by=unknown");
      ServerHttpExchange actual = filterAndGetWrappedRequest(true);
      InetSocketAddress localAddress = (InetSocketAddress) actual.localAddress();

      assertThat(localAddress.getHostString()).isEqualTo("203.0.113.195");
      assertThat(localAddress.getPort()).isEqualTo(MockRequest.DEFAULT_SERVER_PORT);
    }

  }

  @Nested
  class SendRedirect {

    private ForwardedHeaderFilter filter;

    @Test
    void sendRedirectWithAbsolutePath() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");

      String redirectedUrl = sendRedirect("/foo/bar");
      assertThat(redirectedUrl).isEqualTo("https://example.com/foo/bar");
    }

    @Test
    void sendRedirectWithAbsolutePathQueryParamAndFragment() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");
      request.setQueryString("oldqp=1");

      String redirectedUrl = sendRedirect("/foo/bar?newqp=2#fragment");
      assertThat(redirectedUrl).isEqualTo("https://example.com/foo/bar?newqp=2#fragment");
    }

    @Test
    void sendRedirectWithContextPath() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");

      String redirectedUrl = sendRedirect("/context/foo/bar");
      assertThat(redirectedUrl).isEqualTo("https://example.com/context/foo/bar");
    }

    @Test
    void sendRedirectWithRelativePath() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");
      request.setRequestURI("/parent/");

      String redirectedUrl = sendRedirect("foo/bar");
      assertThat(redirectedUrl).isEqualTo("https://example.com/parent/foo/bar");
    }

    @Test
    void sendRedirectWithFileInPathAndRelativeRedirect() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");
      request.setRequestURI("/context/a");

      String redirectedUrl = sendRedirect("foo/bar");
      assertThat(redirectedUrl).isEqualTo("https://example.com/context/foo/bar");
    }

    @Test
    void sendRedirectWithRelativePathIgnoresFile() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");
      request.setRequestURI("/parent");

      String redirectedUrl = sendRedirect("foo/bar");
      assertThat(redirectedUrl).isEqualTo("https://example.com/foo/bar");
    }

    @Test
    void sendRedirectWithLocationDotDotPath() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");

      String redirectedUrl = sendRedirect("parent/../foo/bar");
      assertThat(redirectedUrl).isEqualTo("https://example.com/foo/bar");
    }

    @Test
    void sendRedirectWithLocationHasScheme() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");

      String location = "http://company.example/foo/bar";
      String redirectedUrl = sendRedirect(location);
      assertThat(redirectedUrl).isEqualTo(location);
    }

    @Test
    void sendRedirectWithLocationSlashSlash() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");

      String location = "//other.info/foo/bar";
      String redirectedUrl = sendRedirect(location);
      assertThat(redirectedUrl).isEqualTo(("https:" + location));
    }

    @Test
    void sendRedirectWithLocationSlashSlashParentDotDot() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");

      String location = "//other.info/parent/../foo/bar";
      String redirectedUrl = sendRedirect(location);
      assertThat(redirectedUrl).isEqualTo(("https:" + location));
    }

    @Test
    void sendRedirectWithNoXForwardedAndAbsolutePath() throws Exception {
      String redirectedUrl = sendRedirect("/foo/bar");
      assertThat(redirectedUrl).isEqualTo("/foo/bar");
    }

    @Test
    void sendRedirectWithNoXForwardedAndDotDotPath() throws Exception {
      String redirectedUrl = sendRedirect("../foo/bar");
      assertThat(redirectedUrl).isEqualTo("../foo/bar");
    }

    @Test
    void sendRedirectWithUnencodedForwardedPrefix() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PREFIX, "/edge app");
      request.setRequestURI("/parent/");
      this.filter = new ForwardedHeaderFilter(false);
      this.filter.setUseForwardedPrefix(true);

      String redirectedUrl = sendRedirect("foo/bar");
      assertThat(redirectedUrl).isEqualTo("https://example.com/edge app/parent/foo/bar");
    }

    @Test
    void sendRedirectWhenRequestOnlyAndXForwardedThenUsesRelativeRedirects() throws Exception {
      request.addHeader(X_FORWARDED_PROTO, "https");
      request.addHeader(X_FORWARDED_HOST, "example.com");
      request.addHeader(X_FORWARDED_PORT, "443");

      this.filter = new ForwardedHeaderFilter(false);
      this.filter.setRelativeRedirects(true);
      String location = sendRedirect("/a");

      assertThat(location).isEqualTo("/a");
    }

    @Test
    void sendRedirectWhenRequestOnlyAndNoXForwardedThenUsesRelativeRedirects() throws Exception {
      this.filter = new ForwardedHeaderFilter(true);
      this.filter.setRelativeRedirects(true);
      String location = sendRedirect("/a");

      assertThat(location).isEqualTo("/a");
    }

    private String sendRedirect(final String location) throws Exception {
      Filter redirectFilter = new Filter() {
        @Override
        public void doFilter(ServerHttpExchange exchange, FilterChain chain) throws Exception {
          exchange.sendRedirect(location);
        }
      };
      this.filter = this.filter == null ? new ForwardedHeaderFilter(false) : this.filter;
      MockResponse response = new MockResponse();
      FilterChain filterChain = new MockFilterChain(mock(), this.filter, redirectFilter);
      filterChain.doFilter(new MockServerHttpExchange(request, response));
      return response.getRedirectedUrl();
    }
  }

  private ServerHttpExchange filterAndGetWrappedRequest(boolean useStandardHeader) throws Exception {
    ForwardedHeaderFilter filter = new ForwardedHeaderFilter(useStandardHeader);
    filter.setUseForwardedPrefix(true);
    filter.doFilter(new MockServerHttpExchange(request), this.filterChain);
    return this.filterChain.getContext();
  }

}
