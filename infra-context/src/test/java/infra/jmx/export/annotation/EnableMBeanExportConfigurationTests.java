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

package infra.jmx.export.annotation;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import javax.management.MBeanServer;
import javax.management.ObjectName;

import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Bean;
import infra.context.annotation.ComponentScan;
import infra.context.annotation.Configuration;
import infra.context.annotation.EnableMBeanExport;
import infra.context.annotation.Lazy;
import infra.context.annotation.MBeanExportConfiguration;
import infra.context.annotation.Scope;
import infra.context.annotation.ScopedProxyMode;
import infra.context.support.MockEnvironment;
import infra.core.type.AnnotationMetadata;
import infra.jmx.export.MBeanExporterTests;
import infra.jmx.export.TestDynamicMBean;
import infra.jmx.export.metadata.InvalidMetadataException;
import infra.jmx.support.MBeanServerFactoryBean;
import infra.jmx.support.ObjectNameManager;
import infra.jmx.support.RegistrationPolicy;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * Tests for {@link EnableMBeanExport} and {@link MBeanExportConfiguration}.
 *
 * @author Phillip Webb
 * @author Stephane Nicoll
 * @see AnnotationLazyInitMBeanTests
 */
public class EnableMBeanExportConfigurationTests {

  private AnnotationConfigApplicationContext ctx;

  @AfterEach
  public void closeContext() {
    if (this.ctx != null) {
      this.ctx.close();
    }
  }

  @Test
  void resolvesTheDefaultDomainBeforeRegisteringManagedBeans() throws Exception {
    var context = new AnnotationConfigApplicationContext();
    this.ctx = context;
    var environment = new MockEnvironment();
    environment.setProperty("managedDomain", "example.management");
    context.setEnvironment(environment);
    context.register(DomainConfiguration.class);
    context.refresh();

    var server = context.getBean("server", MBeanServer.class);
    assertThat(server.queryNames(new ObjectName("example.management:name=domainBean,*"), null)).hasSize(1);
  }

  @Test
  void rejectsImportingMetadataWithoutEnableMBeanExport() {
    assertThatExceptionOfType(IllegalArgumentException.class)
            .isThrownBy(() -> new MBeanExportConfiguration().setImportMetadata(AnnotationMetadata.introspect(getClass())))
            .withMessageContaining("@EnableMBeanExport is not present");
  }

  @Test
  public void testLazyNaming() throws Exception {
    load(LazyNamingConfiguration.class);
    validateAnnotationTestBean();
  }

  private void load(Class<?>... config) {
    this.ctx = new AnnotationConfigApplicationContext(config);
  }

  @Test
  public void testOnlyTargetClassIsExposed() throws Exception {
    load(ProxyConfiguration.class);
    validateAnnotationTestBean();
  }

  @Test
  @SuppressWarnings("resource")
  public void testPackagePrivateExtensionCantBeExposed() {
    assertThatExceptionOfType(InvalidMetadataException.class).isThrownBy(() ->
                    new AnnotationConfigApplicationContext(PackagePrivateConfiguration.class))
            .withMessageContaining(PackagePrivateTestBean.class.getName())
            .withMessageContaining("must be public");
  }

  @Test
  @SuppressWarnings("resource")
  public void testPackagePrivateImplementationCantBeExposed() {
    assertThatExceptionOfType(InvalidMetadataException.class).isThrownBy(() ->
                    new AnnotationConfigApplicationContext(PackagePrivateInterfaceImplementationConfiguration.class))
            .withMessageContaining(PackagePrivateAnnotationTestBean.class.getName())
            .withMessageContaining("must be public");
  }

  @Test
  public void testPackagePrivateClassExtensionCanBeExposed() throws Exception {
    load(PackagePrivateExtensionConfiguration.class);
    validateAnnotationTestBean();
  }

  @Test
  public void testPlaceholderBased() throws Exception {
    MockEnvironment env = new MockEnvironment();
    env.setProperty("serverName", "server");
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.setEnvironment(env);
    context.register(PlaceholderBasedConfiguration.class);
    context.refresh();
    this.ctx = context;
    validateAnnotationTestBean();
  }

  @Test
  public void testLazyAssembling() throws Exception {
    System.setProperty("domain", "bean");
    load(LazyAssemblingConfiguration.class);
    try {
      MBeanServer server = (MBeanServer) this.ctx.getBean("server");

      validateMBeanAttribute(server, "bean:name=testBean4", "TEST");
      validateMBeanAttribute(server, "bean:name=testBean5", "FACTORY");
      validateMBeanAttribute(server, "spring:mbean=true", "Rob Harrop");
      validateMBeanAttribute(server, "spring:mbean=another", "Juergen Hoeller");
    }
    finally {
      System.clearProperty("domain");
    }
  }

  @Test
  public void testComponentScan() throws Exception {
    load(ComponentScanConfiguration.class);
    MBeanServer server = (MBeanServer) this.ctx.getBean("server");
    validateMBeanAttribute(server, "bean:name=testBean4", null);
  }

