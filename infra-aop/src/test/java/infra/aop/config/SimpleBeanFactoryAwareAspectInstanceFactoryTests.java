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

package infra.aop.config;

import org.junit.jupiter.api.Test;

import infra.beans.factory.BeanFactory;
import infra.beans.factory.support.StandardBeanFactory;
import infra.core.Ordered;
import infra.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class SimpleBeanFactoryAwareAspectInstanceFactoryTests {

  @Test
  void retrievesAnOrderedSingletonFromItsBeanFactory() {
    var beanFactory = new StandardBeanFactory();
    Ordered aspect = () -> 17;
    beanFactory.registerSingleton("aspect", aspect);
    var factory = new SimpleBeanFactoryAwareAspectInstanceFactory();
    factory.setAspectBeanName("aspect");
    factory.setBeanFactory(beanFactory);

    assertThat(factory.getAspectInstance()).isSameAs(aspect);
    assertThat(factory.getAspectClassLoader()).isSameAs(beanFactory.getBeanClassLoader());
    assertThat(factory.getOrder()).isEqualTo(17);
  }

  @Test
  void defaultsToTheLowestPrecedenceWithoutInstantiatingNonSingletonAspects() {
    var beanFactory = mock(BeanFactory.class);
    var factory = new SimpleBeanFactoryAwareAspectInstanceFactory();
    assertThatIllegalStateException().isThrownBy(factory::getAspectInstance).withMessageContaining("No BeanFactory");
    assertThatIllegalArgumentException().isThrownBy(() -> factory.setBeanFactory(beanFactory))
            .withMessageContaining("aspectBeanName");
    factory.setAspectBeanName("aspect");
    factory.setBeanFactory(beanFactory);

    assertThat(factory.getAspectClassLoader()).isSameAs(ClassUtils.getDefaultClassLoader());
    assertThat(factory.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    then(beanFactory).should().isSingleton("aspect");
    then(beanFactory).shouldHaveNoMoreInteractions();
  }

}
