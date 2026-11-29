/*
 * Copyright 2002-2021 the original author or authors.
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

package infra.web.mock;

import org.jspecify.annotations.Nullable;

import java.util.function.Consumer;

import infra.util.Assert;
import infra.web.async.WebAsyncRequest;
import infra.web.async.WebAsyncManager;

/**
 * Connects {@link WebAsyncRequest} callbacks to the lifecycle of a mock
 * request. Enable async support on the {@link MockRequest} before starting
 * processing.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0
 */
@SuppressWarnings("NullAway")
public class StandardMockWebAsyncRequest extends WebAsyncRequest {

  @Nullable
  private volatile MockAsyncContext asyncContext;

  private final MockServerHttpExchange request;

  private final MockRequest mockRequest;

  private final MockResponse mockResponse;

  public StandardMockWebAsyncRequest(MockServerHttpExchange context) {
    this.request = context;
    this.mockRequest = context.getRequest();
    this.mockResponse = context.getResponse();
  }

  /**
   * Create a new instance for the given request/response pair.
   *
   * @param request current HTTP request
   * @param response current HTTP response
   */
  public StandardMockWebAsyncRequest(MockRequest request, MockResponse response) {
    this.request = new MockServerHttpExchange(null, request, response);
    this.mockRequest = request;
    this.mockResponse = response;
  }

  @Override
  public boolean isAsyncStarted() {
    return !isAsyncComplete() && this.asyncContext != null && this.mockRequest.isAsyncStarted();
  }

  @Override
  public synchronized void startAsync() {
    Assert.state(mockRequest.isAsyncSupported(), "Async support must be enabled on the mock request");
    Assert.state(!isAsyncComplete(), "Async processing has already completed");

    if (isAsyncStarted()) {
      return;
    }
    MockAsyncContext context = mockRequest.startAsync(mockResponse);
    context.addTimeoutHandler(this::handleTimeout);
    context.addErrorHandler(this::handleError);
    context.addCompletionHandler(this::handleCompletion);
    if (timeout != null) {
      context.setTimeout(this.timeout.toMillis());
    }
    this.asyncContext = context;
  }

  @Override
  public void dispatch(@Nullable Object concurrentResult) {
    if (isAsyncComplete()) {
      return;
    }
    MockAsyncContext context = this.asyncContext;
    Assert.notNull(context, "Cannot dispatch before starting asynchronous processing");

    context.dispatchResult(() -> {
      this.mockRequest.setAttribute(WebAsyncManager.WEB_ASYNC_REQUEST_ATTRIBUTE, this.request);
      this.mockRequest.setAttribute(WebAsyncManager.WEB_ASYNC_RESULT_ATTRIBUTE, concurrentResult);
    });
  }

  private void handleError(Throwable throwable) {
    for (Consumer<Throwable> exceptionHandler : exceptionHandlers) {
      exceptionHandler.accept(throwable);
    }
  }

  private void handleTimeout() {
    dispatchEvent(timeoutHandlers);
  }

  private void handleCompletion() {
    if (asyncCompleted.compareAndSet(false, true)) {
      dispatchEvent(completionHandlers);
    }
  }

}
