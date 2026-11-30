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

package infra.http.reactive.server;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.net.URI;
import java.net.URISyntaxException;

import reactor.netty.http.server.HttpServerRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ReactorUriHelperTests {

  private final HttpServerRequest nettyRequest = mock();

  @Test
  void hostnameWithZoneId() throws URISyntaxException {
    given(nettyRequest.scheme()).willReturn("http");
    given(nettyRequest.hostName()).willReturn("fe80::a%en1");
    given(nettyRequest.hostPort()).willReturn(80);
    given(nettyRequest.uri()).willReturn("/");

    URI uri = ReactorUriHelper.createUri(nettyRequest);
    assertThat(uri).hasScheme("http")
            .hasHost("[fe80::a%25en1]")
            .hasPort(-1)
            .hasPath("/")
            .hasToString("http://[fe80::a%25en1]/");
  }

  @Test
  void requestUriWithScheme() throws URISyntaxException {
    given(nettyRequest.scheme()).willReturn("https");
    given(nettyRequest.hostName()).willReturn("example.org");
    given(nettyRequest.hostPort()).willReturn(443);
    given(nettyRequest.uri()).willReturn("https://example.org/path");

    URI uri = ReactorUriHelper.createUri(nettyRequest);
    assertThat(uri).hasScheme("https")
            .hasHost("example.org")
            .hasPort(-1)
            .hasPath("/path")
            .hasToString("https://example.org/path");
  }

  @Test
  void requestUriWithoutLeadingSlash() throws URISyntaxException {
    given(nettyRequest.scheme()).willReturn("https");
    given(nettyRequest.hostName()).willReturn("example.org");
    given(nettyRequest.hostPort()).willReturn(443);
    given(nettyRequest.uri()).willReturn("foo/bar");

    URI uri = ReactorUriHelper.createUri(nettyRequest);
    assertThat(uri).hasScheme("https")
            .hasHost("example.org")
            .hasPort(-1)
            .hasPath("/foo/bar")
            .hasToString("https://example.org/foo/bar");
  }

  @ParameterizedTest
  @CsvSource({ "http,8080", "ws,8080", "https,8443", "wss,8443" })
  void preservesNonDefaultPort(String scheme, int port) throws URISyntaxException {
    given(nettyRequest.scheme()).willReturn(scheme);
    given(nettyRequest.hostName()).willReturn("example.org");
    given(nettyRequest.hostPort()).willReturn(port);
    given(nettyRequest.uri()).willReturn("/path");

    assertThat(ReactorUriHelper.createUri(nettyRequest)).hasScheme(scheme).hasPort(port).hasPath("/path");
  }

  @Test
  void preservesEncodedZoneIdOnBracketedHost() throws URISyntaxException {
    given(nettyRequest.scheme()).willReturn("http");
    given(nettyRequest.hostName()).willReturn("[fe80::1%25en1]");
    given(nettyRequest.hostPort()).willReturn(80);
    given(nettyRequest.uri()).willReturn("/");

    assertThat(ReactorUriHelper.createUri(nettyRequest)).hasToString("http://[fe80::1%25en1]/");
  }

  @Test
  void absoluteRequestUriWithoutPathUsesServerAuthority() throws URISyntaxException {
    given(nettyRequest.scheme()).willReturn("https");
    given(nettyRequest.hostName()).willReturn("example.org");
    given(nettyRequest.hostPort()).willReturn(443);
    given(nettyRequest.uri()).willReturn("https://example.net");

    assertThat(ReactorUriHelper.createUri(nettyRequest)).hasToString("https://example.org");
  }

  @ParameterizedTest(name = "{displayName}({arguments})")
  @CsvSource(delimiter = '|', value = {
          "/prefix           | /prefix/",
          "/prefix1/prefix2  | /prefix1/prefix2/",
          "                  | /",
          "''                | /",
  })
  void forwardedPrefix(String forwardedPrefixHeader, String expectedPath) throws URISyntaxException {
    given(nettyRequest.scheme()).willReturn("https");
    given(nettyRequest.hostName()).willReturn("localhost");
    given(nettyRequest.hostPort()).willReturn(443);
    given(nettyRequest.uri()).willReturn("/");
    given(nettyRequest.forwardedPrefix()).willReturn(forwardedPrefixHeader);

    URI uri = ReactorUriHelper.createUri(nettyRequest);
    assertThat(uri).hasScheme("https")
            .hasHost("localhost")
            .hasPort(-1)
            .hasPath(expectedPath)
            .hasToString("https://localhost" + expectedPath);
  }

}
