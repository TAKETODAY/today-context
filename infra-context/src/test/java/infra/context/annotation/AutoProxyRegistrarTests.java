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

import java.net.URL;
import java.net.URLClassLoader;
import java.util.LinkedHashSet;
import java.util.List;

import infra.aop.config.AopConfigUtils;
import infra.aop.framework.autoproxy.AutoProxyUtils;
import infra.beans.factory.support.StandardBeanFactory;
import infra.cache.annotation.EnableCaching;
import infra.context.BootstrapContext;
import infra.core.type.AnnotationMetadata;
import infra.logging.Logger;
import infra.logging.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

class AutoProxyRegistrarTests {

  @Test
  void skipsUnavailableAnnotationAttributesAndContinuesToTheNextAnnotation() {
    var metadata = mock(AnnotationMetadata.class);
    var unavailable = "example.Unavailable";
    var caching = EnableCaching.class.getName();
    given(metadata.getAnnotationTypes()).willReturn(new LinkedHashSet<>(List.of(unavailable, caching)));
    given(metadata.getAnnotationAttributes(unavailable, false)).willReturn(null);
    given(metadata.getAnnotationAttributes(caching, false))
            .willReturn(AnnotationMetadata.introspect(ClassBasedProxying.class).getAnnotationAttributes(caching, false));
    var factory = new StandardBeanFactory();

    new AutoProxyRegistrar().registerBeanDefinitions(metadata, new BootstrapContext(factory, null));

    assertThat(factory.containsBeanDefinition(AopConfigUtils.AUTO_PROXY_CREATOR_BEAN_NAME)).isTrue();
  }

  @Test
  void explainsWhyNoProxyCreatorWasRegisteredWhenImportedWithoutAnEnableAnnotation() throws Exception {
    var registrarType = AutoProxyRegistrar.class;
    var source = registrarType.getProtectionDomain().getCodeSource().getLocation();
    var logger = mock(Logger.class);
    given(logger.isInfoEnabled()).willReturn(true);
    var factory = new StandardBeanFactory();

    // Reload only the registrar so its static logger is isolated from other tests.
    try (var loader = new URLClassLoader(new URL[] { source }, registrarType.getClassLoader()) {
      Class<?> loadRegistrar() throws ClassNotFoundException {
        return findClass(registrarType.getName());
      }
    }; var loggers = mockStatic(LoggerFactory.class)) {
      var isolatedType = loader.loadRegistrar();
      loggers.when(() -> LoggerFactory.getLogger(isolatedType)).thenReturn(logger);
      var registrar = (ImportBeanDefinitionRegistrar) isolatedType.getConstructor().newInstance();

      registrar.registerBeanDefinitions(AnnotationMetadata.introspect(UnrelatedConfiguration.class),
              new BootstrapContext(factory, null));
    }

    then(logger).should().info(contains("AutoProxyRegistrar was imported but no annotations were found"));
    assertThat(factory.containsBeanDefinition(AopConfigUtils.AUTO_PROXY_CREATOR_BEAN_NAME)).isFalse();
  }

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
