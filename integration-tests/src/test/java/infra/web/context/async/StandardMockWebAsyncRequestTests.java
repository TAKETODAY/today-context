/*
 * Copyright 2002-2019 the original author or authors.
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

package infra.web.context.async;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.function.Consumer;

import infra.web.async.WebAsyncManager;
import infra.web.mock.MockAsyncContext;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.mock.StandardMockWebAsyncRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0 2022/10/21 19:01
 */
class StandardMockWebAsyncRequestTests {

  private StandardMockWebAsyncRequest asyncRequest;

  private MockRequest request;

  private MockResponse response;

  @BeforeEach
  public void setup() {
    this.request = new MockRequest();
    this.request.setAsyncSupported(true);
    this.response = new MockResponse();
    this.asyncRequest = new StandardMockWebAsyncRequest(this.request, this.response);
    this.asyncRequest.setTimeout(Duration.ofSeconds(44));
  }

  @Test
  public void isAsyncStarted() throws Exception {
    assertThat(this.asyncRequest.isAsyncStarted()).isFalse();
    this.asyncRequest.startAsync();
    assertThat(this.asyncRequest.isAsyncStarted()).isTrue();
  }

  @Test
  public void startAsync() throws Exception {
    this.asyncRequest.startAsync();

    MockAsyncContext context = this.request.getAsyncContext();
    assertThat(context).isNotNull();
    assertThat(context.getTimeout()).as("Timeout value not set").isEqualTo((44 * 1000));
    assertThat(context.getRequest()).isSameAs(this.request);
    assertThat(context.getResponse()).isSameAs(this.response);
  }

  @Test
  public void startAsyncMultipleTimes() throws Exception {
    Runnable timeoutHandler = mock(Runnable.class);
    this.asyncRequest.addTimeoutHandler(timeoutHandler);
    this.asyncRequest.startAsync();
    MockAsyncContext context = this.request.getAsyncContext();
    this.asyncRequest.startAsync();
    this.asyncRequest.startAsync();
    this.asyncRequest.startAsync();  // idempotent

    assertThat(context).isNotNull();
    assertThat(this.request.getAsyncContext()).isSameAs(context);
    context.signalTimeout();
    verify(timeoutHandler).run();
    verifyNoMoreInteractions(timeoutHandler);
  }

  @Test
  public void startAsyncNotSupported() throws Exception {
    this.request.setAsyncSupported(false);
    assertThatIllegalStateException().isThrownBy(
                    this.asyncRequest::startAsync)
            .withMessageContaining("Async support must be enabled");
  }

  @Test
  public void startAsyncAfterCompleted() throws Exception {
    this.asyncRequest.startAsync();
    this.request.getAsyncContext().complete();
    assertThatIllegalStateException().isThrownBy(
                    this.asyncRequest::startAsync)
            .withMessage("Async processing has already completed");
  }

  @Test
  public void onTimeoutDefaultBehavior() throws Exception {
    this.asyncRequest.startAsync();
    this.request.getAsyncContext().signalTimeout();
    assertThat(this.response.getStatus()).isEqualTo(200);
  }

  @Test
  public void onTimeoutHandler() throws Exception {
    Runnable timeoutHandler = mock(Runnable.class);
    this.asyncRequest.addTimeoutHandler(timeoutHandler);
    this.asyncRequest.startAsync();
    this.request.getAsyncContext().signalTimeout();
    verify(timeoutHandler).run();
  }

  @SuppressWarnings("unchecked")
  @Test
  public void onErrorHandler() throws Exception {
    Consumer<Throwable> errorHandler = mock(Consumer.class);
    this.asyncRequest.addErrorHandler(errorHandler);
    Exception e = new Exception();
    this.asyncRequest.startAsync();
    this.request.getAsyncContext().signalError(e);
    verify(errorHandler).accept(e);
  }

  @Test
  public void setTimeoutDuringConcurrentHandling() {
    this.asyncRequest.startAsync();
    assertThatIllegalStateException().isThrownBy(() ->
            this.asyncRequest.setTimeout(Duration.ofMillis(25)));
  }

  @Test
  public void onCompletionHandler() throws Exception {
    Runnable handler = mock(Runnable.class);
    this.asyncRequest.addCompletionHandler(handler);

    this.asyncRequest.startAsync();
    this.request.getAsyncContext().complete();

    verify(handler).run();
    assertThat(this.asyncRequest.isAsyncComplete()).isTrue();
    assertThat(this.request.isAsyncStarted()).isFalse();
  }

  @SuppressWarnings("unchecked")
  @Test
  public void onErrorHandlerReceivesFailure() throws Exception {
    Consumer<Throwable> handler = mock(Consumer.class);
    this.asyncRequest.addErrorHandler(handler);

    this.asyncRequest.startAsync();
    Exception e = new Exception();
    this.request.getAsyncContext().signalError(e);

    verify(handler).accept(e);
  }

  @Test
  public void onCompletionHandlerRunsOnlyOnce() throws Exception {
    Runnable handler = mock(Runnable.class);
    this.asyncRequest.addCompletionHandler(handler);

    this.asyncRequest.startAsync();
    this.request.getAsyncContext().complete();
    this.request.getAsyncContext().complete();

    verify(handler).run();
    verifyNoMoreInteractions(handler);
    assertThat(this.asyncRequest.isAsyncComplete()).isTrue();
  }

  @Test
  void dispatchPreservesFirstResult() {
    this.request.setRequestURI("/test");
    this.asyncRequest.startAsync();

    this.asyncRequest.dispatch("first");
    this.asyncRequest.dispatch("second");
    this.request.getAsyncContext().complete();
    this.asyncRequest.dispatch("late");

    assertThat(this.request.getAsyncContext().getDispatchedPath()).isEqualTo("/test");
    assertThat(this.request.getAttribute(WebAsyncManager.WEB_ASYNC_RESULT_ATTRIBUTE)).isEqualTo("first");
  }
}
