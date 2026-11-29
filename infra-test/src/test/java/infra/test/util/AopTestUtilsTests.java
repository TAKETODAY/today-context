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

package infra.test.util;

import org.junit.jupiter.api.Test;

import infra.aop.framework.ProxyFactory;
import infra.aop.TargetSource;
import infra.aop.support.AopUtils;

import static infra.test.util.AopTestUtils.getTargetObject;
import static infra.test.util.AopTestUtils.getUltimateTargetObject;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link AopTestUtils}.
 *
 * @author Sam Brannen
 * @since 1.0
 */
class AopTestUtilsTests {

  private final FooImpl foo = new FooImpl();

  @Test
  void getTargetObjectForNull() {
    assertThatIllegalArgumentException().isThrownBy(() ->
            getTargetObject(null));
  }

  @Test
  void getTargetObjectForNonProxiedObject() {
    Foo target = getTargetObject(foo);
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getTargetObjectWrappedInSingleJdkDynamicProxy() {
    Foo target = getTargetObject(jdkProxy(foo));
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getTargetObjectWrappedInSingleCglibProxy() {
    Foo target = getTargetObject(cglibProxy(foo));
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getTargetObjectWrappedInDoubleJdkDynamicProxy() {
    Foo target = getTargetObject(jdkProxy(jdkProxy(foo)));
    assertThat(target).isNotSameAs(foo);
  }

  @Test
  void getTargetObjectWrappedInDoubleCglibProxy() {
    Foo target = getTargetObject(cglibProxy(cglibProxy(foo)));
    assertThat(target).isNotSameAs(foo);
  }

  @Test
  void getUltimateTargetObjectForNull() {
    assertThatIllegalArgumentException().isThrownBy(() ->
            getUltimateTargetObject(null));
  }

  @Test
  void getUltimateTargetObjectForNonProxiedObject() {
    Foo target = getUltimateTargetObject(foo);
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getUltimateTargetObjectWrappedInSingleJdkDynamicProxy() {
    Foo target = getUltimateTargetObject(jdkProxy(foo));
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getUltimateTargetObjectWrappedInSingleCglibProxy() {
    Foo target = getUltimateTargetObject(cglibProxy(foo));
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getUltimateTargetObjectWrappedInDoubleJdkDynamicProxy() {
    Foo target = getUltimateTargetObject(jdkProxy(jdkProxy(foo)));
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getUltimateTargetObjectWrappedInDoubleCglibProxy() {
    Foo target = getUltimateTargetObject(cglibProxy(cglibProxy(foo)));
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getUltimateTargetObjectWrappedInCglibProxyWrappedInJdkDynamicProxy() {
    Foo target = getUltimateTargetObject(jdkProxy(cglibProxy(foo)));
    assertThat(target).isSameAs(foo);
  }

  @Test
  void getUltimateTargetObjectWrappedInCglibProxyWrappedInDoubleJdkDynamicProxy() {
    Foo target = getUltimateTargetObject(jdkProxy(jdkProxy(cglibProxy(foo))));
    assertThat(target).isSameAs(foo);
  }

  private Foo jdkProxy(Foo foo) {
    ProxyFactory pf = new ProxyFactory();
    pf.setTarget(foo);
    pf.addInterface(Foo.class);
    Foo proxy = (Foo) pf.getProxy();
    assertThat(AopUtils.isJdkDynamicProxy(proxy)).as("Proxy is a JDK dynamic proxy").isTrue();
    assertThat(proxy).isInstanceOf(Foo.class);
    return proxy;
  }

  @Test
  void missingTargetReturnsOriginalProxy() throws Exception {
    TargetSource source = mock(TargetSource.class);
    org.mockito.BDDMockito.<Class<?>>given(source.getTargetClass()).willReturn(Foo.class);
    ProxyFactory factory = new ProxyFactory();
    factory.addInterface(Foo.class);
    factory.setTargetSource(source);
    Object proxy = factory.getProxy();
    assertThat(AopTestUtils.<Object>getTargetObject(proxy)).isSameAs(proxy);
    assertThat(AopTestUtils.<Object>getUltimateTargetObject(proxy)).isSameAs(proxy);
  }

  @Test
  void targetSourceFailureIsWrappedWithOriginalCause() throws Exception {
    TargetSource source = mock(TargetSource.class);
    org.mockito.BDDMockito.<Class<?>>given(source.getTargetClass()).willReturn(Foo.class);
    Exception failure = new Exception("target unavailable");
    given(source.getTarget()).willThrow(failure);
    ProxyFactory factory = new ProxyFactory();
    factory.addInterface(Foo.class);
    factory.setTargetSource(source);
    Object proxy = factory.getProxy();
    assertThatIllegalStateException().isThrownBy(() -> getTargetObject(proxy))
            .withMessage("Failed to unwrap proxied object").withCause(failure);
    assertThatIllegalStateException().isThrownBy(() -> getUltimateTargetObject(proxy))
            .withMessage("Failed to unwrap proxied object").withCause(failure);
  }

  @Test
  void opaqueProxyIsNotUnwrapped() {
    ProxyFactory factory = new ProxyFactory(foo);
    factory.setOpaque(true);
    Object proxy = factory.getProxy();
    assertThat(AopTestUtils.<Object>getTargetObject(proxy)).isSameAs(proxy);
    assertThat(AopTestUtils.<Object>getUltimateTargetObject(proxy)).isSameAs(proxy);
  }

  private Foo cglibProxy(Foo foo) {
    ProxyFactory pf = new ProxyFactory();
    pf.setTarget(foo);
    pf.setProxyTargetClass(true);
    Foo proxy = (Foo) pf.getProxy();
    assertThat(AopUtils.isCglibProxy(proxy)).as("Proxy is a CGLIB proxy").isTrue();
    assertThat(proxy).isInstanceOf(FooImpl.class);
    return proxy;
  }

  static interface Foo {
  }

  static class FooImpl implements Foo {
  }

}
