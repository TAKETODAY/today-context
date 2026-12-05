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

package infra.web;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;

import infra.lang.Unmodifiable;
import infra.web.handler.HandlerWrapper;
import infra.web.handler.method.HandlerMethod;

/**
 * Executes an ordered sequence of {@link HandlerInterceptor} instances for a target handler.
 *
 * <p>The chain retains its position across calls to {@link #proceed(ServerHttpExchange)}.
 * An interceptor can continue by calling this method, or short-circuit the chain by
 * returning without calling it.
 *
 * @author TODAY 2021/8/8 14:57
 * @since 1.0
 */
public abstract class InterceptorChain {

  private int currentIndex = 0;

  private final Object handler;

  private final List<HandlerInterceptor> interceptors;

  /**
   * Creates a chain with the given interceptors and target handler.
   *
   * <p>The supplied list is retained without copying. Do not modify it once execution
   * begins, including between successive calls to {@link #proceed(ServerHttpExchange)}.
   *
   * @param interceptors the interceptors in execution order
   * @param handler the handler to invoke when the chain reaches its end
   */
  protected InterceptorChain(List<HandlerInterceptor> interceptors, Object handler) {
    this.interceptors = interceptors;
    this.handler = handler;
  }

  /**
   * Invokes the next interceptor, or the target handler if no interceptors remain.
   *
   * <p>The index advances before the interceptor is invoked, so a call to this method
   * from within that interceptor continues at the next position. Once the chain is
   * exhausted, each subsequent call invokes the target handler again.
   *
   * @param exchange the current HTTP exchange
   * @return the result of the interceptor or handler, possibly {@code null}
   * @throws Exception if interceptor or handler invocation fails
   * @see ReturnValueHandler
   */
  public final @Nullable Object proceed(ServerHttpExchange exchange) throws Exception {
    if (currentIndex < interceptors.size()) {
      return interceptors.get(currentIndex++).intercept(exchange, this);
    }
    return invokeHandler(exchange, handler);
  }

  /**
   * Invokes the target handler when {@link #proceed(ServerHttpExchange)} reaches
   * the end of the chain.
   *
   * @param exchange the current HTTP exchange
   * @param handler the target handler as supplied to the chain, potentially wrapped
   * @return the handler result, possibly {@code null}
   * @throws Exception if handler invocation fails
   * @see #unwrapHandler()
   */
  protected abstract @Nullable Object invokeHandler(ServerHttpExchange exchange, Object handler)
          throws Exception;

  /**
   * Returns an unmodifiable view of the interceptors in execution order.
   *
   * <p>The view is backed by the list supplied at construction. It reflects changes
   * made to that list before execution begins.
   *
   * @return an unmodifiable view of the interceptor list
   */
  @Unmodifiable
  public List<HandlerInterceptor> getInterceptors() {
    return Collections.unmodifiableList(interceptors);
  }

  /**
   * Returns the zero-based index of the next interceptor to be invoked by
   * {@link #proceed(ServerHttpExchange)}.
   *
   * @return the next interceptor index, or the list size if no interceptors remain
   */
  public int getCurrentIndex() {
    return currentIndex;
  }

  /**
   * Returns the target handler as supplied to the chain, without unwrapping it.
   *
   * @return the target handler, potentially a {@link HandlerWrapper}
   * @see #unwrapHandler()
   */
  public Object getHandler() {
    return handler;
  }

  /**
   * Returns the underlying target handler, such as a {@link HandlerMethod}.
   *
   * @return the unwrapped handler, or the original handler if it is not wrapped
   * @see HandlerWrapper#unwrapIfNecessary(Object)
   */
  public Object unwrapHandler() {
    return HandlerWrapper.unwrapIfNecessary(handler);
  }

}
