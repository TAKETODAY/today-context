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

package infra.mock.web;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import infra.web.mock.MockAsyncContext;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.mock.api.MockDispatchType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class MockAsyncContextTests {

  private final MockRequest request = new MockRequest("GET", "/test");

  @Test
  void startAsyncAssociatesLifecycleWithRequestAndResponse() {
    assertThat(this.request.getDispatchType()).isEqualTo(MockDispatchType.INITIAL);
    assertThat(this.request.getAsyncContext()).isNull();
    assertThatIllegalStateException().isThrownBy(this.request::startAsync);

    this.request.setAsyncSupported(true);
    MockResponse response = new MockResponse();
    MockAsyncContext context = this.request.startAsync(response);

    assertThat(this.request.getAsyncContext()).isSameAs(context);
    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(context.getRequest()).isSameAs(this.request);
    assertThat(context.getResponse()).isSameAs(response);
    assertThat(context.getTimeout()).isEqualTo(10_000L);
    context.setTimeout(-1);
    assertThat(context.getTimeout()).isEqualTo(-1);
  }

  @Test
  void dispatchNotifiesHandlersRegisteredBeforeAndAfterResult() {
    MockAsyncContext context = startAsync();
    List<String> paths = new ArrayList<>();
    context.addDispatchHandler(() -> paths.add(context.getDispatchedPath()));

    assertThat(paths).isEmpty();
    context.dispatch();
    context.addDispatchHandler(() -> paths.add(context.getDispatchedPath()));
    context.dispatch("/another-target");

    assertThat(context.getDispatchedPath()).isEqualTo("/test");
    assertThat(paths).containsExactly("/test", "/test");
    assertThat(this.request.isAsyncStarted()).isTrue();
  }

  @Test
  void dispatchWithoutRequestUriStillSignalsReadiness() {
    this.request.setRequestURI(null);
    MockAsyncContext context = startAsync();
    Runnable handler = mock(Runnable.class);
    context.addDispatchHandler(handler);

    context.dispatch();

    assertThat(context.getDispatchedPath()).isEmpty();
    verify(handler).run();
  }

  @Test
  void timeoutAndFailureCanBeSignaledBeforeCompletion() {
    MockAsyncContext context = startAsync();
    List<Object> events = new ArrayList<>();
    RuntimeException failure = new IllegalStateException("request failed");
    context.addTimeoutHandler(() -> events.add("timeout"));
    context.addErrorHandler(events::add);
    context.addCompletionHandler(() -> {
      assertThat(this.request.isAsyncStarted()).isFalse();
      events.add("complete");
    });

    context.signalTimeout();
    context.signalError(failure);
    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(events).containsExactly("timeout", failure);

    context.complete();
    context.signalTimeout();
    context.signalError(failure);
    context.complete();

    assertThat(events).containsExactly("timeout", failure, "complete");
  }

  @Test
  void completionWithoutDispatchDoesNotInvokeDispatchHandlers() {
    MockAsyncContext context = startAsync();
    Runnable handler = mock(Runnable.class);
    context.addDispatchHandler(handler);

    context.complete();
    context.dispatch();
    context.addDispatchHandler(handler);

    assertThat(context.getDispatchedPath()).isNull();
    verifyNoInteractions(handler);
    assertThatIllegalStateException().isThrownBy(() -> context.addCompletionHandler(handler));
  }

  @Test
  void completionNotifiesRemainingHandlersIfOneFails() {
    MockAsyncContext context = startAsync();
    RuntimeException first = new IllegalStateException("first callback failed");
    RuntimeException second = new IllegalArgumentException("second callback failed");
    Runnable last = mock(Runnable.class);
    context.addCompletionHandler(() -> { throw first; });
    context.addCompletionHandler(() -> { throw second; });
    context.addCompletionHandler(last);

    assertThatThrownBy(context::complete).isSameAs(first);
    assertThat(first.getSuppressed()).containsExactly(second);
    assertThat(this.request.isAsyncStarted()).isFalse();

    context.complete();
    verify(last).run();
    verifyNoMoreInteractions(last);
  }

  @Test
  void previousLifecycleCannotEndNewerProcessing() {
    MockAsyncContext first = startAsync();
    MockAsyncContext second = this.request.startAsync();

    first.complete();
    assertThat(this.request.getAsyncContext()).isSameAs(second);
    assertThat(this.request.isAsyncStarted()).isTrue();

    second.complete();
    assertThat(this.request.isAsyncStarted()).isFalse();
  }

  private MockAsyncContext startAsync() {
    this.request.setAsyncSupported(true);
    return this.request.startAsync();
  }

}
