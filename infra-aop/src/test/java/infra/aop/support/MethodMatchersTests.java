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

package infra.aop.support;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import infra.aop.MethodMatcher;
import infra.aop.IntroductionAwareMethodMatcher;
import infra.aop.ClassFilter;
import infra.aop.framework.DefaultMethodInvocation;
import infra.beans.testfixture.beans.IOther;
import infra.beans.testfixture.beans.ITestBean;
import infra.beans.testfixture.beans.TestBean;
import infra.core.testfixture.io.SerializationTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * @author Juergen Hoeller
 * @author Chris Beams
 */
public class MethodMatchersTests {

  private final static Method TEST_METHOD = mock(Method.class);

  private final Method EXCEPTION_GETMESSAGE;

  private final Method ITESTBEAN_SETAGE;

  private final Method ITESTBEAN_GETAGE;

  private final Method IOTHER_ABSQUATULATE;

  public MethodMatchersTests() throws Exception {
    EXCEPTION_GETMESSAGE = Exception.class.getMethod("getMessage");
    ITESTBEAN_GETAGE = ITestBean.class.getMethod("getAge");
    ITESTBEAN_SETAGE = ITestBean.class.getMethod("setAge", int.class);
    IOTHER_ABSQUATULATE = IOther.class.getMethod("absquatulate");
  }

  @Test
  public void testDefaultMatchesAll() throws Exception {
    MethodMatcher defaultMm = MethodMatcher.TRUE;
    assertThat(defaultMm.matches(EXCEPTION_GETMESSAGE, Exception.class)).isTrue();
    assertThat(defaultMm.matches(ITESTBEAN_SETAGE, TestBean.class)).isTrue();
  }

  @Test
  public void testMethodMatcherTrueSerializable() throws Exception {
    assertThat(MethodMatcher.TRUE).isSameAs(SerializationTestUtils.serializeAndDeserialize(MethodMatcher.TRUE));
  }

  @Test
  public void testSingle() throws Exception {
    MethodMatcher defaultMm = MethodMatcher.TRUE;
    assertThat(defaultMm.matches(EXCEPTION_GETMESSAGE, Exception.class)).isTrue();
    assertThat(defaultMm.matches(ITESTBEAN_SETAGE, TestBean.class)).isTrue();
    defaultMm = MethodMatcher.intersection(defaultMm, new StartsWithMatcher("get"));

    assertThat(defaultMm.matches(EXCEPTION_GETMESSAGE, Exception.class)).isTrue();
    assertThat(defaultMm.matches(ITESTBEAN_SETAGE, TestBean.class)).isFalse();
  }

  @Test
  public void testDynamicAndStaticMethodMatcherIntersection() throws Exception {
    MethodMatcher mm1 = MethodMatcher.TRUE;
    MethodMatcher mm2 = new TestDynamicMethodMatcherWhichMatches();
    MethodMatcher intersection = MethodMatcher.intersection(mm1, mm2);
    assertThat(intersection.isRuntime()).as("Intersection is a dynamic matcher").isTrue();
    assertThat(intersection.matches(ITESTBEAN_SETAGE, TestBean.class)).as("2Matched setAge method").isTrue();

    DefaultMethodInvocation defaultMethodInvocation = new DefaultMethodInvocation(
            null, new TestBean(), ITESTBEAN_SETAGE, TestBean.class, new Object[] { 5 }, new MethodInterceptor[0]);

    assertThat(intersection.matches(defaultMethodInvocation)).as("3Matched setAge method").isTrue();
    // Knock out dynamic part
    intersection = MethodMatcher.intersection(intersection, new TestDynamicMethodMatcherWhichDoesNotMatch());
    assertThat(intersection.isRuntime()).as("Intersection is a dynamic matcher").isTrue();
    assertThat(intersection.matches(ITESTBEAN_SETAGE, TestBean.class)).as("2Matched setAge method").isTrue();
    assertThat(intersection.matches(defaultMethodInvocation)).as("3 - not Matched setAge method").isFalse();
  }

  @Test
  public void testStaticMethodMatcherUnion() throws Exception {
    MethodMatcher getterMatcher = new StartsWithMatcher("get");
    MethodMatcher setterMatcher = new StartsWithMatcher("set");
    MethodMatcher union = MethodMatcher.union(getterMatcher, setterMatcher);

    assertThat(union.isRuntime()).as("Union is a static matcher").isFalse();
    assertThat(union.matches(ITESTBEAN_SETAGE, TestBean.class)).as("Matched setAge method").isTrue();
    assertThat(union.matches(ITESTBEAN_GETAGE, TestBean.class)).as("Matched getAge method").isTrue();
    assertThat(union.matches(IOTHER_ABSQUATULATE, TestBean.class)).as("Didn't matched absquatulate method").isFalse();
  }

