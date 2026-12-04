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

package infra.restclient;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.List;

import infra.http.HttpHeaders;
import infra.http.HttpInputMessage;
import infra.http.HttpMethod;
import infra.http.HttpRequest;
import infra.http.HttpStatus;
import infra.http.HttpStatusCode;
import infra.http.MediaType;
import infra.http.client.ClientHttpResponse;
import infra.http.converter.StringHttpMessageConverter;
import infra.test.mock.http.client.MockClientHttpRequest;
import infra.util.StreamUtils;

import static infra.restclient.DefaultResponseErrorHandlerHttpStatusTests.mockRequest;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link DefaultResponseErrorHandler}.
 *
 * @author Arjen Poutsma
 * @author Juergen Hoeller
 * @author Denys Ivano
 */
public class DefaultResponseErrorHandlerTests {

  private final DefaultResponseErrorHandler handler = new DefaultResponseErrorHandler();

  private final ClientHttpResponse response = mock();

  @Test
  void hasErrorTrue() throws Exception {
    given(response.getStatusCode()).willReturn(HttpStatus.NOT_FOUND);
    assertThat(handler.hasError(response)).isTrue();
  }

  @Test
  void hasErrorFalse() throws Exception {
    given(response.getStatusCode()).willReturn(HttpStatus.OK);
    assertThat(handler.hasError(response)).isFalse();
  }

  @Test
  void handleError() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    given(response.getStatusCode()).willReturn(HttpStatus.NOT_FOUND);
    given(response.getStatusText()).willReturn("Not Found");
    given(response.getHeaders()).willReturn(headers);
    given(response.getBody()).willReturn(new ByteArrayInputStream("Hello World".getBytes(StandardCharsets.UTF_8)));

