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

package infra.http.reactive.server;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Subscriber;
import org.reactivestreams.Subscription;

import java.io.IOException;
import java.net.URISyntaxException;
import java.util.concurrent.atomic.AtomicBoolean;

import infra.core.io.buffer.DataBufferFactory;
import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.http.HttpLogging;
import infra.http.HttpMethod;
import infra.util.Assert;
import infra.logging.Logger;
import infra.web.mock.MockAsyncContext;
import infra.web.mock.api.MockDispatchType;
import infra.web.mock.api.MockException;
import infra.web.mock.api.MockHandler;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;

/**
 * Adapt {@link HttpHandler}
 *
 * @author Arjen Poutsma
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0
 */
public class MockHttpHandlerAdapter implements MockHandler {
  private static final Logger logger = HttpLogging.forLogName(MockHttpHandlerAdapter.class);

  private static final int DEFAULT_BUFFER_SIZE = 8192;
  private static final String WRITE_ERROR_ATTRIBUTE_NAME = MockHttpHandlerAdapter.class.getName() + ".ERROR";

  private final HttpHandler httpHandler;
  private int bufferSize = DEFAULT_BUFFER_SIZE;
  private DataBufferFactory dataBufferFactory = DefaultDataBufferFactory.sharedInstance;

  public MockHttpHandlerAdapter(HttpHandler httpHandler) {
    Assert.notNull(httpHandler, "HttpHandler is required");
    this.httpHandler = httpHandler;
  }

  /**
   * Set the size of the input buffer used for reading in bytes.
   * <p>By default this is set to 8192.
   */
  public void setBufferSize(int bufferSize) {
    Assert.isTrue(bufferSize > 0, "Buffer size must be larger than zero");
    this.bufferSize = bufferSize;
  }

  /**
   * Return the configured input buffer size.
   */
  public int getBufferSize() {
    return this.bufferSize;
  }

  public void setDataBufferFactory(DataBufferFactory dataBufferFactory) {
    Assert.notNull(dataBufferFactory, "DataBufferFactory is required");
    this.dataBufferFactory = dataBufferFactory;
  }

  public DataBufferFactory getDataBufferFactory() {
    return this.dataBufferFactory;
  }

  @Override
  public void service(MockRequest request, MockResponse response) throws MockException, IOException {
    // Check for existing error attribute first
    if (request.getDispatchType() == MockDispatchType.ASYNC_RESUME) {
      Throwable ex = (Throwable) request.getAttribute(WRITE_ERROR_ATTRIBUTE_NAME);
      throw new MockException("Failed to create response content", ex);
    }

    MockAsyncContext asyncContext = request.startAsync(response);
    asyncContext.setTimeout(-1);

    MockServerHttpRequest httpRequest;
    String logPrefix;
    try {
      httpRequest = createRequest(request, asyncContext);
      logPrefix = httpRequest.getLogPrefix();
    }
    catch (URISyntaxException ex) {
      if (logger.isDebugEnabled()) {
        logger.debug("Failed to get request  URL: {}", ex.getMessage());
      }
      response.setStatus(400);
      asyncContext.complete();
      return;
    }

    MockServerHttpResponse mockResponse = createResponse(response, asyncContext, httpRequest);
    ServerHttpResponse httpResponse = mockResponse;
    if (httpRequest.getMethod() == HttpMethod.HEAD) {
      httpResponse = new HttpHeadResponse(httpResponse);
    }

    HandlerResultSubscriber subscriber = new HandlerResultSubscriber(asyncContext, logPrefix);

    asyncContext.addTimeoutHandler(() -> asyncContext.signalError(new IllegalStateException("Async operation timeout")));
    asyncContext.addErrorHandler(httpRequest::failBody);
    asyncContext.addErrorHandler(mockResponse::failBody);
    asyncContext.addErrorHandler(failure -> subscriber.cancelAndComplete());
    asyncContext.addCompletionHandler(httpRequest::completeBody);
    asyncContext.addCompletionHandler(mockResponse::completeBody);
    asyncContext.addCompletionHandler(subscriber::cancelIfPending);

    this.httpHandler.handle(httpRequest, httpResponse).subscribe(subscriber);
  }

  protected MockServerHttpRequest createRequest(MockRequest request, MockAsyncContext context)
          throws IOException, URISyntaxException {

    return new MockServerHttpRequest(
            request, "", getDataBufferFactory(), getBufferSize());
  }

  protected MockServerHttpResponse createResponse(
          MockResponse response,
          MockAsyncContext context, MockServerHttpRequest request) throws IOException {

    return new MockServerHttpResponse(response, getDataBufferFactory(), getBufferSize(), request);
  }

  private static class HandlerResultSubscriber implements Subscriber<Void> {

    private final String logPrefix;
    private final MockAsyncContext asyncContext;
    private final AtomicBoolean completionFlag = new AtomicBoolean();

    @Nullable
    private volatile Subscription subscription;

    public HandlerResultSubscriber(MockAsyncContext asyncContext, String logPrefix) {
      this.logPrefix = logPrefix;
      this.asyncContext = asyncContext;
    }

    @Override
    public void onSubscribe(Subscription subscription) {
      this.subscription = subscription;
      if (this.completionFlag.get() || !isCurrentAsyncRequest()) {
        subscription.cancel();
      }
      else {
        subscription.request(Long.MAX_VALUE);
      }
    }

    @Override
    public void onNext(Void aVoid) {
      // no-op
    }

    @Override
    public void onError(Throwable ex) {
      if (logger.isTraceEnabled()) {
        logger.trace("{}onError: {}", this.logPrefix, ex.toString());
      }
      if (tryComplete()) {
        MockResponse response = this.asyncContext.getResponse();
        Assert.state(response != null, "Async response is required");
        if (response.isCommitted()) {
          logger.trace("{}Request further mock dispatch to report the error", this.logPrefix);
          this.asyncContext.getRequest().setAttribute(WRITE_ERROR_ATTRIBUTE_NAME, ex);
          this.asyncContext.dispatch();
        }
        else {
          try {
            logger.trace("{}Setting MockResponse status to 500 Server Error", this.logPrefix);
            response.resetBuffer();
            response.setStatus(500);
          }
          finally {
            this.asyncContext.complete();
          }
        }
      }
    }

    @Override
    public void onComplete() {
      if (logger.isTraceEnabled()) {
        logger.trace("{}onComplete", this.logPrefix);
      }
      if (tryComplete()) {
        this.asyncContext.complete();
      }
    }

    void cancelAndComplete() {
      if (tryComplete()) {
        try {
          cancelSubscription();
        }
        finally {
          this.asyncContext.complete();
        }
      }
    }

    void cancelIfPending() {
      if (this.completionFlag.compareAndSet(false, true)) {
        cancelSubscription();
      }
    }

    private void cancelSubscription() {
      Subscription s = this.subscription;
      if (s != null) {
        s.cancel();
      }
    }

    private boolean tryComplete() {
      return isCurrentAsyncRequest() && this.completionFlag.compareAndSet(false, true);
    }

    private boolean isCurrentAsyncRequest() {
      MockRequest request = this.asyncContext.getRequest();
      return request.getAsyncContext() == this.asyncContext && request.isAsyncStarted();
    }
  }

}
