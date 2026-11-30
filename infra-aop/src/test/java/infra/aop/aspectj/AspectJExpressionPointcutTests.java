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

package infra.aop.aspectj;

import org.aopalliance.intercept.MethodInterceptor;
import org.aopalliance.intercept.MethodInvocation;
import org.aspectj.weaver.reflect.ReflectionWorld.ReflectionWorldException;
import org.aspectj.weaver.tools.JoinPointMatch;
import org.aspectj.weaver.tools.MatchingContext;
import org.aspectj.weaver.tools.PointcutExpression;
import org.aspectj.weaver.tools.ShadowMatch;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import infra.aop.ClassFilter;
import infra.aop.MethodMatcher;
import infra.aop.Pointcut;
import infra.aop.framework.DefaultMethodInvocation;
import infra.aop.framework.ProxyFactory;
import infra.aop.support.DefaultPointcutAdvisor;
import infra.beans.testfixture.beans.IOther;
import infra.beans.testfixture.beans.ITestBean;
import infra.beans.testfixture.beans.TestBean;
import infra.beans.testfixture.beans.subpkg.DeepBean;
import test.annotation.EmptyInfraAnnotation;
import test.annotation.transaction.Tx;

import static infra.aop.InterceptorChainFactory.EMPTY_INTERCEPTOR;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/**
 * @author Rob Harrop
 * @author Rod Johnson
 * @author Chris Beams
 */
public class AspectJExpressionPointcutTests {

  private Method getAge;

  private Method setAge;

  private Method setSomeNumber;

  private final Map<String, Method> methodsOnHasGeneric = new HashMap<>();

  @BeforeEach
  void setup() throws NoSuchMethodException {
    getAge = TestBean.class.getMethod("getAge");
    setAge = TestBean.class.getMethod("setAge", int.class);
    setSomeNumber = TestBean.class.getMethod("setSomeNumber", Number.class);

    // Assumes no overloading
    for (Method method : HasGeneric.class.getMethods()) {
      methodsOnHasGeneric.put(method.getName(), method);
    }
  }

  @Test
  void testMatchExplicit() {
    String expression = "execution(int infra.beans.testfixture.beans.TestBean.getAge())";

    Pointcut pointcut = getPointcut(expression);
    ClassFilter classFilter = pointcut.getClassFilter();
    MethodMatcher methodMatcher = pointcut.getMethodMatcher();

    assertMatchesTestBeanClass(classFilter);

    // not currently testable in a reliable fashion
    //assertDoesNotMatchStringClass(classFilter);

    assertThat(methodMatcher.isRuntime()).as("Should not be a runtime match").isFalse();
    assertMatchesGetAge(methodMatcher);
    assertThat(methodMatcher.matches(setAge, TestBean.class)).as("Expression should match setAge() method").isFalse();
  }

  @Test
  void testMatchWithTypePattern() {
    String expression = "execution(* *..TestBean.*Age(..))";

    Pointcut pointcut = getPointcut(expression);
    ClassFilter classFilter = pointcut.getClassFilter();
    MethodMatcher methodMatcher = pointcut.getMethodMatcher();

    assertMatchesTestBeanClass(classFilter);

    // not currently testable in a reliable fashion
    //assertDoesNotMatchStringClass(classFilter);

    assertThat(methodMatcher.isRuntime()).as("Should not be a runtime match").isFalse();
    assertMatchesGetAge(methodMatcher);
    assertThat(methodMatcher.matches(setAge, TestBean.class)).as("Expression should match setAge(int) method").isTrue();
  }

  @Test
  void testThis() throws SecurityException, NoSuchMethodException {
    testThisOrTarget("this");
  }

  @Test
  void testTarget() throws SecurityException, NoSuchMethodException {
    testThisOrTarget("target");
  }

  @Test
  void distinguishesProxyAndTargetTypesInRuntimeResidues() {
    var expression = getPointcut("this(java.io.Serializable) && target(java.lang.Cloneable)");
    var shadowMatch = expression.getPointcutExpression().matchesMethodExecution(getAge);

    assertThat(shadowMatch.maybeMatches()).isTrue();
    var walker = new RuntimeTestWalker(shadowMatch);
    assertThat(walker.testsSubtypeSensitiveVars()).isTrue();
    assertThat(walker.testThisInstanceOfResidue(String.class)).isTrue();
    assertThat(walker.testThisInstanceOfResidue(Object.class)).isFalse();
    assertThat(walker.testTargetInstanceOfResidue(int[].class)).isTrue();
    assertThat(walker.testTargetInstanceOfResidue(Object.class)).isFalse();
  }

