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

package infra.context.annotation;

import org.junit.jupiter.api.Test;

import infra.beans.factory.support.StandardBeanFactory;
import infra.context.condition.ConditionEvaluationReport;
import infra.context.support.GenericApplicationContext;
import infra.core.env.StandardEnvironment;
import infra.core.io.DefaultResourceLoader;
import infra.core.io.ResourceLoader;
import infra.util.ClassUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;

class ConditionContextTests {

  @Test
  void inheritsEnvironmentAndResourceLoadingFromTheApplicationContext() {
    try (var application = new GenericApplicationContext()) {
      var context = new ConditionContext(application, null, null);

      assertThat(context.getRegistry()).isSameAs(application);
      assertThat(context.getRequiredBeanFactory()).isSameAs(application.getBeanFactory());
      assertThat(context.getEnvironment()).isSameAs(application.getEnvironment());
      assertThat(context.getResourceLoader()).isSameAs(application);
      assertThat(context.getClassLoader()).isSameAs(application.getClassLoader());
    }
  }

  @Test
  void usesTheBeanFactoryClassLoaderWhenTheResourceLoaderHasNone() {
    var factory = new StandardBeanFactory();
    var classLoader = new ClassLoader() { };
    factory.setBeanClassLoader(classLoader);
    var context = new ConditionContext(factory, null, mock(ResourceLoader.class));

    assertThat(context.getClassLoader()).isSameAs(classLoader);
    assertThat(context.getEvaluationReport()).isSameAs(ConditionEvaluationReport.get(factory));
    context.close();
    assertThat(context.getEvaluationReport()).isSameAs(ConditionEvaluationReport.get(factory));
  }

  @Test
  void providesScanningDefaultsWithoutARegistry() {
    var context = new ConditionContext(null, null, null);

    assertThat(context.getEnvironment()).isInstanceOf(StandardEnvironment.class);
    assertThat(context.getResourceLoader()).isInstanceOf(DefaultResourceLoader.class);
    assertThat(context.getEvaluationReport()).isNull();
    assertThat(context.getBeanFactory()).isNull();
    assertThatIllegalStateException().isThrownBy(context::getRegistry).withMessageContaining("No BeanDefinitionRegistry");
    assertThatIllegalStateException().isThrownBy(context::getRequiredBeanFactory).withMessageContaining("No BeanFactory");
    assertThat(new ConditionContext(null, null, mock(ResourceLoader.class)).getClassLoader())
            .isSameAs(ClassUtils.getDefaultClassLoader());
  }

}