  @Test
  void classFilterAwareAndIntroductionAwareCombinatorsRespectTheirFilters() throws Exception {
    MethodMatcher getter = new StartsWithMatcher("get");
    MethodMatcher setter = new StartsWithMatcher("set");
    ClassFilter onlyTestBean = clazz -> clazz == TestBean.class;
    ClassFilter never = clazz -> false;

    MethodMatcher filtered = MethodMatcher.union(getter, onlyTestBean, setter, never);
    assertThat(MethodMatcher.matches(filtered, ITESTBEAN_GETAGE, TestBean.class, false)).isTrue();
    assertThat(filtered.matches(ITESTBEAN_SETAGE, TestBean.class)).isFalse();
    assertThat(filtered.matches(ITESTBEAN_GETAGE, String.class)).isFalse();
    assertThat(filtered).isNotEqualTo(MethodMatcher.union(getter, setter));

    IntroductionAwareMethodMatcher aware = new IntroductionAwareMethodMatcher() {
      @Override
      public boolean matches(Method method, Class<?> targetClass, boolean hasIntroductions) {
        return hasIntroductions;
      }

      @Override
      public boolean matches(Method method, Class<?> targetClass) {
        return false;
      }

      @Override
      public boolean isRuntime() {
        return false;
      }

      @Override
      public boolean matches(MethodInvocation invocation) {
        return false;
      }
    };
    MethodMatcher awareUnion = MethodMatcher.union(aware, getter);
    assertThat(MethodMatcher.matches(awareUnion, ITESTBEAN_GETAGE, TestBean.class, true)).isTrue();
    assertThat(MethodMatcher.matches(awareUnion, ITESTBEAN_GETAGE, TestBean.class, false)).isTrue();
    assertThat(MethodMatcher.matches(awareUnion, ITESTBEAN_SETAGE, TestBean.class, false)).isFalse();

    MethodMatcher filteredAwareUnion = MethodMatcher.union(aware, onlyTestBean, getter, ClassFilter.TRUE);
    assertThat(MethodMatcher.matches(filteredAwareUnion, ITESTBEAN_SETAGE, TestBean.class, true)).isTrue();
    assertThat(MethodMatcher.matches(filteredAwareUnion, ITESTBEAN_SETAGE, String.class, true)).isFalse();
    assertThat(MethodMatcher.matches(filteredAwareUnion, ITESTBEAN_GETAGE, String.class, false)).isTrue();

    MethodMatcher awareIntersection = MethodMatcher.intersection(aware, getter);
    assertThat(MethodMatcher.matches(awareIntersection, ITESTBEAN_GETAGE, TestBean.class, true)).isTrue();
    assertThat(MethodMatcher.matches(awareIntersection, ITESTBEAN_GETAGE, TestBean.class, false)).isFalse();
    assertThat(MethodMatcher.matches(awareIntersection, ITESTBEAN_SETAGE, TestBean.class, true)).isFalse();
  }