  private void validateAnnotationTestBean() throws Exception {
    MBeanServer server = (MBeanServer) this.ctx.getBean("server");
    validateMBeanAttribute(server, "bean:name=testBean4", "TEST");
  }

  private void validateMBeanAttribute(MBeanServer server, String objectName, String expected) throws Exception {
    ObjectName oname = ObjectNameManager.getInstance(objectName);
    assertThat(server.getObjectInstance(oname)).isNotNull();
    String name = (String) server.getAttribute(oname, "Name");
    assertThat(name).as("Invalid name returned").isEqualTo(expected);
  }

  @Configuration
  @EnableMBeanExport(server = "server", defaultDomain = "${managedDomain}")
  static class DomainConfiguration {

    @Bean
    MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean
    DomainBean domainBean() {
      return new DomainBean();
    }
  }

  @ManagedResource
  public static class DomainBean { }

  @Configuration
  @EnableMBeanExport(server = "server")
  static class LazyNamingConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean
    @Lazy
    public AnnotationTestBean testBean() {
      AnnotationTestBean bean = new AnnotationTestBean();
      bean.setName("TEST");
      bean.setAge(100);
      return bean;
    }
  }

  @Configuration
  @EnableMBeanExport(server = "server")
  static class ProxyConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean
    @Lazy
    @Scope(proxyMode = ScopedProxyMode.TARGET_CLASS)
    public AnnotationTestBean testBean() {
      AnnotationTestBean bean = new AnnotationTestBean();
      bean.setName("TEST");
      bean.setAge(100);
      return bean;
    }
  }

  @Configuration
  @EnableMBeanExport(server = "${serverName}")
  static class PlaceholderBasedConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean
    @Lazy
    public AnnotationTestBean testBean() {
      AnnotationTestBean bean = new AnnotationTestBean();
      bean.setName("TEST");
      bean.setAge(100);
      return bean;
    }
  }

  @Configuration
  @EnableMBeanExport(server = "server", registration = RegistrationPolicy.REPLACE_EXISTING)
  static class LazyAssemblingConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean("bean:name=testBean4")
    @Lazy
    public AnnotationTestBean testBean4() {
      AnnotationTestBean bean = new AnnotationTestBean();
      bean.setName("TEST");
      bean.setAge(100);
      return bean;
    }

    @Bean("bean:name=testBean5")
    public AnnotationTestBeanFactory testBean5() {
      return new AnnotationTestBeanFactory();
    }

    @Bean(name = "spring:mbean=true")
    @Lazy
    public TestDynamicMBean dynamic() {
      return new TestDynamicMBean();
    }

    @Bean(name = "spring:mbean=another")
    @Lazy
    public MBeanExporterTests.Person person() {
      MBeanExporterTests.Person person = new MBeanExporterTests.Person();
      person.setName("Juergen Hoeller");
      return person;
    }

    @Bean
    @Lazy
    public Object notLoadable() throws Exception {
      return Class.forName("does.not.exist").getDeclaredConstructor().newInstance();
    }
  }

  @Configuration
  @ComponentScan(excludeFilters = @ComponentScan.Filter(Configuration.class))
  @EnableMBeanExport(server = "server")
  static class ComponentScanConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }
  }

  @Configuration
  @EnableMBeanExport(server = "server")
  static class PackagePrivateConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean
    public PackagePrivateTestBean testBean() {
      return new PackagePrivateTestBean();
    }
  }

  @ManagedResource(objectName = "bean:name=packagePrivate")
  private static class PackagePrivateTestBean {

    private String name;

    @ManagedAttribute
    public String getName() {
      return this.name;
    }

    @ManagedAttribute
    public void setName(String name) {
      this.name = name;
    }
  }

  @Configuration
  @EnableMBeanExport(server = "server")
  static class PackagePrivateExtensionConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean
    public PackagePrivateTestBeanExtension testBean() {
      PackagePrivateTestBeanExtension bean = new PackagePrivateTestBeanExtension();
      bean.setName("TEST");
      return bean;
    }
  }

  private static class PackagePrivateTestBeanExtension extends AnnotationTestBean {

  }

  @Configuration
  @EnableMBeanExport(server = "server")
  static class PackagePrivateInterfaceImplementationConfiguration {

    @Bean
    public MBeanServerFactoryBean server() {
      return new MBeanServerFactoryBean();
    }

    @Bean
    public PackagePrivateAnnotationTestBean testBean() {
      return new PackagePrivateAnnotationTestBean();
    }
  }

  private static class PackagePrivateAnnotationTestBean implements AnotherAnnotationTestBean {

    private String bar;

    @Override
    public void foo() {
    }

    @Override
    public String getBar() {
      return this.bar;
    }

    @Override
    public void setBar(String bar) {
      this.bar = bar;
    }

    @Override
    public int getCacheEntries() {
      return 0;
    }
  }

}
