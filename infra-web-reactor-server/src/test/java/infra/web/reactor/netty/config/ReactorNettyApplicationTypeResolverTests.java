/*
 * Copyright 2017 - 2026 the TODAY authors.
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

package infra.web.reactor.netty.config;

import org.junit.jupiter.api.Test;

import infra.app.Application;
import infra.app.ApplicationType;
import infra.context.WebEnvironment;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.context.annotation.Import;
import infra.http.reactive.server.HttpHandler;
import infra.test.context.FilteredClassLoader;
import infra.web.ServerHttpExchange;
import infra.web.server.context.AnnotationConfigWebServerApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;

class ReactorNettyApplicationTypeResolverTests {

  @Test
  void defaultsToReactiveWebWhenMvcIsAbsent() throws Exception {
    Thread thread = Thread.currentThread();
    ClassLoader originalClassLoader = thread.getContextClassLoader();
    try (var classLoader = new FilteredClassLoader(ServerHttpExchange.class)) {
      thread.setContextClassLoader(classLoader);
      var application = new Application(ReactiveServerConfiguration.class);
      assertThat(application.getApplicationType()).isEqualTo(ApplicationType.REACTIVE_WEB);

      try (var context = application.run("--server.port=0")) {
        assertThat(context.getEnvironment()).isInstanceOfSatisfying(WebEnvironment.class,
                environment -> assertThat(environment.isReactive()).isTrue());
        assertThat(context).isExactlyInstanceOf(AnnotationConfigWebServerApplicationContext.class);
        var server = ((AnnotationConfigWebServerApplicationContext) context).getWebServer();
        assertThat(server).isNotNull();
        int port = server.getPort();
        assertThat(port).isPositive();
        assertThat(context.getEnvironment().getProperty("local.server.port", Integer.class)).isEqualTo(port);
      }
    }
    finally {
      thread.setContextClassLoader(originalClassLoader);
    }
  }

  @Test
  void keepsMvcDefaultWhenBothStacksArePresent() {
    assertThat(ApplicationType.forDefaults()).isEqualTo(ApplicationType.WEB);
  }

  @Test
  void explicitApplicationTypeOverridesReactiveWebDefault() throws Exception {
    Thread thread = Thread.currentThread();
    ClassLoader originalClassLoader = thread.getContextClassLoader();
    try (var classLoader = new FilteredClassLoader(ServerHttpExchange.class)) {
      thread.setContextClassLoader(classLoader);
      var application = new Application(TestConfiguration.class);
      assertThat(application.getApplicationType()).isEqualTo(ApplicationType.REACTIVE_WEB);

      try (var context = application.run("--app.main.application-type=normal")) {
        assertThat(application.getApplicationType()).isEqualTo(ApplicationType.NORMAL);
        assertThat(context.getEnvironment()).isNotInstanceOf(WebEnvironment.class);
      }
    }
    finally {
      thread.setContextClassLoader(originalClassLoader);
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class TestConfiguration {
  }

  @Configuration(proxyBeanMethods = false)
  @Import(ReactorNettyWebServerFactoryAutoConfiguration.class)
  static class ReactiveServerConfiguration {

    @Bean
    HttpHandler httpHandler() {
      return (request, response) -> response.setComplete();
    }

  }

}