  @Test
  void recognizesSubtypeSensitiveResiduesUnderDisjunctionAndNegation() {
    var expression = getPointcut("this(java.io.Serializable) || !target(java.lang.Cloneable)");
    var shadowMatch = expression.getPointcutExpression().matchesMethodExecution(getAge);

    assertThat(shadowMatch.maybeMatches()).isTrue();
    var walker = new RuntimeTestWalker(shadowMatch);
    assertThat(walker.testsSubtypeSensitiveVars()).isTrue();
    assertThat(walker.testThisInstanceOfResidue(String.class)).isTrue();
    assertThat(walker.testThisInstanceOfResidue(Object.class)).isFalse();
  }

  /**
   * This and target are equivalent. Really instanceof pointcuts.
   *
   * @param which this or target
   */
  private void testThisOrTarget(String which) throws SecurityException, NoSuchMethodException {
    String matchesTestBean = which + "(infra.beans.testfixture.beans.TestBean)";
    String matchesIOther = which + "(infra.beans.testfixture.beans.IOther)";
    AspectJExpressionPointcut testBeanPc = new AspectJExpressionPointcut();
    testBeanPc.setExpression(matchesTestBean);

    AspectJExpressionPointcut iOtherPc = new AspectJExpressionPointcut();
    iOtherPc.setExpression(matchesIOther);

    assertThat(testBeanPc.matches(TestBean.class)).isTrue();
    assertThat(testBeanPc.matches(getAge, TestBean.class)).isTrue();
    assertThat(iOtherPc.matches(OtherIOther.class.getMethod("absquatulate"), OtherIOther.class)).isTrue();
    assertThat(testBeanPc.matches(OtherIOther.class.getMethod("absquatulate"), OtherIOther.class)).isFalse();
  }

  @Test
  void testWithinRootPackage() throws SecurityException, NoSuchMethodException {
    testWithinPackage(false);
  }

  @Test
  void testWithinRootAndSubpackages() throws SecurityException, NoSuchMethodException {
    testWithinPackage(true);
  }

  private void testWithinPackage(boolean matchSubpackages) throws SecurityException, NoSuchMethodException {
    String withinBeansPackage = "within(infra.beans.testfixture.beans.";
    // Subpackages are matched by **
    if (matchSubpackages) {
      withinBeansPackage += ".";
    }
    withinBeansPackage = withinBeansPackage + "*)";
    AspectJExpressionPointcut withinBeansPc = new AspectJExpressionPointcut();
    withinBeansPc.setExpression(withinBeansPackage);

    assertThat(withinBeansPc.matches(TestBean.class)).isTrue();
    assertThat(withinBeansPc.matches(getAge, TestBean.class)).isTrue();
    assertThat(withinBeansPc.matches(DeepBean.class)).isEqualTo(matchSubpackages);
    assertThat(withinBeansPc.matches(
            DeepBean.class.getMethod("aMethod", String.class), DeepBean.class)).isEqualTo(matchSubpackages);
    assertThat(withinBeansPc.matches(String.class)).isFalse();
    assertThat(withinBeansPc.matches(OtherIOther.class.getMethod("absquatulate"), OtherIOther.class)).isFalse();
  }

  @Test
  void testFriendlyErrorOnNoLocationClassMatching() {
    AspectJExpressionPointcut pc = new AspectJExpressionPointcut();
    assertThatIllegalStateException()
            .isThrownBy(() -> pc.getClassFilter().matches(ITestBean.class))
            .withMessageContaining("expression");
  }

  @Test
  void testFriendlyErrorOnNoLocation2ArgMatching() {
    AspectJExpressionPointcut pc = new AspectJExpressionPointcut();
    assertThatIllegalStateException()
            .isThrownBy(() -> pc.getMethodMatcher().matches(getAge, ITestBean.class))
            .withMessageContaining("expression");
  }

  @Test
  void testFriendlyErrorOnNoLocation3ArgMatching() {
    AspectJExpressionPointcut pc = new AspectJExpressionPointcut();

    DefaultMethodInvocation invocation = new DefaultMethodInvocation(null, null, getAge, ITestBean.class, new Object[] {}, EMPTY_INTERCEPTOR);

    assertThatIllegalStateException().isThrownBy(() ->
                    pc.getMethodMatcher().matches(invocation))
            .withMessageContaining("expression");
  }

