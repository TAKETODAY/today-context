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

package infra.web.context.async;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.concurrent.Callable;

import infra.core.task.AsyncTaskExecutor;
import infra.web.mock.MockServerHttpExchange;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.ServerHttpExchange;
import infra.web.async.CallableProcessingInterceptor;
import infra.web.async.DeferredResult;
import infra.web.async.DeferredResultProcessingInterceptor;
import infra.web.async.WebAsyncManager;
import infra.web.async.WebAsyncTask;
import infra.web.mock.StandardMockWebAsyncRequest;

import static infra.web.async.CallableProcessingInterceptor.RESULT_NONE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * {@link WebAsyncManager} tests where container-triggered error/completion
 * events are simulated.
 *
 * @author Violeta Georgieva
 * @since 4.0
 */
public class WebAsyncManagerErrorTests {

  private WebAsyncManager asyncManager;

  private StandardMockWebAsyncRequest asyncRequest;

  private MockRequest mockRequest;

  private MockResponse mockResponse;

  private MockServerHttpExchange request;

  @BeforeEach
  public void setup() {
    this.mockRequest = new MockRequest("GET", "/test");
    this.mockRequest.setAsyncSupported(true);
    this.mockResponse = new MockResponse();

    AsyncTaskExecutor executor = mock(AsyncTaskExecutor.class);
    request = new MockServerHttpExchange(null, mockRequest, mockResponse);

    this.asyncRequest = (StandardMockWebAsyncRequest) request.asyncRequest();
    this.asyncManager = request.asyncManager();
    this.asyncManager.setTaskExecutor(executor);
    this.request.setAsyncRequest(this.asyncRequest);

  }

  @Test
  public void startCallableProcessingErrorAndComplete() throws Exception {
    StubCallable callable = new StubCallable();

    CallableProcessingInterceptor interceptor = mock(CallableProcessingInterceptor.class);
    Exception e = new Exception();
    given(interceptor.handleError(this.request, callable, e)).willReturn(RESULT_NONE);

    this.asyncManager.registerCallableInterceptor("interceptor", interceptor);
    this.asyncManager.startCallableProcessing(callable);

    this.mockRequest.getAsyncContext().signalError(e);
    this.mockRequest.getAsyncContext().complete();

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(e);

    verify(interceptor).beforeConcurrentHandling(this.request, callable);
    verify(interceptor).afterCompletion(this.request, callable);
  }

  @Test
  public void startCallableProcessingErrorAndResumeThroughCallback() throws Exception {

    StubCallable callable = new StubCallable();
    WebAsyncTask<Object> webAsyncTask = new WebAsyncTask<>(callable);
    webAsyncTask.onError(() -> 7);

    this.asyncManager.startCallableProcessing(webAsyncTask);

    Exception e = new Exception();
    this.mockRequest.getAsyncContext().signalError(e);

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(7);
    assertThat(this.mockRequest.getAsyncContext().getConcurrentResult().isSuccess()).isTrue();
  }

  @Test
  public void startCallableProcessingErrorAndResumeThroughInterceptor() throws Exception {

    StubCallable callable = new StubCallable();

    CallableProcessingInterceptor interceptor = mock(CallableProcessingInterceptor.class);
    Exception e = new Exception();
    given(interceptor.handleError(this.request, callable, e)).willReturn(22);

    this.asyncManager.registerCallableInterceptor("errorInterceptor", interceptor);
    this.asyncManager.startCallableProcessing(callable);

    this.mockRequest.getAsyncContext().signalError(e);

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(22);
    assertThat(this.mockRequest.getAsyncContext().getConcurrentResult().isSuccess()).isTrue();

    verify(interceptor).beforeConcurrentHandling(this.request, callable);
  }

  @Test
  public void startCallableProcessingAfterException() throws Exception {

    StubCallable callable = new StubCallable();
    Exception exception = new Exception();

    CallableProcessingInterceptor interceptor = mock(CallableProcessingInterceptor.class);
    Exception e = new Exception();
    given(interceptor.handleError(this.request, callable, e)).willThrow(exception);

    this.asyncManager.registerCallableInterceptor("errorInterceptor", interceptor);
    this.asyncManager.startCallableProcessing(callable);

    this.mockRequest.getAsyncContext().signalError(e);

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(exception);
    assertThat(this.mockRequest.getAsyncContext().getConcurrentResult().isSuccess()).isTrue();

    verify(interceptor).beforeConcurrentHandling(this.request, callable);
  }

