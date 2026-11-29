/*
 * Copyright 2017 - 2026 the TODAY authors.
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

package infra.http.reactive.server;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;

import infra.web.mock.DelegatingMockInputStream;
import infra.web.mock.DelegatingMockOutputStream;
import infra.web.mock.MockAsyncContext;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.mock.api.MockDispatchType;
import infra.web.mock.api.MockException;
import infra.web.mock.api.MockInputStream;
import infra.web.mock.api.MockOutputStream;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class MockHttpHandlerAdapterTests {

  @Test
  void echoesBodyUsingDefaultMockStreams() throws Exception {
    MockRequest request = newRequest();
    byte[] body = "request body".getBytes(StandardCharsets.UTF_8);
    request.setContent(body);
    MockResponse response = new MockResponse();

    echoAdapter().service(request, response);

    assertThat(response.getContentAsByteArray()).containsExactly(body);
    assertThat(request.isAsyncStarted()).isFalse();
  }

  @Test
  void waitsForInputReadinessSignal() throws Exception {
    byte[] body = "input".getBytes(StandardCharsets.UTF_8);
    var input = new ControlledInputStream(body);
    MockRequest request = requestWithInput(input);
    MockResponse response = new MockResponse();

    echoAdapter().service(request, response);

    assertThat(request.isAsyncStarted()).isTrue();
    assertThat(response.getContentAsByteArray()).isEmpty();

    input.makeReadable();

    assertThat(response.getContentAsByteArray()).containsExactly(body);
    assertThat(request.isAsyncStarted()).isFalse();
  }

  @Test
  void deliversInputFailureToReactiveHandler() throws Exception {
    var input = new ControlledInputStream(new byte[0]);
    MockRequest request = requestWithInput(input);
    MockResponse response = new MockResponse();
    var observed = new AtomicReference<Throwable>();
    var adapter = new MockHttpHandlerAdapter((req, res) ->
            res.writeWith(req.getBody().doOnError(observed::set)));

    adapter.service(request, response);
    IOException failure = new IOException("Mock input failure");
    input.fail(failure);

    assertThat(observed.get()).isSameAs(failure);
    assertThat(response.getStatus()).isEqualTo(500);
    assertThat(request.isAsyncStarted()).isFalse();
  }

  @Test
  void waitsForOutputReadinessSignal() throws Exception {
    MockRequest request = newRequest();
    byte[] body = "output".getBytes(StandardCharsets.UTF_8);
    var target = new ByteArrayOutputStream();
    var output = new ControlledOutputStream(target);
    MockResponse response = new MockResponse() {
      @Override
      public MockOutputStream getOutputStream() {
        return output;
      }
    };
    var adapter = new MockHttpHandlerAdapter((req, res) ->
            res.writeWith(Mono.just(res.bufferFactory().wrap(body))));

    adapter.service(request, response);

    assertThat(request.isAsyncStarted()).isTrue();
    assertThat(target.toByteArray()).isEmpty();

    output.makeWritable();

    assertThat(target.toByteArray()).containsExactly(body);
    assertThat(request.isAsyncStarted()).isFalse();
  }

  @Test
  void timeoutCancelsPendingHandler() throws Exception {
    MockRequest request = newRequest();
    Runnable cancellation = mock(Runnable.class);
    var adapter = new MockHttpHandlerAdapter((req, res) -> Mono.<Void>never().doOnCancel(cancellation));
    adapter.service(request, new MockResponse());

    MockAsyncContext context = request.getAsyncContext();
    assertThat(request.isAsyncStarted()).isTrue();
    context.signalTimeout();
    context.complete();

    assertThat(request.isAsyncStarted()).isFalse();
    verify(cancellation).run();
    verifyNoMoreInteractions(cancellation);
  }

  @Test
  void failureAfterResponseCommitRequestsAnotherDispatch() throws Exception {
    MockRequest request = newRequest();
    MockResponse response = new MockResponse();
    response.setCommitted(true);
    IOException failure = new IOException("Mock response failure");
    var adapter = new MockHttpHandlerAdapter((req, res) -> Mono.error(failure));

    adapter.service(request, response);

    assertThat(request.getAsyncContext().getConcurrentResult().getNow()).isSameAs(failure);
    request.setDispatchType(MockDispatchType.ASYNC_RESUME);
    assertThatExceptionOfType(MockException.class).isThrownBy(() -> adapter.service(request, response))
            .withCause(failure)
            .satisfies(ex -> assertThat(ex.getRootCause()).isSameAs(failure));
    assertThat(request.isAsyncStarted()).isFalse();
  }

  private static MockRequest newRequest() {
    MockRequest request = new MockRequest("POST", "/test");
    request.setAsyncSupported(true);
    return request;
  }

  private static MockRequest requestWithInput(MockInputStream input) {
    MockRequest request = new MockRequest("POST", "/test") {
      @Override
      public MockInputStream getInputStream() {
        return input;
      }
    };
    request.setAsyncSupported(true);
    return request;
  }

  private static MockHttpHandlerAdapter echoAdapter() {
    return new MockHttpHandlerAdapter((request, response) -> response.writeWith(request.getBody()));
  }

  private static final class ControlledInputStream extends DelegatingMockInputStream {

    private boolean ready;

    ControlledInputStream(byte[] body) {
      super(new ByteArrayInputStream(body));
    }

    @Override
    public boolean isReady() {
      return this.ready;
    }

    void makeReadable() {
      this.ready = true;
      signalReadable();
    }

    void fail(Throwable failure) {
      signalReadFailure(failure);
    }
  }

  private static final class ControlledOutputStream extends DelegatingMockOutputStream {

    private boolean ready;

    ControlledOutputStream(ByteArrayOutputStream target) {
      super(target);
    }

    @Override
    public boolean isReady() {
      return this.ready;
    }

    void makeWritable() {
      this.ready = true;
      signalWritable();
    }
  }

}
