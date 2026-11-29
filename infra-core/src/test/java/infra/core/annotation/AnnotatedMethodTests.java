/*
 * Copyright 2002-present the original author or authors.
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

package infra.core.annotation;

import org.junit.jupiter.api.Test;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;

import infra.core.MethodParameter;
import infra.util.ReflectionUtils;

import static java.util.Arrays.stream;
import static java.util.stream.Collectors.joining;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
class AnnotatedMethodTests {

  @Test
  void shouldNotInheritAnnotationsFromPackagePrivateMethodInDifferentPackage() {
    assertCrossPackageAnnotations(AnnotationsScannerTests.PackagePrivateMethodChild.class, false);
  }

  @Test
  void shouldInheritAnnotationsFromPackagePrivateMethodInDifferentPackageOverriddenTransitively() {
    assertCrossPackageAnnotations(AnnotationsScannerTests.PublicMethodOverridingChild.class, true);
  }

  @Test
  void shouldNotInheritAnnotationsFromPackagePrivateMethodInDifferentPackageViaPackagePrivateOverride() {
    assertCrossPackageAnnotations(AnnotationsScannerTests.PackagePrivateMethodOverridingChild.class, false);
  }

  private void assertCrossPackageAnnotations(Class<?> type, boolean inherited) {
    Method method = ReflectionUtils.findMethod(type, "process", String.class);
    assertThat(method).isNotNull();
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    assertThat(annotatedMethod.isAnnotationPresent(
            infra.core.annotation.subpackage.PackagePrivateMethodSuperclass.Marker.class)).isEqualTo(inherited);
    assertThat(annotatedMethod.getParameters()).hasSize(1);
    assertThat(annotatedMethod.getParameters()[0].hasParameterAnnotation(
            infra.core.annotation.subpackage.PackagePrivateMethodSuperclass.Marker.class)).isEqualTo(inherited);
  }

  @Test
  void shouldNotInheritParameterAnnotationsFromStaticMethods() {
    Method method = ReflectionUtils.findMethod(StaticMethodChild.class, "process", String.class);
    assertThat(method).isNotNull();

    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter[] methodParameters = annotatedMethod.getParameters();

    assertThat(methodParameters).hasSize(1);
    assertThat(methodParameters[0].hasParameterAnnotation(Param.class)).isFalse();
  }

  static class StaticMethodSuperclass {

    static void process(@Param String value) {
    }
  }

  interface StaticMethodInterface {

    static void process(@Param String value) {
    }
  }

  static class StaticMethodChild extends StaticMethodSuperclass implements StaticMethodInterface {

    static void process(String value) {
    }
  }

  @Test
  void shouldFindAnnotationOnMethodInGenericAbstractSuperclass() {
    Method processTwo = getMethod("processTwo", String.class);

    AnnotatedMethod annotatedMethod = new AnnotatedMethod(processTwo);

    assertThat(annotatedMethod.isAnnotationPresent(Handler.class)).isTrue();
  }

  @Test
  void shouldFindAnnotationOnMethodInGenericInterface() {
    Method processOneAndTwo = getMethod("processOneAndTwo", Long.class, Object.class);

    AnnotatedMethod annotatedMethod = new AnnotatedMethod(processOneAndTwo);

    assertThat(annotatedMethod.isAnnotationPresent(Handler.class)).isTrue();
  }

  @Test
  void shouldFindAnnotationOnMethodParameterInGenericAbstractSuperclass() {
    // Prerequisites for gh-35349
    Method abstractMethod = ReflectionUtils.findMethod(GenericAbstractSuperclass.class, "processTwo", Object.class);
    assertThat(abstractMethod).isNotNull();
    assertThat(Modifier.isAbstract(abstractMethod.getModifiers())).as("abstract").isTrue();
    assertThat(Modifier.isPublic(abstractMethod.getModifiers())).as("public").isFalse();

    Method processTwo = getMethod("processTwo", String.class);

    AnnotatedMethod annotatedMethod = new AnnotatedMethod(processTwo);
    MethodParameter[] methodParameters = annotatedMethod.getParameters();

    assertThat(methodParameters).hasSize(1);
    assertThat(methodParameters[0].hasParameterAnnotation(Param.class)).isTrue();
  }

  @Test
  void shouldFindAnnotationOnMethodParameterInGenericInterface() {
    Method processOneAndTwo = getMethod("processOneAndTwo", Long.class, Object.class);

    AnnotatedMethod annotatedMethod = new AnnotatedMethod(processOneAndTwo);
    MethodParameter[] methodParameters = annotatedMethod.getParameters();

    assertThat(methodParameters).hasSize(2);
    assertThat(methodParameters[0].hasParameterAnnotation(Param.class)).isFalse();
    assertThat(methodParameters[1].hasParameterAnnotation(Param.class)).isTrue();
  }

  @Test
  void shouldFindProvidedArgumentWhenMatchingTypeExists() {
    Method method = ReflectionUtils.findMethod(GenericInterfaceImpl.class, "processTwo", String.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object[] providedArgs = { "testString", 123, new Object() };
    Object result = AnnotatedMethod.findProvidedArgument(parameter, providedArgs);

    assertThat(result).isEqualTo("testString");
  }

  @Test
  void shouldReturnNullWhenNoMatchingTypeExists() {
    Method method = ReflectionUtils.findMethod(GenericInterfaceImpl.class, "processTwo", String.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object[] providedArgs = { 123, 456L, new Object() };
    Object result = AnnotatedMethod.findProvidedArgument(parameter, providedArgs);

    assertThat(result).isNull();
  }

  @Test
  void shouldReturnNullWhenProvidedArgsIsNull() {
    Method method = ReflectionUtils.findMethod(GenericInterfaceImpl.class, "processTwo", String.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object result = AnnotatedMethod.findProvidedArgument(parameter, null);

    assertThat(result).isNull();
  }

  @Test
  void shouldReturnNullWhenProvidedArgsIsEmpty() {
    Method method = ReflectionUtils.findMethod(GenericInterfaceImpl.class, "processTwo", String.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object result = AnnotatedMethod.findProvidedArgument(parameter, new Object[0]);

    assertThat(result).isNull();
  }

  @Test
  void shouldFindProvidedArgumentWithInheritance() {
    Method method = ReflectionUtils.findMethod(GenericInterfaceImpl.class, "processTwo", String.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object[] providedArgs = { new StringBuilder("test") };
    Object result = AnnotatedMethod.findProvidedArgument(parameter, providedArgs);

    // StringBuilder is not a String, so should return null
    assertThat(result).isNull();
  }

  @Test
  void shouldFindFirstMatchingArgumentWhenMultipleExist() {
    Method method = ReflectionUtils.findMethod(GenericInterfaceImpl.class, "processTwo", String.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object[] providedArgs = { "first", "second", "third" };
    Object result = AnnotatedMethod.findProvidedArgument(parameter, providedArgs);

    assertThat(result).isEqualTo("first");
  }

  @Test
  void shouldHandlePrimitiveTypeParameters() {
    class TestClass {
      public void primitiveMethod(int value) { }
    }

    Method method = ReflectionUtils.findMethod(TestClass.class, "primitiveMethod", int.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object[] providedArgs = { 42, "string", new Object() };
    Object result = AnnotatedMethod.findProvidedArgument(parameter, providedArgs);

    assertThat(result).isEqualTo(42);
  }

  @Test
  void shouldHandleWrapperTypeParameters() {
    class TestClass {
      public void wrapperMethod(Integer value) { }
    }

    Method method = ReflectionUtils.findMethod(TestClass.class, "wrapperMethod", Integer.class);
    AnnotatedMethod annotatedMethod = new AnnotatedMethod(method);
    MethodParameter parameter = annotatedMethod.getParameters()[0];

    Object[] providedArgs = { Integer.valueOf(42), "string", new Object() };
    Object result = AnnotatedMethod.findProvidedArgument(parameter, providedArgs);

    assertThat(result).isEqualTo(Integer.valueOf(42));
  }

  private static Method getMethod(String name, Class<?>... parameterTypes) {
    Class<?> clazz = GenericInterfaceImpl.class;
    Method method = ReflectionUtils.findMethod(clazz, name, parameterTypes);
    if (method == null) {
      String parameterNames = stream(parameterTypes).map(Class::getName).collect(joining(", "));
      throw new IllegalStateException("Expected method not found: %s#%s(%s)"
              .formatted(clazz.getSimpleName(), name, parameterNames));
    }
    return method;
  }

  @Retention(RetentionPolicy.RUNTIME)
  @interface Handler {
  }

  @Retention(RetentionPolicy.RUNTIME)
  @interface Param {
  }

  interface GenericInterface<A, B> {

    @Handler
    void processOneAndTwo(A value1, @Param B value2);
  }

  abstract static class GenericAbstractSuperclass<C> implements GenericInterface<Long, C> {

    @Override
    public void processOneAndTwo(Long value1, C value2) {
    }

    @Handler
    // Intentionally NOT public
    abstract void processTwo(@Param C value);
  }

  static class GenericInterfaceImpl extends GenericAbstractSuperclass<String> {

    @Override
    void processTwo(String value) {
    }
  }

}
