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

import infra.core.Conventions;
import infra.ui.ModelMap;
import infra.util.Assert;
import infra.util.concurrent.Future;
import infra.web.BindingContext;
import infra.web.HandlerInterceptor;
import infra.web.ServerHttpExchange;
import infra.web.RedirectModel;
import infra.web.mock.MockAsyncContext;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.util.WebUtils;
import infra.web.view.ModelAndView;
import infra.web.view.View;

/**
 * A simple implementation of {@link MvcResult} with setters.
 *
 * @author Rossen Stoyanchev
 * @author Rob Winch
 * @since 1.0
 */
class DefaultMvcResult implements MvcResult {

  static final String MVC_RESULT_ATTRIBUTE = Conventions.getQualifiedAttributeName(
          MvcResult.class, "mvc-result");

  private final MockRequest mockRequest;

  private final MockResponse mockResponse;

  private ServerHttpExchange exchange;

  private @Nullable Object handler;

  private HandlerInterceptor @Nullable [] interceptors;

  private @Nullable ModelAndView modelAndView;

  private @Nullable Throwable resolvedException;

  private @Nullable Throwable unresolvedException;

  /**
   * Create a new instance with the given request and response.
   */
  public DefaultMvcResult(MockRequest request, MockResponse response, ServerHttpExchange exchange) {
    this.mockRequest = request;
    this.mockResponse = response;
    this.exchange = exchange;
    exchange.setAttribute(MVC_RESULT_ATTRIBUTE, this);
  }

  @Override
  public MockRequest getRequest() {
    return this.mockRequest;
  }

  @Override
  public MockResponse getResponse() {
    return this.mockResponse;
  }

  @Override
  public ServerHttpExchange getExchange() {
    return exchange;
  }

  public void setHandler(@Nullable Object handler) {
    this.handler = handler;
  }

  @Override
  @Nullable
  public Object getHandler() {
    return this.handler;
  }

  public void setInterceptors(HandlerInterceptor @Nullable ... interceptors) {
    this.interceptors = interceptors;
  }

  @Override
  public HandlerInterceptor @Nullable [] getInterceptors() {
    return this.interceptors;
  }

  public void setResolvedException(Throwable resolvedException) {
    this.resolvedException = resolvedException;
  }

  @Override
  @Nullable
  public Throwable getResolvedException() {
    return this.resolvedException;
  }

  public void setUnresolvedException(@Nullable Throwable unresolvedException) {
    this.unresolvedException = unresolvedException;
  }

  @Override
  public @Nullable Throwable getUnresolvedException() {
    return unresolvedException;
  }

  public void setModelAndView(@Nullable ModelAndView mav) {
    this.modelAndView = mav;
  }

  @Override
  public @Nullable ModelAndView getModelAndView() {
    if (modelAndView == null) {
      Object attribute = exchange.getAttribute(MODEL_AND_VIEW_ATTRIBUTE);
      if (attribute instanceof ModelAndView view) {
        this.modelAndView = view;
      }
      else if (BindingContext.has(exchange)) {
        BindingContext bindingContext = BindingContext.obtain(exchange);
        if (bindingContext.hasModelAndView()) {
          ModelAndView modelAndView = bindingContext.getModelAndView();
          setModelAndView(modelAndView);
        }
        else {
          ModelMap model = bindingContext.getModel();
          Object viewNameAttribute = exchange.getAttribute(VIEW_NAME_ATTRIBUTE);
          if (viewNameAttribute instanceof String viewName) {
            modelAndView = new ModelAndView(viewName, model);
          }
          else if (exchange.getAttribute(VIEW_ATTRIBUTE) instanceof View view) {
            modelAndView = new ModelAndView(view, model);
          }
          else {
            modelAndView = new ModelAndView();
            modelAndView.addAllObjects(model);
          }
        }
      }
    }
    return this.modelAndView;
  }

  @Override
  public RedirectModel getOutputRedirectModel() {
    RedirectModel model = WebUtils.getOutputRedirectModel(this.exchange);
    if (model == null) {
      model = new RedirectModel();
      exchange.setAttribute(RedirectModel.OUTPUT_ATTRIBUTE, model);
    }
    return model;
  }

  @Override
  public @Nullable Object getAsyncResult() {
    return getAsyncResult(-1);
  }

  @Override
  public @Nullable Object getAsyncResult(long timeToWait) {
    MockAsyncContext asyncContext = this.mockRequest.getAsyncContext();
    Assert.state(asyncContext != null, "The request did not start async processing");
    if (timeToWait == -1) {
      long requestTimeout = asyncContext.getTimeout();
      timeToWait = requestTimeout > 0 ? requestTimeout : Long.MAX_VALUE;
    }
    Future<@Nullable Object> result = asyncContext.getConcurrentResult();
    if (!awaitAsyncResult(result, timeToWait)) {
      throw new IllegalStateException("Async result for handler [" + this.handler + "]" +
              " was not set during the specified timeToWait=" + timeToWait);
    }
    if (!result.isSuccess()) {
      throw new IllegalStateException("Async result for handler [" + this.handler + "] was not set", result.getCause());
    }
    return result.getNow();
  }

  private static boolean awaitAsyncResult(Future<@Nullable Object> result, long timeout) {
    try {
      return result.await(timeout);
    }
    catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      return false;
    }
  }

  void setContext(ServerHttpExchange maybeNew) {
    this.exchange = maybeNew;
  }

  static DefaultMvcResult forContext(ServerHttpExchange request) {
    Object attribute = request.getAttribute(MVC_RESULT_ATTRIBUTE);
    if (attribute instanceof DefaultMvcResult mvcResult) {
      return mvcResult;
    }
    throw new IllegalStateException("No DefaultMvcResult");
  }

}
