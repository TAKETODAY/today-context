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

package infra.jndi;

import org.junit.jupiter.api.Test;

import javax.naming.Context;
import javax.naming.NamingException;

import infra.beans.factory.support.StandardBeanFactory;
import infra.beans.testfixture.beans.DerivedTestBean;
import infra.beans.testfixture.beans.ITestBean;
import infra.beans.testfixture.beans.TestBean;
import infra.context.testfixture.jndi.ExpectedLookupTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * @author Rod Johnson
 * @author Juergen Hoeller
 * @author Chris Beams
 */
public class JndiObjectFactoryBeanTests {

  @Test
  void exposesMultipleProxyInterfacesBeforeAndAfterInitialization() throws Exception {
    var target = new TestBean("sample", 42);
    var factory = new JndiObjectFactoryBean();
    factory.setJndiName("sample");
    factory.setJndiTemplate(new ExpectedLookupTemplate("sample", target));
    factory.setProxyInterfaces(ITestBean.class, Comparable.class);

    assertThat(factory.getObjectType().getInterfaces()).contains(ITestBean.class, Comparable.class);

    factory.afterPropertiesSet();

    assertThat(factory.getObject()).isInstanceOf(ITestBean.class).isInstanceOf(Comparable.class);
    assertThat(((ITestBean) factory.getObject()).getName()).isEqualTo("sample");
    assertThat(factory.isSingleton()).isTrue();
  }

  @Test
  void infersProxyInterfacesFromTheLookedUpObject() throws Exception {
    var factory = new JndiObjectFactoryBean();
    factory.setJndiName("sample");
    factory.setJndiTemplate(new ExpectedLookupTemplate("sample", new TestBean("sample", 42)));
    factory.setCache(false);

    assertThat(factory.getObjectType()).isNull();

    factory.afterPropertiesSet();

    assertThat(factory.getObjectType()).isEqualTo(factory.getObject().getClass());
    assertThat(((ITestBean) factory.getObject()).getAge()).isEqualTo(42);
  }

  @Test
  void restoresTheThreadContextClassLoaderAfterUsingAFallback() throws Exception {
    var original = Thread.currentThread().getContextClassLoader();
    var supplied = new ClassLoader(original) { };
    var factory = new JndiObjectFactoryBean() {
      @Override
      protected Object lookup() throws NamingException {
        assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(supplied);
        throw new NamingException("sample is not bound");
      }
    };
    factory.setJndiName("sample");
    factory.setBeanClassLoader(supplied);
    factory.setDefaultObject("fallback");

    factory.afterPropertiesSet();

    assertThat(factory.getObject()).isEqualTo("fallback");
    assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(original);
  }

  @Test
  public void testNoJndiName() throws NamingException {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    assertThatIllegalArgumentException().isThrownBy(jof::afterPropertiesSet);
  }

