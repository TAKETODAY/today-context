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

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

import infra.beans.factory.annotation.AnnotatedGenericBeanDefinition;
import infra.beans.factory.support.RootBeanDefinition;
import jakarta.inject.Singleton;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class Jsr330ScopeMetadataResolverTests {

  private final Jsr330ScopeMetadataResolver resolver = new Jsr330ScopeMetadataResolver();

  @Test
  void defaultsToPrototypeAndRecognizesSingleton() {
    assertThat(this.resolver.resolveScopeMetadata(new RootBeanDefinition(Object.class)).getScopeName())
            .isEqualTo("prototype");
    assertThat(this.resolver.resolveScopeMetadata(new AnnotatedGenericBeanDefinition(Object.class)).getScopeName())
            .isEqualTo("prototype");
    assertThat(this.resolver.resolveScopeMetadata(new AnnotatedGenericBeanDefinition(SingletonBean.class)).getScopeName())
            .isEqualTo("singleton");
  }

  @Test
  void resolvesACustomScopeAfterItHasBeenRegistered() {
    var definition = new AnnotatedGenericBeanDefinition(CustomScopedBean.class);
    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolveScopeMetadata(definition))
            .withMessageContaining("Unsupported scope annotation").withMessageContaining(CustomScope.class.getName());

    this.resolver.registerScope(CustomScope.class, "custom");
    assertThat(this.resolver.resolveScopeMetadata(definition).getScopeName()).isEqualTo("custom");
  }

  @Test
  void rejectsMultipleScopeAnnotations() {
    this.resolver.registerScope(CustomScope.class, "custom");
    var definition = new AnnotatedGenericBeanDefinition(AmbiguousBean.class);

    assertThatIllegalStateException().isThrownBy(() -> this.resolver.resolveScopeMetadata(definition))
            .withMessageContaining("ambiguous scope annotations").withMessageContaining(AmbiguousBean.class.getName());
  }

  @jakarta.inject.Scope
  @Retention(RetentionPolicy.RUNTIME)
  @interface CustomScope { }

  @Singleton
  static class SingletonBean { }

  @CustomScope
  static class CustomScopedBean { }

  @Singleton
  @CustomScope
  static class AmbiguousBean { }

}
