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

package infra.web.server;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Iterator;

import infra.aot.AotDetector;
import infra.app.Application;
import infra.app.ApplicationContextFactory;
import infra.app.ApplicationType;
import infra.app.context.event.ApplicationEnvironmentPreparedEvent;
import infra.context.ApplicationListener;
import infra.context.ConfigurableApplicationContext;
import infra.context.WebEnvironment;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.context.condition.ConditionalOnWebApplication;
import infra.core.env.PropertySource;
import infra.core.env.StandardEnvironment;
import infra.core.io.MissingResource;
import infra.http.reactive.server.HttpHandler;
import infra.test.classpath.resources.WithResource;
import infra.test.context.support.TestPropertySourceUtils;
import infra.web.context.StandardWebEnvironment;
import infra.web.server.context.AnnotationConfigWebServerApplicationContext;
import infra.web.server.context.ConfigurableWebServerApplicationContext;
import infra.web.server.context.GenericWebServerApplicationContext;
import infra.web.server.context.WebServerApplicationContext;
import infra.web.server.reactive.MockReactiveWebServerFactory;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mockStatic;

/**
 * Tests for {@link Application} with a {@link WebServer}.
 *
 * @author Andy wilkinson
 */
class ApplicationWebServerTests {

  private @Nullable String headlessProperty;

  private @Nullable ConfigurableApplicationContext context;

  @BeforeEach
  void storeAndClearHeadlessProperty() {
    this.headlessProperty = System.getProperty("java.awt.headless");
    System.clearProperty("java.awt.headless");
  }

  @AfterEach
  void reinstateHeadlessProperty() {
    if (this.headlessProperty == null) {
      System.clearProperty("java.awt.headless");
    }
    else {
      System.setProperty("java.awt.headless", this.headlessProperty);
    }
  }

  @AfterEach
  void cleanUp() {
    if (this.context != null) {
      this.context.close();
    }
    System.clearProperty("app.main.banner-mode");
  }

  @Test
  void defaultApplicationContextForWeb() {
    Application application = new Application(ExampleWebConfig.class);
    application.setApplicationType(ApplicationType.WEB);
    this.context = application.run();
    assertThat(this.context).isInstanceOf(AnnotationConfigWebServerApplicationContext.class);
  }

  @Test
  void defaultApplicationContextForReactiveWeb() {
    Application application = new Application(ExampleReactiveWebConfig.class);
    application.setApplicationType(ApplicationType.REACTIVE_WEB);
    this.context = application.run();
    assertThat(this.context).isExactlyInstanceOf(AnnotationConfigWebServerApplicationContext.class);
    assertThat(this.context.getResource("/web-root.txt")).isInstanceOf(MissingResource.class);
  }

  @Test
  void aotUsesTheSameGenericContextTypeForBothWebModes() {
    try (var aot = mockStatic(AotDetector.class)) {
      aot.when(AotDetector::useGeneratedArtifacts).thenReturn(true);
      try (var mvc = ApplicationContextFactory.DEFAULT.create(ApplicationType.WEB);
              var reactive = ApplicationContextFactory.DEFAULT.create(ApplicationType.REACTIVE_WEB)) {
        assertThat(mvc).isExactlyInstanceOf(GenericWebServerApplicationContext.class);
        assertThat(reactive).isExactlyInstanceOf(GenericWebServerApplicationContext.class);
        assertThat(reactive.getResource("/web-root.txt")).isInstanceOf(MissingResource.class);
      }
    }
  }

  @Test
  void environmentForWeb() {
    Application application = new Application(ExampleWebConfig.class);
    application.setApplicationType(ApplicationType.WEB);
    this.context = application.run();
    assertThat(this.context.getEnvironment()).isInstanceOfSatisfying(WebEnvironment.class,
            environment -> assertThat(environment.isReactive()).isFalse());
    assertThat(this.context.getEnvironment().getClass().getName()).endsWith("ApplicationWebEnvironment");
  }

  @Test
  void environmentForReactiveWeb() {
    Application application = new Application(ExampleReactiveWebConfig.class);
    application.setApplicationType(ApplicationType.REACTIVE_WEB);
    this.context = application.run();
    assertThat(this.context.getEnvironment().getClass().getName()).endsWith("ApplicationWebEnvironment");
    assertThat(this.context.getEnvironment()).isInstanceOfSatisfying(WebEnvironment.class,
            environment -> assertThat(environment.isReactive()).isTrue());
  }

  @Test
  void reactiveWebModePreservesCustomEnvironment() {
    var environment = new StandardWebEnvironment();
    var application = new Application(ExampleReactiveWebConfig.class);
    application.setEnvironment(environment);
    this.context = application.run("--app.main.application-type=reactive_web");

    assertThat(this.context.getEnvironment()).isSameAs(environment);
    assertThat(environment.isReactive()).isTrue();
    assertThat(this.context).isExactlyInstanceOf(AnnotationConfigWebServerApplicationContext.class);
    assertThat(this.context.getBean(HttpHandler.class)).isNotNull();
  }

