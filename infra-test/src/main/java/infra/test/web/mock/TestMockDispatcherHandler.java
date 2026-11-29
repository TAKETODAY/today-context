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

package infra.test.web.mock;

import org.jspecify.annotations.Nullable;

import java.io.Serial;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;

import infra.context.ApplicationContext;
import infra.web.ServerHttpExchange;
import infra.web.HttpExchangeHolder;
import infra.web.ReturnValueHandler;
import infra.web.async.CallableProcessingInterceptor;
import infra.web.async.DeferredResult;
import infra.web.async.DeferredResultProcessingInterceptor;
import infra.web.handler.HandlerExecutionChain;
import infra.web.mock.MockAsyncContext;
import infra.web.mock.MockDispatcherHandler;
import infra.web.mock.MockServerHttpExchange;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.mock.MockUtils;
import infra.web.mock.api.MockException;
import infra.web.view.ModelAndView;
import infra.web.view.ViewRef;
import infra.web.view.ViewReturnValueHandler;

/**
 * A subclass of {@code DispatcherHandler} that saves the result in an
 * {@link MvcResult}. The {@code MvcResult} instance is expected to be available
 * as the request attribute {@link DefaultMvcResult#MVC_RESULT_ATTRIBUTE}.
 *
 * @author Rossen Stoyanchev
 * @author Rob Winch
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0
 */
public final class TestMockDispatcherHandler extends MockDispatcherHandler {

  @Serial
  private static final long serialVersionUID = 1L;

  private static final String KEY = TestMockDispatcherHandler.class.getName() + ".interceptor";

  /**
   * Create a new instance with the given web application context.
   */
  public TestMockDispatcherHandler(ApplicationContext context) {
    super(context);
  }

  @Override
  public void service(MockRequest request, MockResponse response) throws MockException {
    ServerHttpExchange context = HttpExchangeHolder.required();
    MockRequest mockRequest = MockUtils.getMockRequest(context);
    MockResponse mockResponse = MockUtils.getMockResponse(context);

    if (request != mockRequest && response != mockResponse) {
      context = new MockServerHttpExchange(
              getApplicationContext(), request, response, this);
      HttpExchangeHolder.set(context);
    }

    registerAsyncResultInterceptors(context);

    super.service(request, response);

    MockAsyncContext asyncContext = request.getAsyncContext();
    if (asyncContext != null) {
      CountDownLatch dispatchLatch = new CountDownLatch(1);
      asyncContext.addDispatchHandler(dispatchLatch::countDown);

      getMvcResult(context).setAsyncDispatchLatch(dispatchLatch);
    }

  }

  private void registerAsyncResultInterceptors(ServerHttpExchange context) {
    var interceptor = new MvcResultProcessingInterceptor();
    context.asyncManager().registerCallableInterceptor(KEY, interceptor);
    context.asyncManager().registerDeferredResultInterceptor(KEY, interceptor);
  }

  private DefaultMvcResult getMvcResult(ServerHttpExchange request) {
    return DefaultMvcResult.forContext(request);
  }

  @Nullable
  @Override
  public Object lookupHandler(ServerHttpExchange context) throws Exception {
    Object handler = super.lookupHandler(context);
    if (handler instanceof HandlerExecutionChain chain) {
      DefaultMvcResult mvcResult = getMvcResult(context);
      mvcResult.setHandler(chain.getRawHandler());
      mvcResult.setInterceptors(chain.getInterceptors());
    }
    return handler;
  }

  @Nullable
  @Override
  protected Object processHandlerException(ServerHttpExchange exchange, @Nullable Object handler, Throwable ex) throws Exception {
    Object mav = super.processHandlerException(exchange, handler, ex);

    // We got this far, exception was processed..
    DefaultMvcResult mvcResult = getMvcResult(exchange);
    mvcResult.setResolvedException(ex);

    if (mav instanceof ModelAndView modelAndView) {
      mvcResult.setModelAndView(modelAndView);
    }
    return mav;
  }

  @Override
  protected @Nullable Object handleUnresolvedException(ServerHttpExchange request, Throwable unresolved, @Nullable Object handler) throws Exception {
    getMvcResult(request).setUnresolvedException(unresolved);
    return super.handleUnresolvedException(request, unresolved, handler);
  }

  @Override
  protected void handleReturnValue(ReturnValueHandler selected, ServerHttpExchange request, @Nullable Object handler, @Nullable Object returnValue) throws Exception {
    if (selected instanceof ViewReturnValueHandler) {
      if (returnValue instanceof ModelAndView mv) {
        request.setAttribute(MvcResult.MODEL_AND_VIEW_ATTRIBUTE, mv);
      }
      else if (returnValue instanceof String viewName) {
        request.setAttribute(MvcResult.VIEW_NAME_ATTRIBUTE, viewName);
      }
      else if (returnValue instanceof ViewRef viewRef) {
        String viewName = viewRef.getViewName();
        request.setAttribute(MvcResult.VIEW_NAME_ATTRIBUTE, viewName);
      }
    }
    super.handleReturnValue(selected, request, handler, returnValue);
  }

  class MvcResultProcessingInterceptor
          implements CallableProcessingInterceptor, DeferredResultProcessingInterceptor {

    @Override
    public <T> void postProcess(ServerHttpExchange context, Callable<T> task, Object value) {
      // We got the result, must also wait for the dispatch
      getMvcResult(context).setAsyncResult(value);
    }

    @Override
    public <T> void postProcess(ServerHttpExchange context, DeferredResult<T> result, Object value) {
      getMvcResult(context).setAsyncResult(value);
    }

  }

}