  @Test
  void testMatchWithArgs() {
    String expression = "execution(void infra.beans.testfixture.beans.TestBean.setSomeNumber(Number)) && args(Double)";

    Pointcut pointcut = getPointcut(expression);
    ClassFilter classFilter = pointcut.getClassFilter();
    MethodMatcher methodMatcher = pointcut.getMethodMatcher();

    assertMatchesTestBeanClass(classFilter);

    // not currently testable in a reliable fashion
    //assertDoesNotMatchStringClass(classFilter);

    DefaultMethodInvocation invocation = new DefaultMethodInvocation(
            null, new TestBean(), setSomeNumber, TestBean.class, new Object[] { 12D }, EMPTY_INTERCEPTOR);

    DefaultMethodInvocation invocation1 = new DefaultMethodInvocation(
            null, new TestBean(), setSomeNumber, TestBean.class, new Object[] { 11 }, EMPTY_INTERCEPTOR);

    assertThat(methodMatcher.matches(invocation)).as("Should match with setSomeNumber with Double input").isTrue();
    assertThat(methodMatcher.matches(invocation1)).as("Should not match setSomeNumber with Integer input").isFalse();
    assertThat(methodMatcher.matches(getAge, TestBean.class)).as("Should not match getAge").isFalse();
    assertThat(methodMatcher.isRuntime()).as("Should be a runtime match").isTrue();
  }

  @Test
  void testSimpleAdvice() {
    String expression = "execution(int infra.beans.testfixture.beans.TestBean.getAge())";
    CallCountingInterceptor interceptor = new CallCountingInterceptor();
    TestBean testBean = getAdvisedProxy(expression, interceptor);

    assertThat(interceptor.getCount()).as("Calls should be 0").isEqualTo(0);
    testBean.getAge();
    assertThat(interceptor.getCount()).as("Calls should be 1").isEqualTo(1);
    testBean.setAge(90);
    assertThat(interceptor.getCount()).as("Calls should still be 1").isEqualTo(1);
  }

  @Test
  void testDynamicMatchingProxy() {
    String expression = "execution(void infra.beans.testfixture.beans.TestBean.setSomeNumber(Number)) && args(Double)";
    CallCountingInterceptor interceptor = new CallCountingInterceptor();
    TestBean testBean = getAdvisedProxy(expression, interceptor);

    assertThat(interceptor.getCount()).as("Calls should be 0").isEqualTo(0);
    testBean.setSomeNumber(30D);
    assertThat(interceptor.getCount()).as("Calls should be 1").isEqualTo(1);

    testBean.setSomeNumber(90);
    assertThat(interceptor.getCount()).as("Calls should be 1").isEqualTo(1);
  }

  @Test
  void testInvalidExpression() {
    String expression = "execution(void infra.beans.testfixture.beans.TestBean.setSomeNumber(Number) && args(Double)";
    ClassFilter filter = getPointcut(expression).getClassFilter();
    assertThat(filter.matches(Object.class)).isFalse();
    assertThat(filter.matches(TestBean.class)).isFalse();
  }

  @Test
  void avoidsProxyingAnAlreadyWovenClassForAnAjcAspect() {
    AspectJExpressionPointcut pointcut = getPointcut("execution(* *(..))");
    pointcut.setPointcutDeclarationScope(WovenType.class);

    assertThat(pointcut.matches(WovenType.class)).isFalse();
    assertThat(pointcut.matches(TestBean.class)).isTrue();
  }

  @Test
  void fallsBackToTheTargetsClassLoaderWhenTheWeaverCannotResolveTheType() throws Exception {
    AspectJExpressionPointcut pointcut = getPointcut("execution(* getAge(..))");
    PointcutExpression expression = mock();
    given(expression.couldMatchJoinPointsInType(TestBean.class))
            .willThrow(new ReflectionWorldException("target invisible to the primary weaver"));
    installWeaverExpression(pointcut, expression);

    assertThat(pointcut.matches(TestBean.class)).isTrue();
  }

  @Test
  void fallsBackToTheTargetsClassLoaderWhenTheWeaverCannotResolveTheMethod() throws Exception {
    AspectJExpressionPointcut pointcut = getPointcut("args(Double)");
    PointcutExpression expression = mock();
    given(expression.matchesMethodExecution(setSomeNumber))
            .willThrow(new ReflectionWorldException("method invisible to the primary weaver"));
    installWeaverExpression(pointcut, expression);

    assertThat(pointcut.matches(setSomeNumber, TestBean.class)).isTrue();
    assertThat(pointcut.matches(new DefaultMethodInvocation(null, new TestBean(), setSomeNumber, TestBean.class,
            new Object[] { 1D }, EMPTY_INTERCEPTOR))).isTrue();
    assertThat(pointcut.matches(new DefaultMethodInvocation(null, new TestBean(), setSomeNumber, TestBean.class,
            new Object[] { 1 }, EMPTY_INTERCEPTOR))).isFalse();
  }