  @Test
  void reactiveWebApplicationRejectsAnEnvironmentWithoutWebMode() {
    var application = new Application(ExampleReactiveWebConfig.class);
    application.setApplicationType(ApplicationType.REACTIVE_WEB);
    application.setEnvironment(new StandardEnvironment());

    assertThatIllegalArgumentException().isThrownBy(application::run)
            .withMessageContaining("ConfigurableWebEnvironment");
  }

  @Test
  void applicationTypePropertyCanSwitchFromReactiveToMvc() {
    var application = new Application(ExampleWebConfig.class);
    application.setApplicationType(ApplicationType.REACTIVE_WEB);

    this.context = application.run("--app.main.application-type=web");

    assertThat(this.context).isInstanceOf(ConfigurableWebServerApplicationContext.class);
    assertThat(this.context.getEnvironment().getClass().getName()).endsWith("ApplicationWebEnvironment");
    assertThat(this.context.getEnvironment()).isInstanceOfSatisfying(WebEnvironment.class,
            environment -> assertThat(environment.isReactive()).isFalse());
  }

  @Test
  void applicationTypePropertyCanSwitchFromMvcToReactive() {
    var application = new Application(ExampleReactiveWebConfig.class);
    application.setApplicationType(ApplicationType.WEB);

    this.context = application.run("--app.main.application-type=reactive_web");

    assertThat(this.context).isExactlyInstanceOf(AnnotationConfigWebServerApplicationContext.class);
    assertThat(this.context.getEnvironment().getClass().getName()).endsWith("ApplicationWebEnvironment");
    assertThat(this.context.getEnvironment()).isInstanceOfSatisfying(WebEnvironment.class,
            environment -> assertThat(environment.isReactive()).isTrue());
  }

  @Test
  @WithResource(name = "application-withApplicationType.properties",
          content = "app.main.application-type=reactive_web")
  void environmentIsConvertedIfTypeDoesNotMatch() {
    var application = new Application(ExampleReactiveWebConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);

    this.context = application.run("--infra.profiles.active=withApplicationType");

    assertThat(this.context).isExactlyInstanceOf(AnnotationConfigWebServerApplicationContext.class);
    assertThat(this.context.getEnvironment().getClass().getName()).endsWith("ApplicationWebEnvironment");
    assertThat(this.context.getEnvironment()).isInstanceOfSatisfying(WebEnvironment.class,
            environment -> assertThat(environment.isReactive()).isTrue());
  }

  @Test
  void webApplicationSwitchedOffInListener() {
    Application application = new Application(ExampleWebConfig.class);
    application.addListeners((ApplicationListener<ApplicationEnvironmentPreparedEvent>) (event) -> {
      assertThat(event.getEnvironment().getClass().getName()).endsWith("ApplicationWebEnvironment");
      TestPropertySourceUtils.addInlinedPropertiesToEnvironment(event.getEnvironment(), "foo=bar");
      event.getApplication().setApplicationType(ApplicationType.NORMAL);
    });
    this.context = application.run();
    assertThat(this.context.getEnvironment()).isNotInstanceOf(StandardWebEnvironment.class);
    assertThat(this.context.getEnvironment().getProperty("foo")).isEqualTo("bar");
    Iterator<PropertySource<?>> iterator = this.context.getEnvironment().getPropertySources().iterator();
    assertThat(iterator.next().getName()).isEqualTo("configurationProperties");
    assertThat(iterator.next().getName())
            .isEqualTo(TestPropertySourceUtils.INLINED_PROPERTIES_PROPERTY_SOURCE_NAME);
  }

  @Test
  void nonWebApplicationConfiguredViaAPropertyHasTheCorrectTypeOfContextAndEnvironment() {
    ConfigurableApplicationContext context = new Application(ExampleConfig.class)
            .run("--app.main.application-type=normal");
    assertThat(context).isNotInstanceOf(WebServerApplicationContext.class);
    assertThat(context.getEnvironment()).isNotInstanceOf(WebEnvironment.class);
  }

  @Configuration(proxyBeanMethods = false)
  static class ExampleConfig {

    @Bean
    String someBean() {
      return "test";
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class ExampleWebConfig {

    @Bean
    MockWebServerFactory webServer() {
      return new MockWebServerFactory();
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ExampleReactiveWebConfig {

    @Bean
    MockReactiveWebServerFactory webServerFactory() {
      return new MockReactiveWebServerFactory();
    }

    @Bean
    @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
    HttpHandler httpHandler() {
      return (serverHttpRequest, serverHttpResponse) -> Mono.empty();
    }

  }

}
