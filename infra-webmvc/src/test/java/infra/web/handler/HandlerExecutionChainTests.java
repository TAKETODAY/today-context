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

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import infra.web.HandlerAdapter;
import infra.web.HandlerInterceptor;
import infra.web.InterceptorChain;
import infra.web.ServerHttpExchange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
class HandlerExecutionChainTests {

  @Test
  void constructorWithHandlerOnly() {
    Object handler = new Object();

    HandlerExecutionChain chain = new HandlerExecutionChain(handler);

    assertThat(chain.getRawHandler()).isSameAs(handler);
    assertThat(chain.getInterceptors()).isEmpty();
  }

  @Test
  void constructorRetainsInterceptorList() {
    Object handler = new Object();
    HandlerInterceptor first = mock(HandlerInterceptor.class);
    HandlerInterceptor second = mock(HandlerInterceptor.class);
    var interceptors = new ArrayList<>(List.of(first, second));

    HandlerExecutionChain chain = new HandlerExecutionChain(handler, interceptors);

    assertThat(chain.getRawHandler()).isSameAs(handler);
    assertThat(chain.getInterceptors()).isSameAs(interceptors).containsExactly(first, second);
  }

  @Test
  void toStringReturnsFormattedString() {
    Object handler = new Object();
    HandlerExecutionChain chain = new HandlerExecutionChain(handler, List.of(mock(HandlerInterceptor.class)));

    String result = chain.toString();

    assertThat(result).contains("HandlerExecutionChain with");
    assertThat(result).contains(handler.toString());
    assertThat(result).contains("1 interceptors");
  }

  @Test
  void toStringWithNoInterceptors() {
    Object handler = new Object();

    HandlerExecutionChain chain = new HandlerExecutionChain(handler);

    String result = chain.toString();

    assertThat(result).contains("HandlerExecutionChain with");
    assertThat(result).contains(handler.toString());
    assertThat(result).contains("0 interceptors");
  }

  @Test
  void executeWithNoInterceptors() throws Exception {
    Object handler = new Object();
    HandlerAdapter adapter = mock(HandlerAdapter.class);
    ServerHttpExchange request = mock(ServerHttpExchange.class);
    Object result = new Object();

    given(adapter.handle(request, handler)).willReturn(result);

    HandlerExecutionChain chain = new HandlerExecutionChain(handler);

    assertThat(chain.execute(request, adapter)).isSameAs(result);
  }

  @Test
  void interceptorCanShortCircuitBeforeAdapterInvocation() throws Exception {
    HandlerAdapter adapter = mock(HandlerAdapter.class);
    ServerHttpExchange request = mock(ServerHttpExchange.class);
    Object result = new Object();
    HandlerInterceptor interceptor = mock(HandlerInterceptor.class);
    HandlerExecutionChain chain = new HandlerExecutionChain(new Object(), new ArrayList<>());
    chain.getInterceptors().add(interceptor);

    given(interceptor.intercept(same(request), any())).willReturn(result);

    assertThat(chain.execute(request, adapter)).isSameAs(result);
    then(adapter).shouldHaveNoInteractions();
  }

  @Test
  void reentrantExecutionUsesItsOwnAdapterAndInterceptorPosition() throws Exception {
    Object handler = new Object();
    ServerHttpExchange outerRequest = mock(ServerHttpExchange.class);
    ServerHttpExchange innerRequest = mock(ServerHttpExchange.class);
    HandlerAdapter outerAdapter = mock(HandlerAdapter.class);
    HandlerAdapter innerAdapter = mock(HandlerAdapter.class);
    Object outerResult = new Object();
    Object innerResult = new Object();
    HandlerInterceptor interceptor = mock(HandlerInterceptor.class);
    HandlerExecutionChain chain = new HandlerExecutionChain(handler, List.of(interceptor));

    given(outerAdapter.handle(outerRequest, handler)).willReturn(outerResult);
    given(innerAdapter.handle(innerRequest, handler)).willReturn(innerResult);
    given(interceptor.intercept(same(outerRequest), any()))
            .willAnswer(invocation -> {
              assertThat(chain.execute(innerRequest, innerAdapter)).isSameAs(innerResult);
              return invocation.<InterceptorChain>getArgument(1).proceed(outerRequest);
            });
    given(interceptor.intercept(same(innerRequest), any()))
            .willAnswer(invocation -> invocation.<InterceptorChain>getArgument(1).proceed(innerRequest));

    assertThat(chain.execute(outerRequest, outerAdapter)).isSameAs(outerResult);
    then(interceptor).should().intercept(same(innerRequest), any());
  }

}
