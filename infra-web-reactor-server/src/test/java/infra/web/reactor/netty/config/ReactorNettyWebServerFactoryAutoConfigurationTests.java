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

package infra.web.reactor.netty.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import infra.app.config.ssl.SslAutoConfiguration;
import infra.context.ApplicationContextException;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.context.annotation.config.AutoConfigurations;
import infra.context.support.LazyInitializationExcludeFilter;
import infra.core.ssl.NoSuchSslBundleException;
import infra.http.reactive.server.ForwardedHeaderTransformer;
import infra.http.reactive.server.HttpHandler;
import infra.test.context.runner.ApplicationContextRunner;
import infra.web.reactor.netty.NettyRouteProvider;
import infra.web.reactor.netty.ReactorNettyReactiveWebServerFactory;
import infra.web.reactor.netty.ReactorNettyServerCustomizer;
import infra.web.server.WebServerFactoryCustomizer;
import infra.web.server.config.DefaultWebServerFactoryCustomizer;
import infra.web.server.reactive.ConfigurableReactiveWebServerFactory;
import infra.web.server.reactive.MockReactiveWebServerFactory;
import infra.web.server.reactive.ReactiveWebServerFactory;
import infra.web.context.StandardWebEnvironment;
import infra.web.server.context.AnnotationConfigWebServerApplicationContext;
import reactor.core.publisher.Mono;
import reactor.netty.http.client.HttpClient;
import reactor.netty.http.server.HttpServer;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link ReactorNettyWebServerFactoryAutoConfiguration}.
 *
 * @author Brian Clozel
 * @author Raheela Aslam
 * @author Madhura Bhave
 */
class ReactorNettyWebServerFactoryAutoConfigurationTests {

  @Test
  void registersRouteProviderBeansBeforeTheApplicationHandler() {
    this.contextRunner.withUserConfiguration(HttpHandlerConfiguration.class)
            .withBean(NettyRouteProvider.class, () -> routes -> routes.get("/custom", (request, response) ->
                    response.sendString(Mono.just("custom route"))))
            .withPropertyValues("server.address=127.0.0.1", "server.port=0")
            .run(context -> {
              var applicationContext = (AnnotationConfigWebServerApplicationContext) context.getSourceApplicationContext();
              var server = applicationContext.getWebServer();
              var body = HttpClient.create().host("127.0.0.1").port(server.getPort())
                      .get().uri("/custom").responseSingle((response, content) -> content.asString())
                      .block(Duration.ofSeconds(5));
              assertThat(body).isEqualTo("custom route");
            });
  }

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner(
          ReactorNettyWebServerFactoryAutoConfigurationTests::createReactiveContext)
          .withPropertyValues("server.port=0")
          .withBean(LazyInitializationExcludeFilter.class, () -> LazyInitializationExcludeFilter.forBeanTypes(ForwardedHeaderTransformer.class))
          .withConfiguration(
                  AutoConfigurations.of(ReactorNettyWebServerFactoryAutoConfiguration.class, SslAutoConfiguration.class));

  private static AnnotationConfigWebServerApplicationContext createReactiveContext() {
    var context = new AnnotationConfigWebServerApplicationContext();
    var environment = new StandardWebEnvironment();
    environment.setReactive(true);
    context.setEnvironment(environment);
    return context;
  }

  @Test
  void createFromConfigClass() {
    this.contextRunner.withUserConfiguration(MockWebServerConfiguration.class, HttpHandlerConfiguration.class)
            .run((context) -> {
              assertThat(context.getBeansOfType(ReactiveWebServerFactory.class)).hasSize(1);
              assertThat(context.getBeansOfType(WebServerFactoryCustomizer.class)).hasSize(2);
              assertThat(context.getBeansOfType(DefaultWebServerFactoryCustomizer.class)).hasSize(1);
            });
  }