  @Test
  void staticMatchersRejectRuntimeInvocationMatching() {
    var matcher = new StartsWithMatcher("get");
    assertThat(matcher.isRuntime()).isFalse();
    assertThat(matcher.matches(ITESTBEAN_GETAGE, TestBean.class)).isTrue();
    assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> matcher.matches(mock(MethodInvocation.class)))
            .withMessage("Illegal MethodMatcher usage");
  }

  @Test
  void combinesAndNegatesRuntimeResults() {
    var first = mock(MethodMatcher.class);
    var second = mock(MethodMatcher.class);
    var invocation = mock(MethodInvocation.class);
    given(first.isRuntime()).willReturn(true);
    given(second.matches(invocation)).willReturn(true);

    MethodMatcher union = MethodMatcher.union(first, second);
    assertThat(union.isRuntime()).isTrue();
    assertThat(union.matches(invocation)).isTrue();

    MethodMatcher negate = MethodMatcher.negate(union);
    assertThat(negate.isRuntime()).isTrue();
    assertThat(negate.matches(invocation)).isFalse();
  }

  @Test
  void composedMatchersCompareTheirOperandsAndClassFilters() {
    MethodMatcher getter = new StartsWithMatcher("get");
    MethodMatcher setter = new StartsWithMatcher("set");
    MethodMatcher union = MethodMatcher.union(getter, setter);
    MethodMatcher filtered = MethodMatcher.union(getter, ClassFilter.TRUE, setter, ClassFilter.TRUE);
    MethodMatcher equivalent = MethodMatcher.union(getter, ClassFilter.TRUE, setter, ClassFilter.TRUE);
    MethodMatcher intersection = MethodMatcher.intersection(getter, setter);

    assertThat(filtered.equals(filtered)).isTrue();
    assertThat(filtered).isEqualTo(equivalent).hasSameHashCodeAs(equivalent)
            .isEqualTo(union).hasSameHashCodeAs(union)
            .isNotEqualTo(MethodMatcher.union(getter, ClassFilter.TRUE, setter, type -> false));
    assertThat(filtered.toString()).contains(getter.toString(), setter.toString(), ClassFilter.TRUE.toString());
    assertThat(union.equals(union)).isTrue();
    assertThat(union.toString()).contains(getter.toString(), setter.toString());
    assertThat(intersection.equals(intersection)).isTrue();
    var sameIntersection = MethodMatcher.intersection(getter, setter);
    assertThat(intersection).isEqualTo(sameIntersection).hasSameHashCodeAs(sameIntersection).isNotEqualTo(union);
    assertThat(intersection.toString()).contains(getter.toString(), setter.toString());
  }

  @Test
  public void testUnionEquals() {
    MethodMatcher first = MethodMatcher.union(MethodMatcher.TRUE, MethodMatcher.TRUE);
    MethodMatcher second = new ComposablePointcut(MethodMatcher.TRUE).union(new ComposablePointcut(MethodMatcher.TRUE)).getMethodMatcher();
    assertThat(first.equals(second)).isTrue();
    assertThat(second.equals(first)).isTrue();
  }

  @Test
  void negateMethodMatcher() {
    MethodMatcher getterMatcher = new StartsWithMatcher("get");
    MethodMatcher negate = MethodMatcher.negate(getterMatcher);
    assertThat(negate.matches(ITESTBEAN_SETAGE, int.class)).isTrue();
  }

  @Test
  void negateTrueMethodMatcher() {
    MethodMatcher negate = MethodMatcher.negate(MethodMatcher.TRUE);
    assertThat(negate.matches(TEST_METHOD, String.class)).isFalse();
    assertThat(negate.matches(TEST_METHOD, Object.class)).isFalse();
    assertThat(negate.matches(TEST_METHOD, Integer.class)).isFalse();
  }

  @Test
  void negateTrueMethodMatcherAppliedTwice() {
    MethodMatcher negate = MethodMatcher.negate(MethodMatcher.negate(MethodMatcher.TRUE));
    assertThat(negate.matches(TEST_METHOD, String.class)).isTrue();
    assertThat(negate.matches(TEST_METHOD, Object.class)).isTrue();
    assertThat(negate.matches(TEST_METHOD, Integer.class)).isTrue();
  }

  @Test
  void negateIsNotEqualsToOriginalMatcher() {
    MethodMatcher original = MethodMatcher.TRUE;
    MethodMatcher negate = MethodMatcher.negate(original);
    assertThat(original).isNotEqualTo(negate);
  }

  @Test
  void negateOnSameMatcherIsEquals() {
    MethodMatcher original = MethodMatcher.TRUE;
    MethodMatcher first = MethodMatcher.negate(original);
    MethodMatcher second = MethodMatcher.negate(original);
    assertThat(first).isEqualTo(second);
  }

  @Test
  void negateHasNotSameHashCodeAsOriginalMatcher() {
    MethodMatcher original = MethodMatcher.TRUE;
    MethodMatcher negate = MethodMatcher.negate(original);
    assertThat(original).doesNotHaveSameHashCodeAs(negate);
  }

  @Test
  void negateOnSameMatcherHasSameHashCode() {
    MethodMatcher original = MethodMatcher.TRUE;
    MethodMatcher first = MethodMatcher.negate(original);
    MethodMatcher second = MethodMatcher.negate(original);
    assertThat(first).hasSameHashCodeAs(second);
  }

  @Test
  void toStringIncludesRepresentationOfOriginalMatcher() {
    MethodMatcher original = MethodMatcher.TRUE;
    assertThat(MethodMatcher.negate(original)).hasToString("Negate " + original);
  }

  public static class StartsWithMatcher extends StaticMethodMatcher {

    private final String prefix;

    public StartsWithMatcher(String s) {
      this.prefix = s;
    }

    @Override
    public boolean matches(Method m, @Nullable Class<?> targetClass) {
      return m.getName().startsWith(prefix);
    }
  }

  private static class TestDynamicMethodMatcherWhichMatches extends DynamicMethodMatcher {

    @Override
    public boolean matches(MethodInvocation invocation) {
      return true;
    }
  }

  private static class TestDynamicMethodMatcherWhichDoesNotMatch extends DynamicMethodMatcher {

    @Override
    public boolean matches(MethodInvocation invocation) {
      return false;
    }
  }

}
