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

package infra.test.context;

import org.junit.jupiter.api.Test;

import infra.context.ApplicationContext;
import infra.context.ApplicationEvent;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;

class TestContextTests {

  private final TestContext context = mock(TestContext.class, CALLS_REAL_METHODS);

  @Test
  void doesNotLoadAnApplicationContextOrCreateAnEventByDefault() {
    assertThat(context.hasApplicationContext()).isFalse();

    context.publishEvent(testContext -> {
      throw new AssertionError("Event factory should not be called without an application context");
    });
    context.markApplicationContextUnused();

    then(context).should(never()).getApplicationContext();
  }

  @Test
  void publishesAnEventCreatedFromTheCurrentTestContext() {
    ApplicationContext applicationContext = mock(ApplicationContext.class);
    willReturn(true).given(context).hasApplicationContext();
    willReturn(applicationContext).given(context).getApplicationContext();
    ApplicationEvent event = new ApplicationEvent(context) { };

    context.publishEvent(current -> {
      assertThat(current).isSameAs(context);
      return event;
    });

    then(applicationContext).should().publishEvent(event);
  }

  @Test
  void keepsTheDefaultMethodInvokerUnlessAnImplementationOverridesIt() {
    MethodInvoker invoker = mock(MethodInvoker.class);

    assertThat(context.getMethodInvoker()).isSameAs(MethodInvoker.DEFAULT_INVOKER);
    context.setMethodInvoker(invoker);
    assertThat(context.getMethodInvoker()).isSameAs(MethodInvoker.DEFAULT_INVOKER);
  }

}
