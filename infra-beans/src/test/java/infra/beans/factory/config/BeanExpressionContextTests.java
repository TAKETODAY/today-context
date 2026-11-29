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

package infra.beans.factory.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class BeanExpressionContextTests {

  private final ConfigurableBeanFactory factory = mock(ConfigurableBeanFactory.class);

  private final Scope scope = mock(Scope.class);

  @Test
  void looksUpBeansBeforeFallingBackToTheScope() {
    var context = new BeanExpressionContext(factory, scope);
    given(factory.containsBean("shared")).willReturn(true);
    given(factory.getBean("shared")).willReturn("bean");

    assertThat(context.containsObject("shared")).isTrue();
    assertThat(context.getObject("shared")).isEqualTo("bean");
    then(scope).shouldHaveNoInteractions();

    given(scope.resolveContextualObject("scoped")).willReturn("contextual value");
    assertThat(context.containsObject("scoped")).isTrue();
    assertThat(context.getObject("scoped")).isEqualTo("contextual value");
    assertThat(context.containsObject("missing")).isFalse();
    assertThat(new BeanExpressionContext(factory, null).getObject("scoped")).isNull();
  }

  @Test
  void equalityDependsOnFactoryAndScopeIdentity() {
    var context = new BeanExpressionContext(factory, scope);
    var same = new BeanExpressionContext(factory, scope);

    assertThat(context.equals(context)).isTrue();
    assertThat(context).isEqualTo(same).hasSameHashCodeAs(same)
            .isNotEqualTo(new BeanExpressionContext(factory, null))
            .isNotEqualTo(new BeanExpressionContext(mock(ConfigurableBeanFactory.class), scope))
            .isNotEqualTo(factory);
  }

}
