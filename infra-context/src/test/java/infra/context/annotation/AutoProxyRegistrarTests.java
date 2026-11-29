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

import infra.aop.config.AopConfigUtils;
import infra.aop.framework.autoproxy.AutoProxyUtils;
import infra.beans.factory.support.StandardBeanFactory;
import infra.cache.annotation.EnableCaching;
import infra.context.BootstrapContext;
import infra.core.type.AnnotationMetadata;

import static org.assertj.core.api.Assertions.assertThat;

class AutoProxyRegistrarTests {

  @Test
  void proxyModeCanForceClassBasedProxying() {
    var factory = new StandardBeanFactory();

    register(ClassBasedProxying.class, factory);

    assertThat(factory.containsBeanDefinition(AopConfigUtils.AUTO_PROXY_CREATOR_BEAN_NAME)).isTrue();
    var definition = factory.getBeanDefinition(AutoProxyUtils.DEFAULT_PROXY_CONFIG_BEAN_NAME);
    assertThat(definition.getPropertyValues().get("proxyTargetClass").getValue()).isEqualTo(true);
  }

  @Test
  void doesNotRegisterAProxyCreatorForAspectJModeOrUnrelatedAnnotations() {
    var factory = new StandardBeanFactory();
    register(WovenCaching.class, factory);
    assertThat(factory.containsBeanDefinition(AopConfigUtils.AUTO_PROXY_CREATOR_BEAN_NAME)).isFalse();

    register(UnrelatedConfiguration.class, factory);
    assertThat(factory.containsBeanDefinition(AopConfigUtils.AUTO_PROXY_CREATOR_BEAN_NAME)).isFalse();
  }

  private void register(Class<?> configuration, StandardBeanFactory factory) {
    new AutoProxyRegistrar().registerBeanDefinitions(AnnotationMetadata.introspect(configuration), new BootstrapContext(factory, null));
  }

  @EnableCaching(proxyTargetClass = true)
  static class ClassBasedProxying { }

  @EnableCaching(mode = AdviceMode.ASPECTJ)
  static class WovenCaching { }

  @Configuration(proxyBeanMethods = false)
  static class UnrelatedConfiguration { }

}