  @Test
  void cachesShadowMatchesAndDefensiveMatchesUseTheFallbackOnReflectionFailure() throws Exception {
    AspectJExpressionPointcut pointcut = getPointcut("execution(* getAge(..))");
    assertThat(pointcut.matches(getAge, TestBean.class)).isTrue();
    assertThat(pointcut.matches(getAge, TestBean.class)).isTrue();

    ShadowMatch primary = mock();
    ShadowMatch fallback = mock();
    JoinPointMatch joinPointMatch = mock();
    given(primary.alwaysMatches()).willReturn(false);
    given(primary.maybeMatches()).willReturn(true);
    given(primary.neverMatches()).willReturn(false);
    given(primary.matchesJoinPoint(null, null, new Object[0]))
            .willThrow(new ReflectionWorldException("primary unavailable"));
    given(fallback.matchesJoinPoint(null, null, new Object[0])).willReturn(joinPointMatch);

    Class<?> defensiveType = Arrays.stream(AspectJExpressionPointcut.class.getDeclaredClasses())
            .filter(type -> type.getSimpleName().equals("DefensiveShadowMatch"))
            .findFirst().orElseThrow();
    var constructor = defensiveType.getDeclaredConstructor(ShadowMatch.class, ShadowMatch.class);
    constructor.setAccessible(true);
    ShadowMatch defensive = (ShadowMatch) constructor.newInstance(primary, fallback);

    assertThat(defensive.alwaysMatches()).isFalse();
    assertThat(defensive.maybeMatches()).isTrue();
    assertThat(defensive.neverMatches()).isFalse();
    assertThat(defensive.matchesJoinPoint(null, null, new Object[0])).isSameAs(joinPointMatch);
    MatchingContext context = mock();
    defensive.setMatchingContext(context);
    verify(primary).setMatchingContext(context);
    verify(fallback).setMatchingContext(context);
  }

  @Test
  void unavailableFallbackDoesNotCreateAMatch() throws Exception {
    Method method = String.class.getMethod("length");
    AspectJExpressionPointcut pointcut = getPointcut("execution(* length(..))");
    PointcutExpression expression = mock();
    given(expression.couldMatchJoinPointsInType(String.class))
            .willThrow(new ReflectionWorldException("bootstrap type unavailable"));
    given(expression.matchesMethodExecution(method))
            .willThrow(new ReflectionWorldException("bootstrap method unavailable"));
    installWeaverExpression(pointcut, expression);

    assertThat(pointcut.matches(String.class)).isFalse();
    assertThat(pointcut.matches(method, String.class)).isFalse();
  }

  @Test
  void failedFallbackParsingIsTreatedAsNoMatch() throws Exception {
    AspectJExpressionPointcut pointcut = getPointcut("invalid pointcut");
    PointcutExpression expression = mock();
    given(expression.couldMatchJoinPointsInType(TestBean.class))
            .willThrow(new ReflectionWorldException("target invisible to the primary weaver"));
    installWeaverExpression(pointcut, expression);

    assertThat(pointcut.matches(TestBean.class)).isFalse();
  }

  @Test
  void unexpectedWeaverFailuresAreTreatedAsNonMatches() throws Exception {
    AspectJExpressionPointcut pointcut = getPointcut("execution(* getAge(..))");
    PointcutExpression expression = mock();
    given(expression.couldMatchJoinPointsInType(TestBean.class)).willThrow(new LinkageError("type"));
    given(expression.matchesMethodExecution(getAge)).willThrow(new LinkageError("method"));
    installWeaverExpression(pointcut, expression);

    assertThat(pointcut.matches(TestBean.class)).isFalse();
    assertThat(pointcut.matches(getAge, TestBean.class)).isFalse();
  }

  @Test
  void unconfiguredPointcutHasAnExplicitDescription() {
    assertThat(new AspectJExpressionPointcut().toString()).contains("<pointcut expression not set>");
  }

  private static void installWeaverExpression(AspectJExpressionPointcut pointcut, PointcutExpression expression) throws Exception {
    // Simulate a primary weaver using a loader that cannot see the target; the fallback still uses the real parser.
    var field = AspectJExpressionPointcut.class.getDeclaredField("pointcutExpression");
    field.setAccessible(true);
    field.set(pointcut, expression);
    ShadowMatchUtils.clearCache();
  }

