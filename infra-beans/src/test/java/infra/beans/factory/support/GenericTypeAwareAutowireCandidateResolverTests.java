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

package infra.beans.factory.support;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Properties;

import infra.beans.factory.FactoryBean;
import infra.beans.factory.config.BeanDefinitionHolder;
import infra.beans.factory.config.DependencyDescriptor;
import infra.core.ResolvableType;

import static org.assertj.core.api.Assertions.assertThat;

class GenericTypeAwareAutowireCandidateResolverTests {

  @Test
  void matchesDecoratedDefinitionsUsingTheirFactoryMethodOrExplicitType() throws Exception {
    var factory = new StandardBeanFactory();
    var resolver = new GenericTypeAwareAutowireCandidateResolver();
    resolver.setBeanFactory(factory);

    var strings = new RootBeanDefinition();
    strings.setResolvedFactoryMethod(getClass().getDeclaredMethod("strings"));
    factory.registerBeanDefinition("strings", strings);
    var numbers = new RootBeanDefinition();
    numbers.setTargetType(ResolvableType.forClassWithGenerics(List.class, Integer.class));
    factory.registerBeanDefinition("numbers", numbers);

    var dependency = dependency("strings");
    assertThat(resolver.isAutowireCandidate(decoratedCandidate("strings", strings), dependency)).isTrue();
    assertThat(resolver.isAutowireCandidate(decoratedCandidate("numbers", numbers), dependency)).isFalse();
  }

  @Test
  void fallsBackToClassMetadataWhenNoBeanFactoryIsAvailable() throws Exception {
    var resolver = new GenericTypeAwareAutowireCandidateResolver();
    var dependency = dependency("strings");

    assertThat(resolver.isAutowireCandidate(candidate(StringList.class), dependency)).isTrue();
    assertThat(resolver.isAutowireCandidate(candidate(IntegerList.class), dependency)).isFalse();
    assertThat(resolver.isAutowireCandidate(candidate(null), dependency)).isTrue();
  }

  @Test
  void allowsPropertiesAndRawFactoryProductsDuringFallbackMatching() throws Exception {
    var resolver = new GenericTypeAwareAutowireCandidateResolver();
    var properties = candidate(Properties.class);
    var mapDependency = dependency("settings");
    assertThat(resolver.isAutowireCandidate(properties, mapDependency)).isFalse();
    assertThat(resolver.isAutowireCandidate(properties, mapDependency.forFallbackMatch())).isTrue();

    var factory = new RootBeanDefinition();
    factory.setTargetType(ResolvableType.forClassWithGenerics(FactoryBean.class,
            ResolvableType.forClassWithGenerics(List.class, Integer.class)));
    var product = new BeanDefinitionHolder(factory, "factory");
    var listDependency = dependency("strings");
    assertThat(resolver.isAutowireCandidate(product, listDependency)).isFalse();
    assertThat(resolver.isAutowireCandidate(product, listDependency.forFallbackMatch())).isTrue();
  }

  private static DependencyDescriptor dependency(String field) throws NoSuchFieldException {
    return new DependencyDescriptor(Dependencies.class.getDeclaredField(field), true);
  }

  private static BeanDefinitionHolder decoratedCandidate(String targetName, RootBeanDefinition target) {
    var proxy = new RootBeanDefinition();
    proxy.setDecoratedDefinition(new BeanDefinitionHolder(target, targetName));
    return new BeanDefinitionHolder(proxy, "proxy");
  }

  private static BeanDefinitionHolder candidate(Class<?> type) {
    return new BeanDefinitionHolder(new RootBeanDefinition(type), "candidate");
  }

  private static List<String> strings() {
    return List.of();
  }

  private static class Dependencies {

    List<String> strings;

    Map<String, String> settings;
  }

  private static class StringList extends ArrayList<String> { }

  private static class IntegerList extends ArrayList<Integer> { }
}