  @Test
  public void startDeferredResultProcessingErrorAndComplete() throws Exception {

    DeferredResult<Integer> deferredResult = new DeferredResult<>();

    DeferredResultProcessingInterceptor interceptor = mock(DeferredResultProcessingInterceptor.class);
    Exception e = new Exception();
    given(interceptor.handleError(this.request, deferredResult, e)).willReturn(true);

    this.asyncManager.registerDeferredResultInterceptor("interceptor", interceptor);
    this.asyncManager.startDeferredResultProcessing(deferredResult);

    this.mockRequest.getAsyncContext().signalError(e);
    this.mockRequest.getAsyncContext().complete();

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(e);

    verify(interceptor).beforeConcurrentHandling(this.request, deferredResult);
    verify(interceptor).preProcess(this.request, deferredResult);
    verify(interceptor).afterCompletion(this.request, deferredResult);
  }

  @Test
  public void startDeferredResultProcessingErrorAndResumeWithDefaultResult() throws Exception {

    Exception e = new Exception();
    DeferredResult<Throwable> deferredResult = new DeferredResult<>(null, e);
    this.asyncManager.startDeferredResultProcessing(deferredResult);

    this.mockRequest.getAsyncContext().signalError(e);

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(e);
    assertThat(this.mockRequest.getAsyncContext().getConcurrentResult().isSuccess()).isTrue();
  }

  @Test
  public void startDeferredResultProcessingErrorAndResumeThroughCallback() throws Exception {

    final DeferredResult<Throwable> deferredResult = new DeferredResult<>();
    deferredResult.onError(t -> deferredResult.setResult(t));

    this.asyncManager.startDeferredResultProcessing(deferredResult);

    Exception e = new Exception();
    this.mockRequest.getAsyncContext().signalError(e);

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(e);
    assertThat(this.mockRequest.getAsyncContext().getConcurrentResult().isSuccess()).isTrue();
  }

  @Test
  public void startDeferredResultProcessingErrorAndResumeThroughInterceptor() throws Exception {

    DeferredResult<Integer> deferredResult = new DeferredResult<>();

    DeferredResultProcessingInterceptor interceptor = new DeferredResultProcessingInterceptor() {
      @Override
      public <T> boolean handleError(ServerHttpExchange request, DeferredResult<T> result, Throwable t)
              throws Exception {
        result.setErrorResult(t);
        return true;
      }
    };

    this.asyncManager.registerDeferredResultInterceptor("interceptor", interceptor);
    this.asyncManager.startDeferredResultProcessing(deferredResult);

    Exception e = new Exception();
    this.mockRequest.getAsyncContext().signalError(e);

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(e);
    assertThat(this.mockRequest.getAsyncContext().getConcurrentResult().isSuccess()).isTrue();
  }

  @Test
  public void startDeferredResultProcessingAfterException() throws Exception {

    DeferredResult<Integer> deferredResult = new DeferredResult<>();
    final Exception exception = new Exception();

    DeferredResultProcessingInterceptor interceptor = new DeferredResultProcessingInterceptor() {
      @Override
      public <T> boolean handleError(
              ServerHttpExchange request, DeferredResult<T> deferredResult, Throwable t) throws Exception {
        throw exception;
      }
    };

    this.asyncManager.registerDeferredResultInterceptor("interceptor", interceptor);
    this.asyncManager.startDeferredResultProcessing(deferredResult);

    Exception e = new Exception();
    this.mockRequest.getAsyncContext().signalError(e);

    assertThat(this.asyncManager.hasConcurrentResult()).isTrue();
    assertThat(this.asyncManager.getConcurrentResult()).isEqualTo(e);
    assertThat(this.mockRequest.getAsyncContext().getConcurrentResult().isSuccess()).isTrue();
  }

  private final class StubCallable implements Callable<Object> {
    @Override
    public Object call() throws Exception {
      return 21;
    }
  }

}
