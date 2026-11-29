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

package infra.web.mock;

import java.io.Serial;
import java.io.Serializable;

import infra.context.ApplicationContext;
import infra.util.Assert;
import infra.web.DispatcherHandler;
import infra.web.HttpExchangeHolder;
import infra.web.ServerHttpExchange;
import infra.web.async.WebAsyncManager;
import infra.web.mock.api.MockException;
import infra.web.mock.api.MockHandler;

/**
 * Central dispatcher for HTTP request handlers/controllers in Mock
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 2.0 2018-06-25 19:47:14
 */
@SuppressWarnings("NullAway")
public class MockDispatcherHandler extends DispatcherHandler implements MockHandler, Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  public MockDispatcherHandler(ApplicationContext context) {
    super(context);
  }

  @Override
  public void service(MockRequest request, MockResponse response) throws MockException {
    ServerHttpExchange context = HttpExchangeHolder.current();

    boolean reset = false;
    if (context == null) {
      context = new MockServerHttpExchange(getApplicationContext(),
              request, response, this);
      HttpExchangeHolder.set(context);
      reset = true;
    }

    try {
      handleRequest(context);
    }
    catch (final Throwable e) {
      throw new MockException("Handler processing failed: " + e, e);
    }
    finally {
      if (reset) {
        HttpExchangeHolder.cleanup();
      }
    }
  }

  /**
   * Handle a ready concurrent result on the original exchange without running
   * the request filters or resolving a new handler.
   *
   * @param exchange the exchange used to start asynchronous processing
   * @throws IllegalStateException if no result is ready or processing has already resumed
   * @throws MockException if processing the result fails
   */
  public void dispatchConcurrentResult(ServerHttpExchange exchange) throws MockException {
    MockAsyncContext context = MockUtils.getMockRequest(exchange).getAsyncContext();
    Assert.state(context != null, "The request did not start async processing");
    context.beginResume();

    ServerHttpExchange previous = HttpExchangeHolder.current();
    HttpExchangeHolder.set(exchange);
    Throwable failure = null;
    try {
      Object handler = WebAsyncManager.findHttpRequestHandler(exchange);
      handleConcurrentResult(exchange, handler, context.getConcurrentResult().getNow());
    }
    catch (Throwable ex) {
      failure = ex;
      throw new MockException("Async processing failed: " + ex, ex);
    }
    finally {
      try {
        context.finishResume();
      }
      catch (RuntimeException | Error completionFailure) {
        if (failure == null) {
          throw completionFailure;
        }
        if (failure != completionFailure) {
          failure.addSuppressed(completionFailure);
        }
      }
      finally {
        HttpExchangeHolder.set(previous);
      }
    }
  }

}
