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

package infra.web.handler.function;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.ArgumentCaptor;

import java.io.IOException;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.Collections;

import infra.http.CacheControl;
import infra.http.MediaType;
import infra.http.converter.json.JacksonJsonHttpMessageConverter;
import infra.http.server.ServerHttpResponse;
import infra.web.ServerHttpExchange;
import infra.web.async.DeferredResult;
import infra.web.async.WebAsyncManager;
import infra.web.mock.MockServerHttpExchange;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 5.0 2024/9/17 14:39
 */
class StreamingServerResponseTests {

  private MockRequest mockRequest;

  private MockResponse mockResponse;

  MockServerHttpExchange exchange;

  @BeforeEach
  void setUp() {
    this.mockRequest = new MockRequest("GET", "https://example.com");
    this.mockRequest.setAsyncSupported(true);
    this.mockResponse = new MockResponse();

    exchange = new MockServerHttpExchange(mockRequest, mockResponse);
  }

  @Test
  void writeSingleString() throws Throwable {
    String body = "data: foo bar\n\n";
    ServerResponse response = ServerResponse.ok()
            .contentType(MediaType.TEXT_EVENT_STREAM)
            .stream(stream -> {
              try {
                stream.write(body).complete();
              }
              catch (IOException ex) {
                throw new UncheckedIOException(ex);
              }
            });

    ServerResponse.Context context = Collections::emptyList;
    Object mav = response.writeTo(exchange, context);
    assertThat(mav).isNull();
    assertThat(this.mockResponse.getContentType()).isEqualTo(MediaType.TEXT_EVENT_STREAM.toString());
    assertThat(this.mockResponse.getContentAsString()).isEqualTo(body);
  }

  @Test
  void writeBytes() throws Throwable {
    String body = "data: foo bar\n\n";
    ServerResponse response = ServerResponse
            .ok()
            .contentType(MediaType.TEXT_EVENT_STREAM)
            .cacheControl(CacheControl.noCache())
            .stream(stream -> {
              try {
                stream.write(body.getBytes(StandardCharsets.UTF_8)).complete();
              }
              catch (IOException ex) {
                throw new UncheckedIOException(ex);
              }
            });
    ServerResponse.Context context = Collections::emptyList;
    Object mav = response.writeTo(exchange, context);
    assertThat(mav).isNull();
    assertThat(this.mockResponse.getContentType()).isEqualTo(MediaType.TEXT_EVENT_STREAM.toString());
    assertThat(this.mockResponse.getContentAsString()).isEqualTo(body);
  }

  @Test
  void writeWithConverters() throws Throwable {
    ServerResponse response = ServerResponse
            .ok()
            .contentType(MediaType.APPLICATION_NDJSON)
            .cacheControl(CacheControl.noCache())
            .stream(stream -> {
              try {
                stream.write(new Person("John", 51), MediaType.APPLICATION_JSON)
                        .write(new byte[] { '\n' })
                        .flush();
                stream.write(new Person("Jane", 42), MediaType.APPLICATION_JSON)
                        .write(new byte[] { '\n' })
                        .complete();
              }
              catch (IOException ex) {
                throw new UncheckedIOException(ex);
              }
            });

    ServerResponse.Context context = () -> Collections.singletonList(new JacksonJsonHttpMessageConverter());
    Object mav = response.writeTo(exchange, context);
    assertThat(mav).isNull();
    assertThat(this.mockResponse.getContentType()).isEqualTo(MediaType.APPLICATION_NDJSON.toString());
    assertThat(this.mockResponse.getContentAsString()).isEqualTo("""
            {"name":"John","age":51}
            {"name":"Jane","age":42}
            """);
  }

  @Test
  void publishesAnExplicitErrorThroughTheDeferredResult() throws Exception {
    var failure = new IOException("stream error");
    var output = mock(ServerHttpResponse.class);
    var manager = mock(WebAsyncManager.class);
    var exchange = mock(ServerHttpExchange.class);
    given(exchange.asHttpOutputMessage()).willReturn(output);
    given(exchange.asyncManager()).willReturn(manager);
    var response = (StreamingServerResponse) ServerResponse.ok().stream(stream -> stream
            .onTimeout(() -> { })
            .onError(error -> { })
            .onComplete(() -> { })
            .error(failure));

    response.writeToInternal(exchange, Collections::emptyList);

    var result = ArgumentCaptor.forClass(DeferredResult.class);
    then(manager).should().startDeferredResultProcessing(result.capture());
    assertThat(result.getValue().getResult()).isSameAs(failure);
  }

  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void stopsSendingAfterAnOutputFailure(boolean onFlush) throws Exception {
    var failure = new IOException("closed output");
    var output = mock(ServerHttpResponse.class);
    var manager = mock(WebAsyncManager.class);
    var exchange = mock(ServerHttpExchange.class);
    given(exchange.asHttpOutputMessage()).willReturn(output);
    given(exchange.asyncManager()).willReturn(manager);
    byte[] bytes = { 1 };
    if (onFlush) {
      willThrow(failure).given(output).flush();
    }
    else {
      var body = mock(OutputStream.class);
      given(output.getBody()).willReturn(body);
      willThrow(failure).given(body).write(bytes);
    }
    var response = (StreamingServerResponse) ServerResponse.ok().stream(stream -> {
      assertThatIOException().isThrownBy(() -> {
        if (onFlush) {
          stream.flush();
        }
        else {
          stream.write(bytes);
        }
      }).isSameAs(failure);
      stream.flush();
      stream.error(failure);
      stream.complete();
    });

    response.writeToInternal(exchange, Collections::emptyList);

    var result = ArgumentCaptor.forClass(DeferredResult.class);
    then(manager).should().startDeferredResultProcessing(result.capture());
    assertThat(result.getValue().hasResult()).isFalse();
  }

  @Test
  void completionReportsAFlushFailureThroughTheDeferredResult() throws Exception {
    var failure = new IOException("cannot flush");
    var output = mock(ServerHttpResponse.class);
    var manager = mock(WebAsyncManager.class);
    var exchange = mock(ServerHttpExchange.class);
    given(exchange.asHttpOutputMessage()).willReturn(output);
    given(exchange.asyncManager()).willReturn(manager);
    willThrow(failure).given(output).flush();
    var response = (StreamingServerResponse) ServerResponse.ok().stream(stream -> {
      stream.write(new Person("No matching converter", 0));
      stream.complete();
    });

    response.writeToInternal(exchange, Collections::emptyList);

    var result = ArgumentCaptor.forClass(DeferredResult.class);
    then(manager).should().startDeferredResultProcessing(result.capture());
    assertThat(result.getValue().getResult()).isSameAs(failure);
  }

  record Person(String name, int age) {

  }

}