  static class WovenType {

    static final Object ajc$marker = new Object();
  }

  @Test
  void constructorRejectsMismatchedPointcutParameters() {
    assertThatIllegalStateException().isThrownBy(() ->
            new AspectJExpressionPointcut(TestBean.class, new String[] { "value" }, new Class<?>[0]))
            .withMessageContaining("Number of pointcut parameter names");
  }

  @Test
  void pointcutSupportsParametersEqualityAndDescription() {
    AspectJExpressionPointcut first = new AspectJExpressionPointcut(
            TestBean.class, new String[] { "value" }, new Class<?>[] { String.class });
    first.setExpression("execution(* *(..)) && args(value)");
    AspectJExpressionPointcut second = new AspectJExpressionPointcut(
            TestBean.class, new String[] { "value" }, new Class<?>[] { String.class });
    second.setExpression("execution(* *(..)) && args(value)");

    assertThat(first).isEqualTo(second);
    assertThat(first.hashCode()).isEqualTo(second.hashCode());
    assertThat(first.toString()).contains(String.class.getName(), "value", "execution");
    assertThat(first.isRuntime()).isTrue();
  }

  @Test
  void methodMatchWithIntroductionsAcceptsMaybeMatch() throws Exception {
    AspectJExpressionPointcut pointcut = getPointcut("this(infra.beans.testfixture.beans.ITestBean)");
    Method method = ITestBean.class.getMethod("getAge");

    assertThat(pointcut.matches(method, TestBean.class, true)).isTrue();
    assertThat(pointcut.matches(method, TestBean.class, false)).isTrue();
  }

  private TestBean getAdvisedProxy(String pointcutExpression, CallCountingInterceptor interceptor) {
    TestBean target = new TestBean();

    AspectJExpressionPointcut pointcut = getPointcut(pointcutExpression);

    DefaultPointcutAdvisor advisor = new DefaultPointcutAdvisor();
    advisor.setAdvice(interceptor);
    advisor.setPointcut(pointcut);

    ProxyFactory pf = new ProxyFactory();
    pf.setTarget(target);
    pf.addAdvisor(advisor);

    return (TestBean) pf.getProxy();
  }

  private void assertMatchesGetAge(MethodMatcher methodMatcher) {
    assertThat(methodMatcher.matches(getAge, TestBean.class)).as("Expression should match getAge() method").isTrue();
  }

  private void assertMatchesTestBeanClass(ClassFilter classFilter) {
    assertThat(classFilter.matches(TestBean.class)).as("Expression should match TestBean class").isTrue();
  }

  @Test
  void testWithUnsupportedPointcutPrimitive() {
    String expression = "call(int infra.beans.testfixture.beans.TestBean.getAge())";
    assertThat(getPointcut(expression).getClassFilter().matches(Object.class)).isFalse();
  }

  @Test
  void testAndSubstitution() {
    AspectJExpressionPointcut pc = getPointcut("execution(* *(..)) and args(String)");
    String expr = pc.getPointcutExpression().getPointcutExpression();
    assertThat(expr).isEqualTo("execution(* *(..)) && args(String)");
  }

  @Test
  void beanPointcutEvaluatesClassAndInvocationMatching() throws Exception {
    AspectJExpressionPointcut pointcut = new AspectJExpressionPointcut() {
      @Override
      protected String getCurrentProxiedBeanName() {
        return "someName";
      }
    };
    pointcut.setExpression("bean(someName)");

    assertThat(pointcut.getClassFilter().matches(TestBean.class)).isTrue();
    assertThat(pointcut.matches(new DefaultMethodInvocation(null, new TestBean(), getAge,
            TestBean.class, new Object[0], EMPTY_INTERCEPTOR))).isTrue();
  }

  @Test
  void testMultipleAndSubstitutions() {
    AspectJExpressionPointcut pc = getPointcut("execution(* *(..)) and args(String) and this(Object)");
    String expr = pc.getPointcutExpression().getPointcutExpression();
    assertThat(expr).isEqualTo("execution(* *(..)) && args(String) && this(Object)");
  }

  private AspectJExpressionPointcut getPointcut(String expression) {
    AspectJExpressionPointcut pointcut = new AspectJExpressionPointcut();
    pointcut.setExpression(expression);
    return pointcut;
  }

