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
import org.w3c.dom.Element;

import infra.beans.factory.BeanDefinitionStoreException;
import infra.beans.factory.support.StandardBeanFactory;
import infra.beans.testfixture.beans.ITestBean;
import infra.beans.testfixture.beans.TestBean;
import infra.core.io.ClassPathResource;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * @author Rob Harrop
 * @author Juergen Hoeller
 * @author Arjen Poutsma
 */
public class SimplePropertyNamespaceHandlerTests {

  @Test
  void reportsUnsupportedElementsToTheReaderContext() {
    Element element = mock();
    ParserContext parserContext = mock();
    XmlReaderContext readerContext = mock();
    given(parserContext.getReaderContext()).willReturn(readerContext);

    assertThat(new SimplePropertyNamespaceHandler().parse(element, parserContext)).isNull();

    then(readerContext).should().error(contains("does not support custom elements"), same(element));
  }

  @Test
  public void simpleBeanConfigured() throws Exception {
    StandardBeanFactory beanFactory = new StandardBeanFactory();
    new XmlBeanDefinitionReader(beanFactory).loadBeanDefinitions(
            new ClassPathResource("simplePropertyNamespaceHandlerTests.xml", getClass()));
    ITestBean rob = (TestBean) beanFactory.getBean("rob");
    ITestBean sally = (TestBean) beanFactory.getBean("sally");
    assertThat(rob.getName()).isEqualTo("Rob Harrop");
    assertThat(rob.getAge()).isEqualTo(24);
    assertThat(sally).isEqualTo(rob.getSpouse());
  }

  @Test
  public void innerBeanConfigured() throws Exception {
    StandardBeanFactory beanFactory = new StandardBeanFactory();
    new XmlBeanDefinitionReader(beanFactory).loadBeanDefinitions(
            new ClassPathResource("simplePropertyNamespaceHandlerTests.xml", getClass()));
    TestBean sally = (TestBean) beanFactory.getBean("sally2");
    ITestBean rob = sally.getSpouse();
    assertThat(rob.getName()).isEqualTo("Rob Harrop");
    assertThat(rob.getAge()).isEqualTo(24);
    assertThat(sally).isEqualTo(rob.getSpouse());
  }

  @Test
  public void withPropertyDefinedTwice() throws Exception {
    StandardBeanFactory beanFactory = new StandardBeanFactory();
    assertThatExceptionOfType(BeanDefinitionStoreException.class).isThrownBy(() ->
            new XmlBeanDefinitionReader(beanFactory).loadBeanDefinitions(
                    new ClassPathResource("simplePropertyNamespaceHandlerTestsWithErrors.xml", getClass())))
            .withMessageContaining("already defined using both <property> and inline syntax");
  }

  @Test
  public void propertyWithNameEndingInRef() throws Exception {
    StandardBeanFactory beanFactory = new StandardBeanFactory();
    new XmlBeanDefinitionReader(beanFactory).loadBeanDefinitions(
            new ClassPathResource("simplePropertyNamespaceHandlerTests.xml", getClass()));
    ITestBean sally = (TestBean) beanFactory.getBean("derivedSally");
    assertThat(sally.getSpouse().getName()).isEqualTo("r");
  }

}
