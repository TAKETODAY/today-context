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

package infra.test.context;

import org.junit.jupiter.api.Test;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.List;

import infra.core.Ordered;
import infra.core.annotation.AliasFor;
import infra.core.annotation.AnnotationConfigurationException;
import infra.test.context.bean.override.BeanOverrideTestExecutionListener;
import infra.test.context.bean.override.mockito.MockitoResetTestExecutionListener;
import infra.test.context.event.ApplicationEventsTestExecutionListener;
import infra.test.context.event.EventPublishingTestExecutionListener;
import infra.test.context.jdbc.SqlScriptsTestExecutionListener;
import infra.test.context.support.AbstractTestExecutionListener;
import infra.test.context.support.CommonCachesTestExecutionListener;
import infra.test.context.support.DependencyInjectionTestExecutionListener;
import infra.test.context.support.DirtiesContextBeforeModesTestExecutionListener;
import infra.test.context.support.DirtiesContextTestExecutionListener;
import infra.test.context.transaction.TransactionalTestExecutionListener;
import infra.test.context.web.WebMockTestExecutionListener;

import static infra.test.context.TestExecutionListeners.MergeMode.MERGE_WITH_DEFAULTS;
import static java.util.stream.Collectors.toList;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Unit tests for the {@link TestExecutionListeners @TestExecutionListeners}
 * annotation, which verify:
 * <ul>
 * <li>Proper registering of {@linkplain TestExecutionListener listeners} in
 * conjunction with a {@link TestContextManager}</li>
 * <li><em>Inherited</em> functionality proposed in
 * </li>
 * </ul>
 *
 * @author Sam Brannen
 * @since 1.0
 */
class TestExecutionListenersTests {

  @Test
  void defaultListeners() {
    List<Class<?>> expected = List.of(//
            WebMockTestExecutionListener.class,
            DirtiesContextBeforeModesTestExecutionListener.class,//
            ApplicationEventsTestExecutionListener.class,//
            BeanOverrideTestExecutionListener.class,//
            DependencyInjectionTestExecutionListener.class,//
            DirtiesContextTestExecutionListener.class,//
            CommonCachesTestExecutionListener.class, //
            TransactionalTestExecutionListener.class,//
            SqlScriptsTestExecutionListener.class,//
            EventPublishingTestExecutionListener.class,//
            MockitoResetTestExecutionListener.class//
    );
    assertRegisteredListeners(DefaultListenersTestCase.class, expected);
  }

  @Test
  void defaultListenersMergedWithCustomListenerPrepended() {
    List<Class<?>> expected = List.of(//
            QuuxTestExecutionListener.class,//
            WebMockTestExecutionListener.class,
            DirtiesContextBeforeModesTestExecutionListener.class,//
            ApplicationEventsTestExecutionListener.class,//
            BeanOverrideTestExecutionListener.class,//
            DependencyInjectionTestExecutionListener.class,//
            DirtiesContextTestExecutionListener.class,//
            CommonCachesTestExecutionListener.class, //
            TransactionalTestExecutionListener.class,//
            SqlScriptsTestExecutionListener.class,//
            EventPublishingTestExecutionListener.class,//
            MockitoResetTestExecutionListener.class//
    );
    assertRegisteredListeners(MergedDefaultListenersWithCustomListenerPrependedTestCase.class, expected);
  }

  @Test
  void defaultListenersMergedWithCustomListenerAppended() {
    List<Class<?>> expected = List.of(//
            WebMockTestExecutionListener.class,
            DirtiesContextBeforeModesTestExecutionListener.class,//
            ApplicationEventsTestExecutionListener.class,//
            BeanOverrideTestExecutionListener.class,//
            DependencyInjectionTestExecutionListener.class,//
            DirtiesContextTestExecutionListener.class,//
            CommonCachesTestExecutionListener.class, //
            TransactionalTestExecutionListener.class,
            SqlScriptsTestExecutionListener.class,//
            EventPublishingTestExecutionListener.class,//
            MockitoResetTestExecutionListener.class,//
            BazTestExecutionListener.class//
    );
    assertRegisteredListeners(MergedDefaultListenersWithCustomListenerAppendedTestCase.class, expected);
  }

  @Test
  void defaultListenersMergedWithCustomListenerInserted() {
    List<Class<?>> expected = List.of(//
            WebMockTestExecutionListener.class,
            DirtiesContextBeforeModesTestExecutionListener.class,//
            ApplicationEventsTestExecutionListener.class,//
            BeanOverrideTestExecutionListener.class,//
            DependencyInjectionTestExecutionListener.class,//
            BarTestExecutionListener.class,//
            DirtiesContextTestExecutionListener.class,//
            CommonCachesTestExecutionListener.class, //
            TransactionalTestExecutionListener.class,//
            SqlScriptsTestExecutionListener.class,//
            EventPublishingTestExecutionListener.class,//
            MockitoResetTestExecutionListener.class//
    );
    assertRegisteredListeners(MergedDefaultListenersWithCustomListenerInsertedTestCase.class, expected);
  }

