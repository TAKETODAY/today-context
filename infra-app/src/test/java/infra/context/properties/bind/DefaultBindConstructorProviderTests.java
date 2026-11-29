/*
 * Copyright 2012-present the original author or authors.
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

package infra.context.properties.bind;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Constructor;

import infra.beans.factory.annotation.Autowired;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Configuration;
import infra.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0 2023/1/14 23:21
 */
class DefaultBindConstructorProviderTests {

  private final DefaultBindConstructorProvider provider = new DefaultBindConstructorProvider();

  @Test
  void classOverloadPreservesTypeAndNestedBindingForCustomProvider() throws NoSuchMethodException {
    Constructor<?> expected = OneConstructorWithoutAnnotations.class.getDeclaredConstructor(String.class, int.class);
    BindConstructorProvider customProvider = (bindable, nested) ->
            nested && bindable.getType().toClass() == OneConstructorWithoutAnnotations.class ? expected : null;

    assertThat(customProvider.getBindConstructor(OneConstructorWithoutAnnotations.class, true)).isEqualTo(expected);
    assertThat(customProvider.getBindConstructor(OneConstructorWithoutAnnotations.class, false)).isNull();
    assertThat(customProvider.getBindConstructor(OnlyDefaultConstructor.class, true)).isNull();
  }

  @Test
  void getBindConstructorWhenHasOnlyDefaultConstructorReturnsNull() {
    Constructor<?> constructor = this.provider.getBindConstructor(OnlyDefaultConstructor.class, false);
    assertThat(constructor).isNull();
  }

  @Test
  void getBindConstructorWhenHasMultipleAmbiguousConstructorsReturnsNull() {
    Constructor<?> constructor = this.provider.getBindConstructor(MultipleAmbiguousConstructors.class, false);
    assertThat(constructor).isNull();
  }

  @Test
  void getBindConstructorWhenHasTwoConstructorsWithOneConstructorBindingReturnsConstructor() {
    Constructor<?> constructor = this.provider.getBindConstructor(TwoConstructorsWithOneConstructorBinding.class,
            false);
    assertThat(constructor).isNotNull();
    assertThat(constructor.getParameterCount()).isOne();
  }

  @Test
  void getBindConstructorWhenHasOneConstructorWithAutowiredReturnsNull() {
    Constructor<?> constructor = this.provider.getBindConstructor(OneConstructorWithAutowired.class, false);
    assertThat(constructor).isNull();
  }

  @Test
  void getBindConstructorWhenHasTwoConstructorsWithOneAutowiredReturnsNull() {
    Constructor<?> constructor = this.provider.getBindConstructor(TwoConstructorsWithOneAutowired.class, false);
    assertThat(constructor).isNull();
  }

  @Test
  void getBindConstructorWhenHasTwoConstructorsWithOneAutowiredAndOneConstructorBindingThrowsException() {
    assertThatIllegalStateException()
            .isThrownBy(() -> this.provider
                    .getBindConstructor(TwoConstructorsWithOneAutowiredAndOneConstructorBinding.class, false))
            .withMessageContaining("declares @ConstructorBinding and @Autowired");
  }

  @Test
  void getBindConstructorWhenHasOneConstructorWithConstructorBindingReturnsConstructor() {
    Constructor<?> constructor = this.provider.getBindConstructor(OneConstructorWithConstructorBinding.class,
            false);
    assertThat(constructor).isNotNull();
  }

  @Test
  void getBindConstructorWhenHasTwoConstructorsWithBothConstructorBindingThrowsException() {
    assertThatIllegalStateException()
            .isThrownBy(() -> this.provider.getBindConstructor(TwoConstructorsWithBothConstructorBinding.class, false))
            .withMessageContaining("has more than one @ConstructorBinding");
  }

  @Test
  void getBindConstructorWhenIsMemberTypeWithPrivateConstructorReturnsNull() {
    Constructor<?> constructor = this.provider.getBindConstructor(MemberTypeWithPrivateConstructor.Member.class,
            false);
    assertThat(constructor).isNull();
  }

