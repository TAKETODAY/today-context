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

package infra.web.handler;

import org.jspecify.annotations.Nullable;

import java.util.List;

import infra.web.HandlerAdapter;
import infra.web.HandlerInterceptor;
import infra.web.HandlerMapping;
import infra.web.InterceptorChain;
import infra.web.ServerHttpExchange;

/**
 * Handler execution chain, consisting of handler object and any handler interceptors.
 * Returned by HandlerMapping's {@link HandlerMapping#getHandler} method.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see HandlerInterceptor
 * @since 1.0
 */
public class HandlerExecutionChain implements HandlerWrapper {

  private final Object handler;

  private final List<HandlerInterceptor> interceptors;

  /**
   * Create a new HandlerExecutionChain with an immutable empty interceptor list.
   *
   * @param handler the handler object to execute
   */
  public HandlerExecutionChain(Object handler) {
    this(handler, List.of());
  }

  /**
   * Create a new HandlerExecutionChain.
   * The supplied list is retained without copying. If mutable, it may be
   * configured before execution or between executions, but must not be
   * modified while any execution of this chain is in progress.
   *
   * @param handler the handler object to execute
   * @param interceptors the interceptors to apply in order before the handler executes
   */
  public HandlerExecutionChain(Object handler, List<HandlerInterceptor> interceptors) {
    this.handler = handler;
    this.interceptors = interceptors;
  }

  /**
   * Return the handler object to execute.
   */
  @Override
  public Object getRawHandler() {
    return this.handler;
  }

  /**
   * Execute the interceptors for this request and invoke the handler through the
   * given adapter if no interceptor short-circuits the chain.
   *
   * @param exchange the current HTTP exchange
   * @param handlerAdapter the adapter to use for this execution
   * @return the result returned by the handler or an interceptor
   * @throws Exception if an interceptor or the handler fails
   */
  public @Nullable Object execute(ServerHttpExchange exchange, HandlerAdapter handlerAdapter) throws Exception {
    if (interceptors.isEmpty()) {
      return handlerAdapter.handle(exchange, handler);
    }
    return new Chain(interceptors, handler, handlerAdapter).proceed(exchange);
  }

  /**
   * Return the interceptor list in execution order.
   *
   * <p>This method returns the list supplied to the constructor without copying it.
   * Which modifications are supported depends on that list. Any supported
   * modifications must be made before the first execution or between executions.
   *
   * @return the supplied interceptor list, or an unmodifiable empty list if this
   * chain was constructed without a list
   */
  public List<HandlerInterceptor> getInterceptors() {
    return interceptors;
  }

  /**
   * Delegates to the handler's {@code toString()} implementation.
   */
  @Override
  public String toString() {
    return "HandlerExecutionChain with [%s] and %d interceptors"
            .formatted(handler, interceptors.size());
  }

  private static final class Chain extends InterceptorChain {

    private final HandlerAdapter handlerAdapter;

    private Chain(List<HandlerInterceptor> interceptors, Object handler, HandlerAdapter handlerAdapter) {
      super(interceptors, handler);
      this.handlerAdapter = handlerAdapter;
    }

    @Override
    protected @Nullable Object invokeHandler(ServerHttpExchange exchange, Object handler) throws Exception {
      return handlerAdapter.handle(exchange, handler);
    }
  }

}