  @Test
  void nonInheritedDefaultListeners() {
    assertRegisteredListeners(NonInheritedDefaultListenersTestCase.class, List.of(QuuxTestExecutionListener.class));
  }

  @Test
  void inheritedDefaultListeners() {
    assertRegisteredListeners(InheritedDefaultListenersTestCase.class, List.of(QuuxTestExecutionListener.class));
    assertRegisteredListeners(SubInheritedDefaultListenersTestCase.class, List.of(QuuxTestExecutionListener.class));
    assertRegisteredListeners(SubSubInheritedDefaultListenersTestCase.class,
            List.of(QuuxTestExecutionListener.class, EnigmaTestExecutionListener.class));
  }

  @Test
  void customListeners() {
    assertNumRegisteredListeners(ExplicitListenersTestCase.class, 3);
  }

  @Test
  void customListenersDeclaredOnInterface() {
    assertRegisteredListeners(ExplicitListenersOnTestInterfaceTestCase.class,
            List.of(FooTestExecutionListener.class, BarTestExecutionListener.class));
  }

  @Test
  void nonInheritedListeners() {
    assertNumRegisteredListeners(NonInheritedListenersTestCase.class, 1);
  }

  @Test
  void inheritedListeners() {
    assertNumRegisteredListeners(InheritedListenersTestCase.class, 4);
  }

  @Test
  void customListenersRegisteredViaMetaAnnotation() {
    assertNumRegisteredListeners(MetaTestCase.class, 3);
  }

  @Test
  void nonInheritedListenersRegisteredViaMetaAnnotation() {
    assertNumRegisteredListeners(MetaNonInheritedListenersTestCase.class, 1);
  }

  @Test
  void inheritedListenersRegisteredViaMetaAnnotation() {
    assertNumRegisteredListeners(MetaInheritedListenersTestCase.class, 4);
  }

  @Test
  void customListenersRegisteredViaMetaAnnotationWithOverrides() {
    assertNumRegisteredListeners(MetaWithOverridesTestCase.class, 3);
  }

  @Test
  void customsListenersRegisteredViaMetaAnnotationWithInheritedListenersWithOverrides() {
    assertNumRegisteredListeners(MetaInheritedListenersWithOverridesTestCase.class, 5);
  }

  @Test
  void customListenersRegisteredViaMetaAnnotationWithNonInheritedListenersWithOverrides() {
    assertNumRegisteredListeners(MetaNonInheritedListenersWithOverridesTestCase.class, 8);
  }

  @Test
  void listenersAndValueAttributesDeclared() {
    assertThatExceptionOfType(AnnotationConfigurationException.class).isThrownBy(() ->
            new TestContextManager(DuplicateListenersConfigTestCase.class));
  }

  private List<Class<?>> classes(TestContextManager testContextManager) {
    return testContextManager.getTestExecutionListeners().stream().map(Object::getClass).collect(toList());
  }

  private List<String> names(List<Class<?>> classes) {
    return classes.stream().map(Class::getSimpleName).toList();
  }

  private void assertRegisteredListeners(Class<?> testClass, List<Class<?>> expected) {
    TestContextManager testContextManager = new TestContextManager(testClass);
    assertThat(names(classes(testContextManager))).as("TELs registered for " + testClass.getSimpleName()).isEqualTo(names(expected));
  }

  private void assertNumRegisteredListeners(Class<?> testClass, int expected) {
    TestContextManager testContextManager = new TestContextManager(testClass);
    assertThat(testContextManager.getTestExecutionListeners()).as("Num registered TELs for " + testClass).hasSize(expected);
  }

  // -------------------------------------------------------------------

  static class DefaultListenersTestCase {
  }

  @TestExecutionListeners(
          listeners = { QuuxTestExecutionListener.class, DependencyInjectionTestExecutionListener.class },
          mergeMode = MERGE_WITH_DEFAULTS)
  static class MergedDefaultListenersWithCustomListenerPrependedTestCase {
  }

  @TestExecutionListeners(listeners = BazTestExecutionListener.class, mergeMode = MERGE_WITH_DEFAULTS)
  static class MergedDefaultListenersWithCustomListenerAppendedTestCase {
  }

  @TestExecutionListeners(listeners = BarTestExecutionListener.class, mergeMode = MERGE_WITH_DEFAULTS)
  static class MergedDefaultListenersWithCustomListenerInsertedTestCase {
  }

  @TestExecutionListeners(QuuxTestExecutionListener.class)
  static class InheritedDefaultListenersTestCase extends DefaultListenersTestCase {
  }

  static class SubInheritedDefaultListenersTestCase extends InheritedDefaultListenersTestCase {
  }

