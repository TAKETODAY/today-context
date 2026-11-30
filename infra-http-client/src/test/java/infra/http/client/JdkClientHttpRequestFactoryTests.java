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

package infra.http.client;

import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledForJreRange;
import org.junit.jupiter.api.condition.JRE;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.time.Duration;

import infra.http.HttpMethod;
import infra.http.HttpStatus;
import infra.util.StreamUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@Order(0)
class JdkClientHttpRequestFactoryTests extends AbstractHttpRequestFactoryTests {

  @Override
  protected ClientHttpRequestFactory createRequestFactory() {
    return new JdkClientHttpRequestFactory();
  }

  @Test
  void negativeReadTimeoutIsRejected() {
    var factory = new JdkClientHttpRequestFactory();
    org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
            .isThrownBy(() -> factory.setReadTimeout(-1))
            .withMessage("Timeout must be a non-negative value");
    org.assertj.core.api.Assertions.assertThatIllegalArgumentException()
            .isThrownBy(() -> factory.setReadTimeout(Duration.ofMillis(-1)))
            .withMessage("Timeout must be a non-negative value");
  }

  @Override
  @Test
  void httpMethods() throws Exception {
    super.httpMethods();
    assertHttpMethod("patch", HttpMethod.PATCH);
  }

  @Test
  public void contentLength0() throws IOException {
    URI uri = URI.create(this.baseUrl + "/methods/get");
    ClientHttpRequest request =
            new BufferingClientHttpRequestFactory(this.factory).createRequest(uri, HttpMethod.GET);

    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).as("Invalid response status").isEqualTo(HttpStatus.OK);
    }
  }

  @Test
  void readTimeoutZeroShouldNotThrowException() throws Exception {
    ((JdkClientHttpRequestFactory) factory).setReadTimeout(0);
    URI uri = URI.create(this.baseUrl + "/methods/get");
    ClientHttpRequest request =
            new BufferingClientHttpRequestFactory(this.factory).createRequest(uri, HttpMethod.GET);
    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
  }

  @Test
  void readTimeoutDurationZeroShouldNotThrowException() throws Exception {
    ((JdkClientHttpRequestFactory) factory).setReadTimeout(Duration.ZERO);
    URI uri = URI.create(this.baseUrl + "/methods/get");
    ClientHttpRequest request =
            new BufferingClientHttpRequestFactory(this.factory).createRequest(uri, HttpMethod.GET);
    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).isEqualTo(HttpStatus.OK);
    }
  }

  @Test
  void deleteRequestWithBody() throws Exception {
    URI uri = URI.create(baseUrl + "/echo");
    ClientHttpRequest request = this.factory.createRequest(uri, HttpMethod.DELETE);
    StreamUtils.copy("body", StandardCharsets.UTF_8, request.getBody());
    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).as("Invalid response status").isEqualTo(HttpStatus.OK);
      assertThat(response.getBody()).as("Invalid request body").hasContent("body");
    }
  }

  @Test
  void compressionDisabled() throws IOException {
    URI uri = URI.create(baseUrl + "/compress/");
    if (this.factory instanceof JdkClientHttpRequestFactory jdkClientHttpRequestFactory) {
      jdkClientHttpRequestFactory.enableCompression(false);
    }
    ClientHttpRequest request = this.factory.createRequest(uri, HttpMethod.POST);
    StreamUtils.copy("Payload to compress", StandardCharsets.UTF_8, request.getBody());
    try (ClientHttpResponse response = request.execute()) {
      assertThat(request.getHeaders().contains("Accept-Encoding")).isFalse();
      assertThat(response.getStatusCode()).as("Invalid response status").isEqualTo(HttpStatus.OK);
      assertThat(response.getHeaders().contains("Content-Encoding")).isTrue();
      assertThat(StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8))
              .as("Body should not be decompressed")
              .doesNotContain("Payload to compress");
    }
  }

  @Test
  void compressionGzip() throws IOException {
    URI uri = URI.create(baseUrl + "/compress/gzip");
    JdkClientHttpRequestFactory requestFactory = (JdkClientHttpRequestFactory) this.factory;
    requestFactory.enableCompression(true);
    ClientHttpRequest request = requestFactory.createRequest(uri, HttpMethod.POST);
    StreamUtils.copy("Payload to compress", StandardCharsets.UTF_8, request.getBody());
    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).as("Invalid response status").isEqualTo(HttpStatus.OK);
      assertThat(response.getHeaders().getFirst("Content-Encoding"))
              .as("Content Encoding should be removed").isNull();
      assertThat(response.getHeaders().getFirst("Content-Length"))
              .as("Content-Length should be removed").isNull();
      assertThat(response.getBody()).as("Invalid request body").hasContent("Payload to compress");
    }
  }

  @Test
  void compressionDeflate() throws IOException {
    URI uri = URI.create(baseUrl + "/compress/deflate");
    JdkClientHttpRequestFactory requestFactory = (JdkClientHttpRequestFactory) this.factory;
    requestFactory.enableCompression(true);
    ClientHttpRequest request = requestFactory.createRequest(uri, HttpMethod.POST);
    StreamUtils.copy("Payload to compress", StandardCharsets.UTF_8, request.getBody());
    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).as("Invalid response status").isEqualTo(HttpStatus.OK);
      assertThat(response.getHeaders().getFirst("Content-Encoding"))
              .as("Content Encoding should be removed").isNull();
      assertThat(response.getHeaders().getFirst("Content-Length"))
              .as("Content-Length should be removed").isNull();
      assertThat(response.getBody()).as("Invalid request body").hasContent("Payload to compress");
    }
  }

  @ParameterizedTest
  @ValueSource(strings = { "gzip", "deflate", "GZIP", "DEFLATE" })
  void gzipCompressionWithHeadRequest(String compression) throws IOException {
    URI uri = URI.create(baseUrl + "/headforcompress/" + compression);
    JdkClientHttpRequestFactory requestFactory = (JdkClientHttpRequestFactory) this.factory;
    requestFactory.enableCompression(true);
    ClientHttpRequest request = requestFactory.createRequest(uri, HttpMethod.HEAD);
    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).as("Invalid response status").isEqualTo(HttpStatus.OK);
      assertThat(response.getHeaders().getFirst("Content-Encoding"))
              .as("Content Encoding should be removed").isNull();
      assertThat(response.getHeaders().getFirst("Content-Length"))
              .as("Content-Length should be removed").isNull();
      assertThat(response.getBody()).as("Invalid response body").isEmpty();
    }
  }

  @Test
  @EnabledForJreRange(min = JRE.JAVA_19)
  void requestContentLengthHeaderWhenNoBody() throws Exception {
    URI uri = URI.create(baseUrl + "/header/Content-Length");
    assertNoContentLength(uri, HttpMethod.GET);
    assertNoContentLength(uri, HttpMethod.DELETE);
  }

  protected void assertNoContentLength(URI uri, HttpMethod method) throws Exception {
    ClientHttpRequest request = factory.createRequest(uri, method);
    try (ClientHttpResponse response = request.execute()) {
      assertThat(response.getStatusCode()).as("Invalid response status").isEqualTo(HttpStatus.OK);
      assertThat(StreamUtils.copyToString(response.getBody(), StandardCharsets.ISO_8859_1))
              .as("Invalid Content-Length request header").isEqualTo("Content-Length:null");
    }
  }

}