  @Test
  void missingHttpHandler() {
    this.contextRunner.withUserConfiguration(MockWebServerConfiguration.class)
            .run((context) -> assertThat(context.getStartupFailure())
                    .isInstanceOf(ApplicationContextException.class).rootCause()
                    .hasMessageContaining("missing HttpHandler bean"));
  }

  @Test
  void multipleHttpHandler() {
    this.contextRunner
            .withUserConfiguration(MockWebServerConfiguration.class, HttpHandlerConfiguration.class,
                    TooManyHttpHandlers.class)
            .run((context) -> assertThat(context.getStartupFailure())
                    .isInstanceOf(ApplicationContextException.class).rootCause()
                    .hasMessageContaining("multiple HttpHandler beans : httpHandler,additionalHttpHandler"));
  }

  @Test
  void customizeReactiveWebServer() {
    this.contextRunner
            .withUserConfiguration(MockWebServerConfiguration.class, HttpHandlerConfiguration.class,
                    ReactiveWebServerCustomization.class)
            .run((context) -> assertThat(context.getBean(MockReactiveWebServerFactory.class).getPort())
                    .isEqualTo(9000));
  }

  @Test
  void webServerFailsWithInvalidSslBundle() {
    this.contextRunner.withUserConfiguration(HttpHandlerConfiguration.class)
            .withPropertyValues("server.port=0", "server.ssl.bundle=test-bundle")
            .run((context) -> {
              assertThat(context).hasFailed();
              assertThat(context.getStartupFailure().getCause()).isInstanceOf(NoSuchSslBundleException.class)
                      .withFailMessage("test");
            });
  }

  @Test
  void ReactorNettyServerCustomizerRegisteredAsBeanAndViaFactoryIsOnlyCalledOnce() {
    new ApplicationContextRunner(ReactorNettyWebServerFactoryAutoConfigurationTests::createReactiveContext)
            .withConfiguration(AutoConfigurations.of(ReactorNettyWebServerFactoryAutoConfiguration.class))
//            .withClassLoader(new FilteredClassLoader(Tomcat.class))
            .withUserConfiguration(DoubleRegistrationReactorNettyServerCustomizerConfiguration.class,
                    HttpHandlerConfiguration.class)
            .withPropertyValues("server.port: 0").run((context) -> {
              ReactorNettyReactiveWebServerFactory factory = context.getBean(ReactorNettyReactiveWebServerFactory.class);
              ReactorNettyServerCustomizer customizer = context.getBean("serverCustomizer", ReactorNettyServerCustomizer.class);
              assertThat(factory.getServerCustomizers()).contains(customizer);
              then(customizer).should().apply(any(HttpServer.class));
            });
  }

  @Test
  void forwardedHeaderTransformerShouldBeConfigured() {
    this.contextRunner.withUserConfiguration(HttpHandlerConfiguration.class)
            .withPropertyValues("web.forwarded-headers.strategy=framework", "server.port=0")
            .run((context) -> assertThat(context).hasSingleBean(ForwardedHeaderTransformer.class));
  }

  @Test
  void forwardedHeaderTransformerWhenStrategyNotFilterShouldNotBeConfigured() {
    this.contextRunner.withUserConfiguration(HttpHandlerConfiguration.class)
            .withPropertyValues("web.forwarded-headers.strategy=web-server", "server.port=0")
            .run((context) -> assertThat(context).doesNotHaveBean(ForwardedHeaderTransformer.class));
  }

  @Test
  void forwardedHeaderTransformerWhenAlreadyRegisteredShouldBackOff() {
    this.contextRunner
            .withUserConfiguration(ForwardedHeaderTransformerConfiguration.class, HttpHandlerConfiguration.class)
            .withPropertyValues("web.forwarded-headers.strategy=framework", "server.port=0")
            .run((context) -> assertThat(context).hasSingleBean(ForwardedHeaderTransformer.class));
  }