  @Test
  void getBindConstructorFromProxiedClassWithOneAutowiredConstructorReturnsNull() {
    try (var context = new AnnotationConfigApplicationContext(ProxiedWithOneConstructorWithAutowired.class)) {
      ProxiedWithOneConstructorWithAutowired bean = context.getBean(ProxiedWithOneConstructorWithAutowired.class);
      Constructor<?> bindConstructor = this.provider.getBindConstructor(bean.getClass(), false);
      assertThat(bindConstructor).isNull();
    }
  }

  @Test
  void getBindConstructorWhenHasExistingValueAndOneConstructorWithoutAnnotationsReturnsNull() {
    OneConstructorWithoutAnnotations existingValue = new OneConstructorWithoutAnnotations("name", 123);
    Bindable<?> bindable = Bindable.of(OneConstructorWithoutAnnotations.class).withExistingValue(existingValue);
    Constructor<?> bindConstructor = this.provider.getBindConstructor(bindable, false);
    assertThat(bindConstructor).isNull();
  }

  @Test
  void getBindConstructorWhenHasExistingValueAndOneConstructorWithConstructorBindingReturnsConstructor() {
    OneConstructorWithConstructorBinding existingValue = new OneConstructorWithConstructorBinding("name", 123);
    Bindable<?> bindable = Bindable.of(OneConstructorWithConstructorBinding.class).withExistingValue(existingValue);
    Constructor<?> bindConstructor = this.provider.getBindConstructor(bindable, false);
    assertThat(bindConstructor).isNotNull();
  }

  @Test
  void getBindConstructorWhenHasExistingValueAndValueIsRecordReturnsConstructor() {
    OneConstructorOnRecord existingValue = new OneConstructorOnRecord("name", 123);
    Bindable<?> bindable = Bindable.of(OneConstructorOnRecord.class).withExistingValue(existingValue);
    Constructor<?> bindConstructor = this.provider.getBindConstructor(bindable, false);
    assertThat(bindConstructor).isNotNull();
  }

  static class OnlyDefaultConstructor {

  }

  static class MultipleAmbiguousConstructors {

    MultipleAmbiguousConstructors() {
    }

    MultipleAmbiguousConstructors(String name) {
    }

  }

  static class TwoConstructorsWithOneConstructorBinding {

    @ConstructorBinding
    TwoConstructorsWithOneConstructorBinding(String name) {
      this(name, 100);
    }

    TwoConstructorsWithOneConstructorBinding(String name, int age) {
    }

  }

  static class OneConstructorWithAutowired {

    @Autowired
    OneConstructorWithAutowired(String name, int age) {
    }

  }

  static class TwoConstructorsWithOneAutowired {

    @Autowired
    TwoConstructorsWithOneAutowired(String name) {
      this(name, 100);
    }

    TwoConstructorsWithOneAutowired(String name, int age) {
    }

  }

  static class TwoConstructorsWithOneAutowiredAndOneConstructorBinding {

    @Autowired
    TwoConstructorsWithOneAutowiredAndOneConstructorBinding(String name) {
      this(name, 100);
    }

    @ConstructorBinding
    TwoConstructorsWithOneAutowiredAndOneConstructorBinding(String name, int age) {
    }

  }

  static class OneConstructorWithConstructorBinding {

    @ConstructorBinding
    OneConstructorWithConstructorBinding(String name, int age) {
    }

  }

  static class OneConstructorWithoutAnnotations {

    OneConstructorWithoutAnnotations(String name, int age) {
    }

  }

  static record OneConstructorOnRecord(String name, int age) {

  }

  static class TwoConstructorsWithBothConstructorBinding {

    @ConstructorBinding
    TwoConstructorsWithBothConstructorBinding(String name) {
      this(name, 100);
    }

    @ConstructorBinding
    TwoConstructorsWithBothConstructorBinding(String name, int age) {
    }

  }

  static class MemberTypeWithPrivateConstructor {

    static final class Member {

      private Member(String name) {
      }

    }

  }

  @Configuration
  static class ProxiedWithOneConstructorWithAutowired {

    @Autowired
    ProxiedWithOneConstructorWithAutowired(Environment environment) {
    }

  }

}
