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

package infra.beans.factory.xml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import infra.beans.factory.BeanDefinitionStoreException;
import infra.beans.factory.support.StandardBeanFactory;
import infra.beans.testfixture.beans.DummyBean;
import infra.beans.testfixture.beans.TestBean;
import infra.core.io.ByteArrayResource;
import infra.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.AssertionsForInterfaceTypes.assertThat;

/**
 * @author Costin Leau
 */
public class SimpleConstructorNamespaceHandlerTests {

  @ParameterizedTest
  @MethodSource("invalidConstructorArguments")
  void rejectsInvalidOrConflictingConstructorArguments(String attribute, String arguments, String message) {
    String xml = """
            <beans xmlns="http://www.springframework.org/schema/beans" xmlns:c="http://www.springframework.org/schema/c">
              <bean id="example" class="java.lang.String" %s>%s</bean>
            </beans>
            """.formatted(attribute, arguments);
    var reader = new XmlBeanDefinitionReader(new StandardBeanFactory());
    reader.setValidating(false);
    reader.setNamespaceAware(true);

    assertThatExceptionOfType(BeanDefinitionStoreException.class)
            .isThrownBy(() -> reader.loadBeanDefinitions(new ByteArrayResource(xml.getBytes(StandardCharsets.UTF_8))))
            .withMessageContaining(message);
  }

  static Stream<Arguments> invalidConstructorArguments() {
    return Stream.of(
            Arguments.of("c:_notANumber='value'", "", "specifies an invalid integer"),
            Arguments.of("c:_-1='value'", "", "specifies a negative index"),
            Arguments.of("c:_0='value'", "<constructor-arg index='0' value='other'/>", "with index 0 already defined"),
            Arguments.of("c:name='value'", "<constructor-arg name='name' value='other'/>", "'name' already defined"));
  }

  @Test
  void rejectsCustomElementsInTheConstructorNamespace() {
    String xml = """
            <beans xmlns="http://www.springframework.org/schema/beans" xmlns:c="http://www.springframework.org/schema/c">
              <c:argument />
            </beans>
            """;
    var reader = new XmlBeanDefinitionReader(new StandardBeanFactory());
    reader.setValidating(false);
    reader.setNamespaceAware(true);

    assertThatExceptionOfType(BeanDefinitionStoreException.class)
            .isThrownBy(() -> reader.loadBeanDefinitions(new ByteArrayResource(xml.getBytes(StandardCharsets.UTF_8))))
            .withMessageContaining("does not support custom elements");
  }

  @Test
  public void simpleValue() throws Exception {
    StandardBeanFactory beanFactory = createFactory("simpleConstructorNamespaceHandlerTests.xml");
    String name = "simple";
    //		beanFactory.getBean("simple1", DummyBean.class);
    DummyBean nameValue = beanFactory.getBean(name, DummyBean.class);
    assertThat(nameValue.getValue()).isEqualTo("simple");
  }

  @Test
  public void simpleRef() throws Exception {
    StandardBeanFactory beanFactory = createFactory("simpleConstructorNamespaceHandlerTests.xml");
    String name = "simple-ref";
    //		beanFactory.getBean("name-value1", TestBean.class);
    DummyBean nameValue = beanFactory.getBean(name, DummyBean.class);
    assertThat(nameValue.getValue()).isEqualTo(beanFactory.getBean("name"));
  }

  @Test
  public void nameValue() throws Exception {
    StandardBeanFactory beanFactory = createFactory("simpleConstructorNamespaceHandlerTests.xml");
    String name = "name-value";
    //		beanFactory.getBean("name-value1", TestBean.class);
    TestBean nameValue = beanFactory.getBean(name, TestBean.class);
    assertThat(nameValue.getName()).isEqualTo(name);
    assertThat(nameValue.getAge()).isEqualTo(10);
  }

  @Test
  public void nameRef() throws Exception {
    StandardBeanFactory beanFactory = createFactory("simpleConstructorNamespaceHandlerTests.xml");
    TestBean nameValue = beanFactory.getBean("name-value", TestBean.class);
    DummyBean nameRef = beanFactory.getBean("name-ref", DummyBean.class);

    assertThat(nameRef.getName()).isEqualTo("some-name");
    assertThat(nameRef.getSpouse()).isEqualTo(nameValue);
  }

  @Test
  public void typeIndexedValue() throws Exception {
    StandardBeanFactory beanFactory = createFactory("simpleConstructorNamespaceHandlerTests.xml");
    DummyBean typeRef = beanFactory.getBean("indexed-value", DummyBean.class);

    assertThat(typeRef.getName()).isEqualTo("at");
    assertThat(typeRef.getValue()).isEqualTo("austria");
    assertThat(typeRef.getAge()).isEqualTo(10);
  }

  @Test
  public void typeIndexedRef() throws Exception {
    StandardBeanFactory beanFactory = createFactory("simpleConstructorNamespaceHandlerTests.xml");
    DummyBean typeRef = beanFactory.getBean("indexed-ref", DummyBean.class);

    assertThat(typeRef.getName()).isEqualTo("some-name");
    assertThat(typeRef.getSpouse()).isEqualTo(beanFactory.getBean("name-value"));
  }

  @Test
  public void ambiguousConstructor() throws Exception {
    StandardBeanFactory bf = new StandardBeanFactory();
    assertThatExceptionOfType(BeanDefinitionStoreException.class).isThrownBy(() ->
            new XmlBeanDefinitionReader(bf).loadBeanDefinitions(
                    new ClassPathResource("simpleConstructorNamespaceHandlerTestsWithErrors.xml", getClass())));
  }

  @Test
  public void constructorWithNameEndingInRef() throws Exception {
    StandardBeanFactory beanFactory = createFactory("simpleConstructorNamespaceHandlerTests.xml");
    DummyBean derivedBean = beanFactory.getBean("beanWithRefConstructorArg", DummyBean.class);
    assertThat(derivedBean.getAge()).isEqualTo(10);
    assertThat(derivedBean.getName()).isEqualTo("silly name");
  }

  private StandardBeanFactory createFactory(String resourceName) {
    StandardBeanFactory bf = new StandardBeanFactory();
    new XmlBeanDefinitionReader(bf).loadBeanDefinitions(
            new ClassPathResource(resourceName, getClass()));
    return bf;
  }
}