  @TestExecutionListeners(EnigmaTestExecutionListener.class)
  static class SubSubInheritedDefaultListenersTestCase extends SubInheritedDefaultListenersTestCase {
  }

  @TestExecutionListeners(listeners = QuuxTestExecutionListener.class, inheritListeners = false)
  static class NonInheritedDefaultListenersTestCase extends InheritedDefaultListenersTestCase {
  }

  @TestExecutionListeners(
          { FooTestExecutionListener.class, BarTestExecutionListener.class, BazTestExecutionListener.class })
  static class ExplicitListenersTestCase {
  }

  @TestExecutionListeners(QuuxTestExecutionListener.class)
  static class InheritedListenersTestCase extends ExplicitListenersTestCase {
  }

  @TestExecutionListeners(listeners = QuuxTestExecutionListener.class, inheritListeners = false)
  static class NonInheritedListenersTestCase extends InheritedListenersTestCase {
  }

  @TestExecutionListeners({ FooTestExecutionListener.class, BarTestExecutionListener.class })
  interface ExplicitListenersTestInterface {
  }

  static class ExplicitListenersOnTestInterfaceTestCase implements ExplicitListenersTestInterface {
  }

  @TestExecutionListeners(listeners = FooTestExecutionListener.class, value = BarTestExecutionListener.class)
  static class DuplicateListenersConfigTestCase {
  }

  @TestExecutionListeners({
          FooTestExecutionListener.class,
          BarTestExecutionListener.class,
          BazTestExecutionListener.class
  })
  @Retention(RetentionPolicy.RUNTIME)
  @interface MetaListeners {
  }

  @TestExecutionListeners(QuuxTestExecutionListener.class)
  @Retention(RetentionPolicy.RUNTIME)
  @interface MetaInheritedListeners {
  }

  @TestExecutionListeners(listeners = QuuxTestExecutionListener.class, inheritListeners = false)
  @Retention(RetentionPolicy.RUNTIME)
  @interface MetaNonInheritedListeners {
  }

  @TestExecutionListeners
  @Retention(RetentionPolicy.RUNTIME)
  @interface MetaListenersWithOverrides {

    @AliasFor(annotation = TestExecutionListeners.class)
    Class<? extends TestExecutionListener>[] listeners() default
            { FooTestExecutionListener.class, BarTestExecutionListener.class };
  }

  @TestExecutionListeners
  @Retention(RetentionPolicy.RUNTIME)
  @interface MetaInheritedListenersWithOverrides {

    @AliasFor(annotation = TestExecutionListeners.class)
    Class<? extends TestExecutionListener>[] listeners() default QuuxTestExecutionListener.class;

    @AliasFor(annotation = TestExecutionListeners.class)
    boolean inheritListeners() default true;
  }

  @TestExecutionListeners
  @Retention(RetentionPolicy.RUNTIME)
  @interface MetaNonInheritedListenersWithOverrides {

    @AliasFor(annotation = TestExecutionListeners.class)
    Class<? extends TestExecutionListener>[] listeners() default QuuxTestExecutionListener.class;

    @AliasFor(annotation = TestExecutionListeners.class)
    boolean inheritListeners() default false;
  }

  @MetaListeners
  static class MetaTestCase {
  }

  @MetaInheritedListeners
  static class MetaInheritedListenersTestCase extends MetaTestCase {
  }

  @MetaNonInheritedListeners
  static class MetaNonInheritedListenersTestCase extends MetaInheritedListenersTestCase {
  }

  @MetaListenersWithOverrides(listeners = {
          FooTestExecutionListener.class,
          BarTestExecutionListener.class,
          BazTestExecutionListener.class
  })
  static class MetaWithOverridesTestCase {
  }

  @MetaInheritedListenersWithOverrides(listeners = { FooTestExecutionListener.class, BarTestExecutionListener.class })
  static class MetaInheritedListenersWithOverridesTestCase extends MetaWithOverridesTestCase {
  }

  @MetaNonInheritedListenersWithOverrides(listeners = {
          FooTestExecutionListener.class,
          BarTestExecutionListener.class,
          BazTestExecutionListener.class
  }, inheritListeners = true)
  static class MetaNonInheritedListenersWithOverridesTestCase extends MetaInheritedListenersWithOverridesTestCase {
  }

  static class FooTestExecutionListener extends AbstractTestExecutionListener {
  }

  static class BarTestExecutionListener extends AbstractTestExecutionListener {

    @Override
    public int getOrder() {
      return 2250;
    }
  }

  static class BazTestExecutionListener extends AbstractTestExecutionListener {

    @Override
    public int getOrder() {
      return Ordered.LOWEST_PRECEDENCE;
    }
  }

  static class QuuxTestExecutionListener extends AbstractTestExecutionListener {

    @Override
    public int getOrder() {
      return Ordered.HIGHEST_PRECEDENCE;
    }
  }

  static class EnigmaTestExecutionListener extends AbstractTestExecutionListener {
  }

}