    assertThatExceptionOfType(HttpClientErrorException.class)
            .isThrownBy(() -> handler.handleError(mockRequest(), response))
            .withMessage("404 Not Found on GET request for \"/\": \"Hello World\"")
            .satisfies(ex -> assertThat(ex.getResponseHeaders()).isEqualTo(headers));
  }

  @Test
  void handleErrorWithUrlAndMethod() throws Exception {
    setupClientHttpResponse(HttpStatus.NOT_FOUND, "Hello World");
    MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("https://example.com"));
    assertThatExceptionOfType(HttpClientErrorException.class)
            .isThrownBy(() -> handler.handleError(request, response))
            .withMessage("404 Not Found on GET request for \"https://example.com\": \"Hello World\"");
  }

  @Test
  void handleErrorWithUrlAndQueryParameters() throws Exception {
    setupClientHttpResponse(HttpStatus.NOT_FOUND, "Hello World");
    MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET,
            URI.create("https://example.com/resource?access_token=123"));

    assertThatExceptionOfType(HttpClientErrorException.class)
            .isThrownBy(() -> handler.handleError(request, response))
            .withMessage("404 Not Found on GET request for \"https://example.com/resource\": \"Hello World\"");
  }

  @Test
  void handleErrorWithUrlAndNoBody() throws Exception {
    setupClientHttpResponse(HttpStatus.NOT_FOUND, null);
    HttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("https://example.com"));
    assertThatExceptionOfType(HttpClientErrorException.class)
            .isThrownBy(() -> handler.handleError(request, response))
            .withMessage("404 Not Found on GET request for \"https://example.com\": [no body]");
  }

  private void setupClientHttpResponse(HttpStatus status, @Nullable String textBody) throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    given(response.getStatusCode()).willReturn(status);
    given(response.getStatusText()).willReturn(status.getReasonPhrase());
    if (textBody != null) {
      headers.setContentType(MediaType.TEXT_PLAIN);
      given(response.getBody()).willReturn(new ByteArrayInputStream(textBody.getBytes(StandardCharsets.UTF_8)));
      given(response.getContentLength()).willReturn((long) textBody.length());
      given(response.getContentType()).willReturn(headers.getContentType());
    }
    given(response.getHeaders()).willReturn(headers);
  }

  @Test
  void handleErrorIOException() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    given(response.getStatusCode()).willReturn(HttpStatus.NOT_FOUND);
    given(response.getStatusText()).willReturn("Not Found");
    given(response.getHeaders()).willReturn(headers);
    given(response.getBody()).willThrow(new IOException());

    assertThatExceptionOfType(HttpClientErrorException.class)
            .isThrownBy(() -> handler.handleError(mockRequest(), response));
  }

  @Test
  void handleErrorNullResponse() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    given(response.getStatusCode()).willReturn(HttpStatus.NOT_FOUND);
    given(response.getStatusText()).willReturn("Not Found");
    given(response.getHeaders()).willReturn(headers);

    assertThatExceptionOfType(HttpClientErrorException.class).isThrownBy(() ->
            handler.handleError(mockRequest(), response));
  }

  @Test
  void handleErrorUsesConfiguredMessageConvertersForResponseBody() throws Exception {
    setupClientHttpResponse(HttpStatus.NOT_FOUND, "Hello World");
    handler.setMessageConverters(List.of(new StringHttpMessageConverter()));

    Throwable throwable = catchThrowable(() -> handler.handleError(mockRequest(), response));

    assertThat(throwable).isInstanceOf(HttpClientErrorException.class);
    HttpClientErrorException exception = (HttpClientErrorException) throwable;
    assertThat(exception.getResponseBodyAs(String.class)).isEqualTo("Hello World");
  }

  @Test
  void handleErrorWrapsIOExceptionFromResponseBodyConverter() throws Exception {
    setupClientHttpResponse(HttpStatus.NOT_FOUND, "Hello World");
    IOException failure = new IOException("conversion failed");
    handler.setMessageConverters(List.of(new FailingStringHttpMessageConverter(failure)));

    Throwable throwable = catchThrowable(() -> handler.handleError(mockRequest(), response));

    assertThat(throwable).isInstanceOf(HttpClientErrorException.class);
    HttpClientErrorException exception = (HttpClientErrorException) throwable;
    Throwable conversionFailure = catchThrowable(() -> exception.getResponseBodyAs(String.class));
    assertThat(conversionFailure).isInstanceOf(RestClientException.class).hasCause(failure);
  }

  @Test
  void handleErrorUsesResponseCharsetWhenFormattingBody() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.parseMediaType("text/plain; charset=ISO-8859-1"));
    String responseBody = "Hällo World";
    given(response.getStatusCode()).willReturn(HttpStatus.NOT_FOUND);
    given(response.getStatusText()).willReturn("Not Found");
    given(response.getHeaders()).willReturn(headers);
    given(response.getBody()).willReturn(new ByteArrayInputStream(responseBody.getBytes(StandardCharsets.ISO_8859_1)));
    given(response.getContentLength()).willReturn((long) responseBody.getBytes(StandardCharsets.ISO_8859_1).length);
    given(response.getContentType()).willReturn(headers.getContentType());

    assertThatExceptionOfType(HttpClientErrorException.class)
            .isThrownBy(() -> handler.handleError(mockRequest(), response))
            .withMessageContaining(responseBody);
  }

  @Test
  void handleErrorSupportsNullResponseBody() throws Exception {
    setupClientHttpResponse(HttpStatus.NOT_FOUND, null);
    DefaultResponseErrorHandler nullBodyHandler = new DefaultResponseErrorHandler() {
      @Override
      protected byte @Nullable [] getResponseBody(ClientHttpResponse response) {
        return null;
      }
    };

    assertThatExceptionOfType(HttpClientErrorException.class)
            .isThrownBy(() -> nullBodyHandler.handleError(mockRequest(), response))
            .withMessage("404 Not Found on GET request for \"/\": [no body]");
  }

  @Test
  public void hasErrorForUnknownStatusCode() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    given(response.getStatusCode()).willReturn(HttpStatusCode.valueOf(999));
    given(response.getStatusText()).willReturn("Custom status code");
    given(response.getHeaders()).willReturn(headers);

    assertThat(handler.hasError(response)).isFalse();
  }

  @Test
  public void handleErrorUnknownStatusCode() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    given(response.getStatusCode()).willReturn(HttpStatusCode.valueOf(999));
    given(response.getStatusText()).willReturn("Custom status code");
    given(response.getHeaders()).willReturn(headers);

    assertThatExceptionOfType(UnknownHttpStatusCodeException.class).isThrownBy(() ->
            handler.handleError(mockRequest(), response));
  }

  @Test
  public void hasErrorForCustomClientError() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    given(response.getStatusCode()).willReturn(HttpStatusCode.valueOf(499));
    given(response.getStatusText()).willReturn("Custom status code");
    given(response.getHeaders()).willReturn(headers);

    assertThat(handler.hasError(response)).isTrue();
  }

  @Test
  void handleErrorForCustomClientError() throws Exception {
    HttpStatusCode statusCode = HttpStatusCode.valueOf(499);
    String statusText = "Custom status code";

    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    String responseBody = "Hello World";
    var body = new TestByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));

    given(response.getStatusCode()).willReturn(statusCode);
    given(response.getStatusText()).willReturn(statusText);
    given(response.getHeaders()).willReturn(headers);
    given(response.getBody()).willReturn(body);

    Throwable throwable = catchThrowable(() -> handler.handleError(mockRequest(), response));

    // validate exception
    assertThat(throwable).isInstanceOf(HttpClientErrorException.class);
    HttpClientErrorException actualHttpClientErrorException = (HttpClientErrorException) throwable;
    assertThat(actualHttpClientErrorException.getStatusCode()).isEqualTo(statusCode);
    assertThat(actualHttpClientErrorException.getStatusText()).isEqualTo(statusText);
    assertThat(actualHttpClientErrorException.getResponseHeaders()).isEqualTo(headers);
    assertThat(actualHttpClientErrorException.getMessage()).contains(responseBody);
    assertThat(actualHttpClientErrorException.getResponseBodyAsString()).isEqualTo(responseBody);
  }

  @Test
  public void hasErrorForCustomServerError() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    given(response.getStatusCode()).willReturn(HttpStatusCode.valueOf(599));
    given(response.getStatusText()).willReturn("Custom status code");
    given(response.getHeaders()).willReturn(headers);

    assertThat(handler.hasError(response)).isTrue();
  }

  @Test
  void handleErrorForCustomServerError() throws Exception {
    HttpStatusCode statusCode = HttpStatusCode.valueOf(599);
    String statusText = "Custom status code";

    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);

    String responseBody = "Hello World";
    TestByteArrayInputStream body = new TestByteArrayInputStream(responseBody.getBytes(StandardCharsets.UTF_8));

    given(response.getStatusCode()).willReturn(statusCode);
    given(response.getStatusText()).willReturn(statusText);
    given(response.getHeaders()).willReturn(headers);
    given(response.getBody()).willReturn(body);

    Throwable throwable = catchThrowable(() -> handler.handleError(mockRequest(), response));

    // validate exception
    assertThat(throwable).isInstanceOf(HttpServerErrorException.class);
    HttpServerErrorException actualHttpServerErrorException = (HttpServerErrorException) throwable;
    assertThat(actualHttpServerErrorException.getStatusCode()).isEqualTo(statusCode);
    assertThat(actualHttpServerErrorException.getStatusText()).isEqualTo(statusText);
    assertThat(actualHttpServerErrorException.getResponseHeaders()).isEqualTo(headers);
    assertThat(actualHttpServerErrorException.getMessage()).contains(responseBody);
    assertThat(actualHttpServerErrorException.getResponseBodyAsString()).isEqualTo(responseBody);
  }

  @Test
  public void bodyAvailableAfterHasErrorForUnknownStatusCode() throws Exception {
    HttpHeaders headers = HttpHeaders.forWritable();
    headers.setContentType(MediaType.TEXT_PLAIN);
    TestByteArrayInputStream body = new TestByteArrayInputStream("Hello World".getBytes(StandardCharsets.UTF_8));

    given(response.getStatusCode()).willReturn(HttpStatusCode.valueOf(999));
    given(response.getStatusText()).willReturn("Custom status code");
    given(response.getHeaders()).willReturn(headers);
    given(response.getBody()).willReturn(body);

    assertThat(handler.hasError(response)).isFalse();
    assertThat(body.isClosed()).isFalse();
    assertThat(StreamUtils.copyToString(response.getBody(), StandardCharsets.UTF_8)).isEqualTo("Hello World");
  }

  private static class TestByteArrayInputStream extends ByteArrayInputStream {

    private boolean closed;

    public TestByteArrayInputStream(byte[] buf) {
      super(buf);
      this.closed = false;
    }

    public boolean isClosed() {
      return closed;
    }

    @Override
    public boolean markSupported() {
      return false;
    }

    @Override
    public synchronized void mark(int readlimit) {
      throw new UnsupportedOperationException("mark/reset not supported");
    }

    @Override
    public synchronized void reset() {
      throw new UnsupportedOperationException("mark/reset not supported");
    }

    @Override
    public void close() throws IOException {
      super.close();
      this.closed = true;
    }
  }

  private static final class FailingStringHttpMessageConverter extends StringHttpMessageConverter {

    private final IOException failure;

    private FailingStringHttpMessageConverter(IOException failure) {
      this.failure = failure;
    }

    @Override
    protected String readInternal(Class<? extends String> clazz, HttpInputMessage inputMessage) throws IOException {
      throw this.failure;
    }
  }

}