  @Test
  void testMatchGenericArgument() {
    String expression = "execution(* set*(java.util.List<infra.beans.testfixture.beans.TestBean>) )";
    AspectJExpressionPointcut ajexp = new AspectJExpressionPointcut();
    ajexp.setExpression(expression);

    // TODO this will currently map, would be nice for optimization
    //assertTrue(ajexp.matches(HasGeneric.class));
    //assertFalse(ajexp.matches(TestBean.class));

    Method takesGenericList = methodsOnHasGeneric.get("setFriends");
    assertThat(ajexp.matches(takesGenericList, HasGeneric.class)).isTrue();
    assertThat(ajexp.matches(methodsOnHasGeneric.get("setEnemies"), HasGeneric.class)).isTrue();
    assertThat(ajexp.matches(methodsOnHasGeneric.get("setPartners"), HasGeneric.class)).isFalse();
    assertThat(ajexp.matches(methodsOnHasGeneric.get("setPhoneNumbers"), HasGeneric.class)).isFalse();

    assertThat(ajexp.matches(getAge, TestBean.class)).isFalse();
  }

  @Test
  void testMatchVarargs() throws Exception {

    @SuppressWarnings("unused")
    class MyTemplate {
      public int queryForInt(String sql, Object... params) {
        return 0;
      }
    }

    String expression = "execution(int *.*(String, Object...))";
    AspectJExpressionPointcut jdbcVarArgs = new AspectJExpressionPointcut();
    jdbcVarArgs.setExpression(expression);

    assertThat(jdbcVarArgs.matches(
            MyTemplate.class.getMethod("queryForInt", String.class, Object[].class),
            MyTemplate.class)).isTrue();

    Method takesGenericList = methodsOnHasGeneric.get("setFriends");
    assertThat(jdbcVarArgs.matches(takesGenericList, HasGeneric.class)).isFalse();
    assertThat(jdbcVarArgs.matches(methodsOnHasGeneric.get("setEnemies"), HasGeneric.class)).isFalse();
    assertThat(jdbcVarArgs.matches(methodsOnHasGeneric.get("setPartners"), HasGeneric.class)).isFalse();
    assertThat(jdbcVarArgs.matches(methodsOnHasGeneric.get("setPhoneNumbers"), HasGeneric.class)).isFalse();
    assertThat(jdbcVarArgs.matches(getAge, TestBean.class)).isFalse();
  }

  @Test
  void testMatchAnnotationOnClassWithAtWithin() throws Exception {
    String expression = "@within(test.annotation.transaction.Tx)";
    testMatchAnnotationOnClass(expression);
  }

  @Test
  void testMatchAnnotationOnClassWithoutBinding() throws Exception {
    String expression = "within(@test.annotation.transaction.Tx *)";
    testMatchAnnotationOnClass(expression);
  }

  @Test
  void testMatchAnnotationOnClassWithSubpackageWildcard() throws Exception {
    String expression = "within(@(test.annotation..*) *)";
    AspectJExpressionPointcut annotatedPc = testMatchAnnotationOnClass(expression);
    assertThat(annotatedPc.matches(TestBean.class.getMethod("setName", String.class), TestBean.class)).isFalse();
    assertThat(annotatedPc.matches(InfraAnnotated.class.getMethod("foo"), InfraAnnotated.class)).isTrue();

    expression = "within(@(test.annotation.transaction..*) *)";
    AspectJExpressionPointcut infraTxAnnotatedPc = testMatchAnnotationOnClass(expression);
    assertThat(infraTxAnnotatedPc.matches(InfraAnnotated.class.getMethod("foo"), InfraAnnotated.class)).isFalse();
  }

  @Test
  void testMatchAnnotationOnClassWithExactPackageWildcard() throws Exception {
    String expression = "within(@(test.annotation.transaction.*) *)";
    testMatchAnnotationOnClass(expression);
  }

