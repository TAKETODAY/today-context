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

package infra.beans.factory;

import org.junit.jupiter.api.Test;

import infra.beans.factory.support.BeanDefinitionBuilder;
import infra.beans.factory.support.StandardBeanFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class BeanSupplierTests {

  @Test
  void singleton() {
    StandardBeanFactory beanFactory = new StandardBeanFactory();
    beanFactory.registerBeanDefinition("test", BeanDefinitionBuilder.rootBeanDefinition(BeanSupplierTests.class).getBeanDefinition());
    BeanSupplier<Object> supplier = BeanSupplier.from(beanFactory, "test");

    assertThat(supplier).isNotNull();
    assertThat(supplier.get()).isInstanceOf(BeanSupplierTests.class).isSameAs(supplier.get());

    assertThat(supplier.getBeanName()).isEqualTo("test");
    assertThat(supplier.getBeanType()).isSameAs(BeanSupplierTests.class);
    assertThat(supplier.getBeanFactory()).isSameAs(beanFactory);

    assertThat(supplier.isSingleton()).isTrue();
  }

  @Test
  void prototype() {
    StandardBeanFactory beanFactory = new StandardBeanFactory();
    beanFactory.registerBeanDefinition("test", BeanDefinitionBuilder.rootBeanDefinition(BeanSupplierTests.class)
            .setScope("prototype").getBeanDefinition());
    BeanSupplier<Object> supplier = BeanSupplier.from(beanFactory, "test");

    assertThat(supplier).isNotNull();
    assertThat(supplier.get()).isInstanceOf(BeanSupplierTests.class).isNotSameAs(supplier.get());
    assertThat(supplier.isSingleton()).isFalse();
  }

}