  @Test
  public void testLookupWithFullNameAndResourceRefTrue() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    Object o = new Object();
    jof.setJndiTemplate(new ExpectedLookupTemplate("java:comp/env/foo", o));
    jof.setJndiName("java:comp/env/foo");
    jof.setResourceRef(true);
    jof.afterPropertiesSet();
    assertThat(jof.getObject() == o).isTrue();
  }

  @Test
  public void testLookupWithFullNameAndResourceRefFalse() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    Object o = new Object();
    jof.setJndiTemplate(new ExpectedLookupTemplate("java:comp/env/foo", o));
    jof.setJndiName("java:comp/env/foo");
    jof.setResourceRef(false);
    jof.afterPropertiesSet();
    assertThat(jof.getObject() == o).isTrue();
  }

  @Test
  public void testLookupWithSchemeNameAndResourceRefTrue() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    Object o = new Object();
    jof.setJndiTemplate(new ExpectedLookupTemplate("java:foo", o));
    jof.setJndiName("java:foo");
    jof.setResourceRef(true);
    jof.afterPropertiesSet();
    assertThat(jof.getObject() == o).isTrue();
  }

  @Test
  public void testLookupWithSchemeNameAndResourceRefFalse() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    Object o = new Object();
    jof.setJndiTemplate(new ExpectedLookupTemplate("java:foo", o));
    jof.setJndiName("java:foo");
    jof.setResourceRef(false);
    jof.afterPropertiesSet();
    assertThat(jof.getObject() == o).isTrue();
  }

  @Test
  public void testLookupWithShortNameAndResourceRefTrue() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    Object o = new Object();
    jof.setJndiTemplate(new ExpectedLookupTemplate("java:comp/env/foo", o));
    jof.setJndiName("foo");
    jof.setResourceRef(true);
    jof.afterPropertiesSet();
    assertThat(jof.getObject() == o).isTrue();
  }

  @Test
  public void testLookupWithShortNameAndResourceRefFalse() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    Object o = new Object();
    jof.setJndiTemplate(new ExpectedLookupTemplate("java:comp/env/foo", o));
    jof.setJndiName("foo");
    jof.setResourceRef(false);
    assertThatExceptionOfType(NamingException.class).isThrownBy(jof::afterPropertiesSet);
  }

  @Test
  public void testLookupWithArbitraryNameAndResourceRefFalse() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    Object o = new Object();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", o));
    jof.setJndiName("foo");
    jof.setResourceRef(false);
    jof.afterPropertiesSet();
    assertThat(jof.getObject() == o).isTrue();
  }

  @Test
  public void testLookupWithExpectedTypeAndMatch() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    String s = "";
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", s));
    jof.setJndiName("foo");
    jof.setExpectedType(String.class);
    jof.afterPropertiesSet();
    assertThat(jof.getObject() == s).isTrue();
  }

  @Test
  public void testLookupWithExpectedTypeAndNoMatch() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", new Object()));
    jof.setJndiName("foo");
    jof.setExpectedType(String.class);
    assertThatExceptionOfType(NamingException.class).isThrownBy(
                    jof::afterPropertiesSet)
            .withMessageContaining("java.lang.String");
  }

  @Test
  public void testLookupWithDefaultObject() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", ""));
    jof.setJndiName("myFoo");
    jof.setExpectedType(String.class);
    jof.setDefaultObject("myString");
    jof.afterPropertiesSet();
    assertThat(jof.getObject()).isEqualTo("myString");
  }

  @Test
  public void testLookupWithDefaultObjectAndExpectedType() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", ""));
    jof.setJndiName("myFoo");
    jof.setExpectedType(String.class);
    jof.setDefaultObject("myString");
    jof.afterPropertiesSet();
    assertThat(jof.getObject()).isEqualTo("myString");
  }

  @Test
  public void testLookupWithDefaultObjectAndExpectedTypeConversion() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", ""));
    jof.setJndiName("myFoo");
    jof.setExpectedType(Integer.class);
    jof.setDefaultObject("5");
    jof.afterPropertiesSet();
    assertThat(jof.getObject()).isEqualTo(5);
  }

  @Test
  public void testLookupWithDefaultObjectAndExpectedTypeConversionViaBeanFactory() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", ""));
    jof.setJndiName("myFoo");
    jof.setExpectedType(Integer.class);
    jof.setDefaultObject("5");
    jof.setBeanFactory(new StandardBeanFactory());
    jof.afterPropertiesSet();
    assertThat(jof.getObject()).isEqualTo(5);
  }

  @Test
  public void testLookupWithDefaultObjectAndExpectedTypeNoMatch() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", ""));
    jof.setJndiName("myFoo");
    jof.setExpectedType(Boolean.class);
    jof.setDefaultObject("5");
    assertThatIllegalArgumentException().isThrownBy(jof::afterPropertiesSet);
  }

  @Test
  public void testLookupWithProxyInterface() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    TestBean tb = new TestBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", tb));
    jof.setJndiName("foo");
    jof.setProxyInterface(ITestBean.class);
    jof.afterPropertiesSet();
    boolean condition = jof.getObject() instanceof ITestBean;
    assertThat(condition).isTrue();
    ITestBean proxy = (ITestBean) jof.getObject();
    assertThat(tb.getAge()).isEqualTo(0);
    proxy.setAge(99);
    assertThat(tb.getAge()).isEqualTo(99);
  }

  @Test
  public void testLookupWithProxyInterfaceAndDefaultObject() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    TestBean tb = new TestBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", tb));
    jof.setJndiName("myFoo");
    jof.setProxyInterface(ITestBean.class);
    jof.setDefaultObject(Boolean.TRUE);
    assertThatIllegalArgumentException().isThrownBy(jof::afterPropertiesSet);
  }

  @Test
  public void testLookupWithProxyInterfaceAndLazyLookup() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    final TestBean tb = new TestBean();
    jof.setJndiTemplate(new JndiTemplate() {
      @Override
      public Object lookup(String name) {
        if ("foo".equals(name)) {
          tb.setName("tb");
          return tb;
        }
        return null;
      }
    });
    jof.setJndiName("foo");
    jof.setProxyInterface(ITestBean.class);
    jof.setLookupOnStartup(false);
    jof.afterPropertiesSet();
    boolean condition = jof.getObject() instanceof ITestBean;
    assertThat(condition).isTrue();
    ITestBean proxy = (ITestBean) jof.getObject();
    assertThat(tb.getName()).isNull();
    assertThat(tb.getAge()).isEqualTo(0);
    proxy.setAge(99);
    assertThat(tb.getName()).isEqualTo("tb");
    assertThat(tb.getAge()).isEqualTo(99);
  }

  @Test
  public void testLookupWithProxyInterfaceWithNotCache() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    final TestBean tb = new TestBean();
    jof.setJndiTemplate(new JndiTemplate() {
      @Override
      public Object lookup(String name) {
        if ("foo".equals(name)) {
          tb.setName("tb");
          tb.setAge(tb.getAge() + 1);
          return tb;
        }
        return null;
      }
    });
    jof.setJndiName("foo");
    jof.setProxyInterface(ITestBean.class);
    jof.setCache(false);
    jof.afterPropertiesSet();
    boolean condition = jof.getObject() instanceof ITestBean;
    assertThat(condition).isTrue();
    ITestBean proxy = (ITestBean) jof.getObject();
    assertThat(tb.getName()).isEqualTo("tb");
    assertThat(tb.getAge()).isEqualTo(1);
    proxy.returnsThis();
    assertThat(tb.getAge()).isEqualTo(2);
    proxy.haveBirthday();
    assertThat(tb.getAge()).isEqualTo(4);
  }

  @Test
  public void testLookupWithProxyInterfaceWithLazyLookupAndNotCache() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    final TestBean tb = new TestBean();
    jof.setJndiTemplate(new JndiTemplate() {
      @Override
      public Object lookup(String name) {
        if ("foo".equals(name)) {
          tb.setName("tb");
          tb.setAge(tb.getAge() + 1);
          return tb;
        }
        return null;
      }
    });
    jof.setJndiName("foo");
    jof.setProxyInterface(ITestBean.class);
    jof.setLookupOnStartup(false);
    jof.setCache(false);
    jof.afterPropertiesSet();
    boolean condition = jof.getObject() instanceof ITestBean;
    assertThat(condition).isTrue();
    ITestBean proxy = (ITestBean) jof.getObject();
    assertThat(tb.getName()).isNull();
    assertThat(tb.getAge()).isEqualTo(0);
    proxy.returnsThis();
    assertThat(tb.getName()).isEqualTo("tb");
    assertThat(tb.getAge()).isEqualTo(1);
    proxy.returnsThis();
    assertThat(tb.getAge()).isEqualTo(2);
    proxy.haveBirthday();
    assertThat(tb.getAge()).isEqualTo(4);
  }

  @Test
  public void testLazyLookupWithoutProxyInterface() throws NamingException {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiName("foo");
    jof.setLookupOnStartup(false);
    assertThatIllegalStateException().isThrownBy(jof::afterPropertiesSet);
  }

  @Test
  public void testNotCacheWithoutProxyInterface() throws NamingException {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    jof.setJndiName("foo");
    jof.setCache(false);
    jof.setLookupOnStartup(false);
    assertThatIllegalStateException().isThrownBy(jof::afterPropertiesSet);
  }

  @Test
  public void testLookupWithProxyInterfaceAndExpectedTypeAndMatch() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    TestBean tb = new TestBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", tb));
    jof.setJndiName("foo");
    jof.setExpectedType(TestBean.class);
    jof.setProxyInterface(ITestBean.class);
    jof.afterPropertiesSet();
    boolean condition = jof.getObject() instanceof ITestBean;
    assertThat(condition).isTrue();
    ITestBean proxy = (ITestBean) jof.getObject();
    assertThat(tb.getAge()).isEqualTo(0);
    proxy.setAge(99);
    assertThat(tb.getAge()).isEqualTo(99);
  }

  @Test
  public void testLookupWithProxyInterfaceAndExpectedTypeAndNoMatch() {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    TestBean tb = new TestBean();
    jof.setJndiTemplate(new ExpectedLookupTemplate("foo", tb));
    jof.setJndiName("foo");
    jof.setExpectedType(DerivedTestBean.class);
    jof.setProxyInterface(ITestBean.class);
    assertThatExceptionOfType(NamingException.class)
            .isThrownBy(jof::afterPropertiesSet)
            .withMessageContaining("infra.beans.testfixture.beans.DerivedTestBean");
  }

  @Test
  public void testLookupWithExposeAccessContext() throws Exception {
    JndiObjectFactoryBean jof = new JndiObjectFactoryBean();
    TestBean tb = new TestBean();
    final Context mockCtx = mock(Context.class);
    given(mockCtx.lookup("foo")).willReturn(tb);
    jof.setJndiTemplate(new JndiTemplate() {
      @Override
      protected Context createInitialContext() {
        return mockCtx;
      }
    });
    jof.setJndiName("foo");
    jof.setProxyInterface(ITestBean.class);
    jof.setExposeAccessContext(true);
    jof.afterPropertiesSet();
    boolean condition = jof.getObject() instanceof ITestBean;
    assertThat(condition).isTrue();
    ITestBean proxy = (ITestBean) jof.getObject();
    assertThat(tb.getAge()).isEqualTo(0);
    proxy.setAge(99);
    assertThat(tb.getAge()).isEqualTo(99);
    proxy.equals(proxy);
    proxy.hashCode();
    proxy.toString();
    verify(mockCtx, times(2)).close();
  }

}