  private AspectJExpressionPointcut testMatchAnnotationOnClass(String expression) throws Exception {
    AspectJExpressionPointcut ajexp = new AspectJExpressionPointcut();
    ajexp.setExpression(expression);

    assertThat(ajexp.matches(getAge, TestBean.class)).isFalse();
    assertThat(ajexp.matches(HasTransactionalAnnotation.class.getMethod("foo"), HasTransactionalAnnotation.class)).isTrue();
    assertThat(ajexp.matches(HasTransactionalAnnotation.class.getMethod("bar", String.class), HasTransactionalAnnotation.class)).isTrue();
    assertThat(ajexp.matches(BeanB.class.getMethod("setName", String.class), BeanB.class)).isTrue();
    assertThat(ajexp.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();
    return ajexp;
  }

  @Test
  void testAnnotationOnMethodWithFQN() throws Exception {
    String expression = "@annotation(test.annotation.transaction.Tx)";
    AspectJExpressionPointcut ajexp = new AspectJExpressionPointcut();
    ajexp.setExpression(expression);

    assertThat(ajexp.matches(getAge, TestBean.class)).isFalse();
    assertThat(ajexp.matches(HasTransactionalAnnotation.class.getMethod("foo"), HasTransactionalAnnotation.class)).isFalse();
    assertThat(ajexp.matches(HasTransactionalAnnotation.class.getMethod("bar", String.class), HasTransactionalAnnotation.class)).isFalse();
    assertThat(ajexp.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();
    assertThat(ajexp.matches(BeanA.class.getMethod("getAge"), BeanA.class)).isTrue();
    assertThat(ajexp.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();
  }

  @Test
  void testAnnotationOnCglibProxyMethod() throws Exception {
    String expression = "@annotation(test.annotation.transaction.Tx)";
    AspectJExpressionPointcut ajexp = new AspectJExpressionPointcut();
    ajexp.setExpression(expression);

    ProxyFactory factory = new ProxyFactory(new BeanA());
    factory.setProxyTargetClass(true);
    BeanA proxy = (BeanA) factory.getProxy();
    assertThat(ajexp.matches(BeanA.class.getMethod("getAge"), proxy.getClass())).isTrue();
  }

  @Test
  void testNotAnnotationOnCglibProxyMethod() throws Exception {
    String expression = "!@annotation(test.annotation.transaction.Tx)";
    AspectJExpressionPointcut ajexp = new AspectJExpressionPointcut();
    ajexp.setExpression(expression);

    ProxyFactory factory = new ProxyFactory(new BeanA());
    factory.setProxyTargetClass(true);
    BeanA proxy = (BeanA) factory.getProxy();
    assertThat(ajexp.matches(BeanA.class.getMethod("getAge"), proxy.getClass())).isFalse();
  }

  @Test
  void testAnnotationOnDynamicProxyMethod() throws Exception {
    String expression = "@annotation(test.annotation.transaction.Tx)";
    AspectJExpressionPointcut ajexp = new AspectJExpressionPointcut();
    ajexp.setExpression(expression);

    ProxyFactory factory = new ProxyFactory(new BeanA());
    factory.setProxyTargetClass(false);
    IBeanA proxy = (IBeanA) factory.getProxy();
    assertThat(ajexp.matches(IBeanA.class.getMethod("getAge"), proxy.getClass())).isTrue();
  }

  @Test
  void testNotAnnotationOnDynamicProxyMethod() throws Exception {
    String expression = "!@annotation(test.annotation.transaction.Tx)";
    AspectJExpressionPointcut ajexp = new AspectJExpressionPointcut();
    ajexp.setExpression(expression);

    ProxyFactory factory = new ProxyFactory(new BeanA());
    factory.setProxyTargetClass(false);
    IBeanA proxy = (IBeanA) factory.getProxy();
    assertThat(ajexp.matches(IBeanA.class.getMethod("getAge"), proxy.getClass())).isFalse();
  }

  @Test
  void testAnnotationOnMethodWithWildcard() throws Exception {
    String expression = "execution(@(test.annotation..*) * *(..))";
    AspectJExpressionPointcut anyMethodAnnotation = new AspectJExpressionPointcut();
    anyMethodAnnotation.setExpression(expression);

    assertThat(anyMethodAnnotation.matches(getAge, TestBean.class)).isFalse();
    assertThat(anyMethodAnnotation.matches(
            HasTransactionalAnnotation.class.getMethod("foo"), HasTransactionalAnnotation.class)).isFalse();
    assertThat(anyMethodAnnotation.matches(
            HasTransactionalAnnotation.class.getMethod("bar", String.class), HasTransactionalAnnotation.class)).isFalse();
    assertThat(anyMethodAnnotation.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();
    assertThat(anyMethodAnnotation.matches(BeanA.class.getMethod("getAge"), BeanA.class)).isTrue();
    assertThat(anyMethodAnnotation.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();
  }

  @Test
  void testAnnotationOnMethodArgumentsWithFQN() throws Exception {
    String expression = "@args(*, test.annotation.EmptyInfraAnnotation))";
    AspectJExpressionPointcut takesAnnotatedArgument2 = new AspectJExpressionPointcut();
    takesAnnotatedArgument2.setExpression(expression);

    assertThat(takesAnnotatedArgument2.matches(getAge, TestBean.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(
            HasTransactionalAnnotation.class.getMethod("foo"), HasTransactionalAnnotation.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(
            HasTransactionalAnnotation.class.getMethod("bar", String.class), HasTransactionalAnnotation.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(BeanA.class.getMethod("getAge"), BeanA.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();

    assertThat(takesAnnotatedArgument2.matches(
            ProcessesInfraAnnotatedParameters.class.getMethod("takesAnnotatedParameters", TestBean.class, InfraAnnotated.class),
            ProcessesInfraAnnotatedParameters.class)).isTrue();

    // True because it maybeMatches with potential argument subtypes
    assertThat(takesAnnotatedArgument2.matches(
            ProcessesInfraAnnotatedParameters.class.getMethod("takesNoAnnotatedParameters", TestBean.class, BeanA.class),
            ProcessesInfraAnnotatedParameters.class)).isTrue();

    Method method = ProcessesInfraAnnotatedParameters.class.getMethod("takesNoAnnotatedParameters", TestBean.class, BeanA.class);
    DefaultMethodInvocation invocation = new DefaultMethodInvocation(null, new TestBean(),
            method, ProcessesInfraAnnotatedParameters.class,
            new Object[] { new TestBean(), new BeanA() }, EMPTY_INTERCEPTOR);

    assertThat(takesAnnotatedArgument2.matches(invocation)).isFalse();

  }

  @Test
  void testAnnotationOnMethodArgumentsWithWildcards() throws Exception {
    String expression = "execution(* *(*, @(test..*) *))";
    AspectJExpressionPointcut takesAnnotatedArgument2 = new AspectJExpressionPointcut();
    takesAnnotatedArgument2.setExpression(expression);

    assertThat(takesAnnotatedArgument2.matches(getAge, TestBean.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(
            HasTransactionalAnnotation.class.getMethod("foo"), HasTransactionalAnnotation.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(
            HasTransactionalAnnotation.class.getMethod("bar", String.class), HasTransactionalAnnotation.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(BeanA.class.getMethod("getAge"), BeanA.class)).isFalse();
    assertThat(takesAnnotatedArgument2.matches(BeanA.class.getMethod("setName", String.class), BeanA.class)).isFalse();

    assertThat(takesAnnotatedArgument2.matches(
            ProcessesInfraAnnotatedParameters.class.getMethod("takesAnnotatedParameters", TestBean.class, InfraAnnotated.class),
            ProcessesInfraAnnotatedParameters.class)).isTrue();
    assertThat(takesAnnotatedArgument2.matches(
            ProcessesInfraAnnotatedParameters.class.getMethod("takesNoAnnotatedParameters", TestBean.class, BeanA.class),
            ProcessesInfraAnnotatedParameters.class)).isFalse();
  }

  public static class OtherIOther implements IOther {

    @Override
    public void absquatulate() {
      // Empty
    }
  }

  public static class HasGeneric {

    public void setFriends(List<TestBean> friends) {
    }

    public void setEnemies(List<TestBean> enemies) {
    }

    public void setPartners(List<?> partners) {
    }

    public void setPhoneNumbers(List<String> numbers) {
    }
  }

  public static class ProcessesInfraAnnotatedParameters {

    public void takesAnnotatedParameters(TestBean tb, InfraAnnotated sa) {
    }

    public void takesNoAnnotatedParameters(TestBean tb, BeanA tb3) {
    }
  }

  @Tx
  public static class HasTransactionalAnnotation {

    public void foo() {
    }

    public Object bar(String foo) {
      throw new UnsupportedOperationException();
    }
  }

  @EmptyInfraAnnotation
  public static class InfraAnnotated {

    public void foo() {
    }
  }

  interface IBeanA {

    @Tx
    int getAge();
  }

  static class BeanA implements IBeanA {

    @SuppressWarnings("unused")
    private String name;

    private int age;

    public void setName(String name) {
      this.name = name;
    }

    @Tx
    @Override
    public int getAge() {
      return age;
    }
  }

  @Tx
  static class BeanB {

    @SuppressWarnings("unused")
    private String name;

    public void setName(String name) {
      this.name = name;
    }
  }

}

class CallCountingInterceptor implements MethodInterceptor {

  private int count;

  @Override
  public Object invoke(MethodInvocation methodInvocation) throws Throwable {
    count++;
    return methodInvocation.proceed();
  }

  public int getCount() {
    return count;
  }

  public void reset() {
    this.count = 0;
  }

}
