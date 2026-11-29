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
import infra.web.DispatcherHandler;
import infra.web.ServerHttpExchange;
import infra.web.HttpExchangeHolder;
import infra.web.async.WebAsyncManager;
import infra.web.mock.api.MockDispatchType;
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
    if (request.getDispatchType() == MockDispatchType.ASYNC_RESUME) {
      // send async results
      Object concurrentResult = request.getAttribute(WebAsyncManager.WEB_ASYNC_RESULT_ATTRIBUTE);
      ServerHttpExchange context = (ServerHttpExchange) request.getAttribute(WebAsyncManager.WEB_ASYNC_REQUEST_ATTRIBUTE);
      Object httpRequestHandler = WebAsyncManager.findHttpRequestHandler(context);

      try {
        handleConcurrentResult(context, httpRequestHandler, concurrentResult);
      }
      catch (final Throwable e) {
        throw new MockException("Async processing failed: " + e, e);
      }
      return;
    }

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

}