  @Test
  void forwardedHeaderTransformerIsNotConfiguredByDefault() {
    this.contextRunner.run((context) -> assertThat(context).doesNotHaveBean(ForwardedHeaderTransformer.class));
  }

  @Test
  void forwardedHeaderTransformerIsNotConfiguredWhenStrategyIsNotFramework() {
    this.contextRunner.withPropertyValues("web.forwarded-headers.strategy=web-server")
            .run((context) -> assertThat(context).doesNotHaveBean(ForwardedHeaderTransformer.class));
  }

  @Test
  void forwardedHeaderTransformerIsConfiguredWhenFrameworkStrategyIsUsed() {
    this.contextRunner.withPropertyValues("web.forwarded-headers.strategy=framework").run((context) -> {
      assertThat(context).hasSingleBean(ForwardedHeaderTransformer.class);
      ForwardedHeaderTransformer transformer = context.getBean(ForwardedHeaderTransformer.class);
      assertThat(transformer).extracting("useStandardHeader").isEqualTo(false);
      assertThat(transformer).extracting("useForwardedPrefix").isEqualTo(false);
    });
  }

  @Test
  void forwardedHeaderTransformerAppliesConfiguredProperties() {
    this.contextRunner
            .withPropertyValues("web.forwarded-headers.strategy=framework",
                    "web.forwarded-headers.naming=rfc-7239",
                    "web.forwarded-headers.use-prefix=true")
            .run((context) -> {
              ForwardedHeaderTransformer transformer = context.getBean(ForwardedHeaderTransformer.class);
              assertThat(transformer).extracting("useStandardHeader").isEqualTo(true);
              assertThat(transformer).extracting("useForwardedPrefix").isEqualTo(true);
            });
  }

  @Test
  void forwardedHeaderTransformerBacksOffWhenBeanAlreadyRegistered() {
    this.contextRunner.withUserConfiguration(ForwardedHeaderTransformerConfiguration.class)
            .withPropertyValues("web.forwarded-headers.strategy=framework")
            .run((context) -> assertThat(context).hasSingleBean(ForwardedHeaderTransformer.class));
  }

  @Configuration(proxyBeanMethods = false)
  static class HttpHandlerConfiguration {

    @Bean
    HttpHandler httpHandler() {
      return mock(HttpHandler.class);
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class TooManyHttpHandlers {

    @Bean
    HttpHandler additionalHttpHandler() {
      return mock(HttpHandler.class);
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ReactiveWebServerCustomization {

    @Bean
    WebServerFactoryCustomizer<ConfigurableReactiveWebServerFactory> reactiveWebServerCustomizer() {
      return (factory) -> factory.setPort(9000);
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class MockWebServerConfiguration {

    @Bean
    MockReactiveWebServerFactory mockReactiveWebServerFactory() {
      return new MockReactiveWebServerFactory();
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ReactorNettyServerCustomizerConfiguration {

    @Bean
    ReactorNettyServerCustomizer serverCustomizer() {
      return (server) -> server;
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class DoubleRegistrationReactorNettyServerCustomizerConfiguration {

    private final ReactorNettyServerCustomizer customizer = mock(ReactorNettyServerCustomizer.class);

    DoubleRegistrationReactorNettyServerCustomizerConfiguration() {
      given(this.customizer.apply(any(HttpServer.class))).willAnswer((invocation) -> invocation.getArgument(0));
    }

    @Bean
    ReactorNettyServerCustomizer serverCustomizer() {
      return this.customizer;
    }

    @Bean
    WebServerFactoryCustomizer<ReactorNettyReactiveWebServerFactory> nettyCustomizer() {
      return (netty) -> netty.addServerCustomizers(this.customizer);
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ForwardedHeaderTransformerConfiguration {

    @Bean
    ForwardedHeaderTransformer testForwardedHeaderTransformer() {
      return new ForwardedHeaderTransformer(false);
    }

  }

}
