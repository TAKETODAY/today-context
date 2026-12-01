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

package infra.context.condition;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import infra.context.ConfigurableApplicationContext;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.context.condition.ConditionalOnWebApplication.Type;
import infra.http.reactive.server.HttpHandler;
import infra.web.context.StandardWebEnvironment;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.entry;

/**
 * Tests for {@link ConditionalOnWebApplication @ConditionalOnWebApplication}.
 *
 * @author Dave Syer
 * @author Stephane Nicoll
 */
class ConditionalOnWebApplicationTests {

  private ConfigurableApplicationContext context;

  @AfterEach
  void closeContext() {
    if (this.context != null) {
      this.context.close();
    }
  }

  @Test
  void testWebApplicationWithReactiveContext() {
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    var environment = new StandardWebEnvironment();
    environment.setReactive(true);
    context.setEnvironment(environment);
    context.register(AnyWebApplicationConfiguration.class, ReactiveWebApplicationConfiguration.class,
            MvcWebApplicationConfiguration.class);
    context.refresh();
    this.context = context;
    assertThat(this.context.getBeansOfType(String.class)).containsExactly(entry("any", "any"),
            entry("reactive", "reactive"));
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnWebApplication(type = Type.MVC)
  static class MvcWebApplicationConfiguration {

    @Bean
    String mvc() {
      return "mvc";
    }

  }

  @Test
  void testNonWebApplication() {
    AnnotationConfigApplicationContext ctx = new AnnotationConfigApplicationContext();
    ctx.register(AnyWebApplicationConfiguration.class, ReactiveWebApplicationConfiguration.class);
    ctx.refresh();
    this.context = ctx;
    assertThat(this.context.getBeansOfType(String.class)).isEmpty();
  }

  @Test
  void testMvcWebApplicationWithDefaultWebEnvironment() {
    var context = new AnnotationConfigApplicationContext();
    this.context = context;
    context.setEnvironment(new StandardWebEnvironment());
    context.register(AnyWebApplicationConfiguration.class, ReactiveWebApplicationConfiguration.class,
            MvcWebApplicationConfiguration.class);
    context.refresh();
    assertThat(context.getBeansOfType(String.class)).containsExactly(entry("any", "any"), entry("mvc", "mvc"));
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnWebApplication
  static class AnyWebApplicationConfiguration {

    @Bean
    String any() {
      return "any";
    }

  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnWebApplication(type = Type.REACTIVE)
  static class ReactiveWebApplicationConfiguration {

    @Bean
    String reactive() {
      return "reactive";
    }

    @Bean
    HttpHandler httpHandler() {
      return (request, response) -> Mono.empty();
    }

  }

}
