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

package infra.test.app.context.runner;

import org.junit.jupiter.api.Test;

import infra.context.ConfigurableApplicationContext;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Configuration;
import infra.context.condition.ConditionalOnWebApplication;
import infra.test.context.assertj.AssertableApplicationContext;
import infra.test.context.runner.ApplicationContextRunner;
import infra.test.context.runner.WebApplicationContextRunner;
import infra.webclient.WebClient;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link ApplicationContextRunner}.
 *
 * @author Stephane Nicoll
 * @author Phillip Webb
 */
class ApplicationContextRunnerTests extends AbstractApplicationContextRunnerTests
        <ApplicationContextRunner, ConfigurableApplicationContext, AssertableApplicationContext> {

  @Override
  protected ApplicationContextRunner get() {
    return ApplicationContextRunner.forDefault();
  }

  @Test
  void reactiveWebRunnerUsesPlainContextWithRestrictedResourcePaths() {
    String resource = "/" + ApplicationContextRunnerTests.class.getName().replace('.', '/') + ".class";
    WebApplicationContextRunner.forReactive().withUserConfiguration(ReactiveConfiguration.class).run(context -> {
      assertThat(context).hasSingleBean(ReactiveConfiguration.class);
      assertThat(context.getSourceApplicationContext()).isExactlyInstanceOf(AnnotationConfigApplicationContext.class);
      assertThat(context.getBeanFactory().getRegisteredScope("request")).isNull();
      assertThat(context.getBeanFactory().getRegisteredScope("session")).isNull();
      assertThat(context.getResource(resource).exists()).isFalse();
      assertThat(context.getResource("classpath:" + resource).exists()).isTrue();
    });
  }

  @Test
  void nonWebChildDoesNotInheritReactiveMode() {
    WebApplicationContextRunner.forReactive().run(parent -> new ApplicationContextRunner()
            .withParent(parent.getSourceApplicationContext()).withUserConfiguration(ReactiveConfiguration.class)
            .run(child -> assertThat(child).doesNotHaveBean(ReactiveConfiguration.class)));
  }

  @Test
  void webClientDoesNotActivateReactiveWebMode() {
    new ApplicationContextRunner().withBean(WebClient.Builder.class, WebClient::builder)
            .withUserConfiguration(ReactiveConfiguration.class).run(context -> {
              assertThat(context).hasSingleBean(WebClient.Builder.class);
              assertThat(context).doesNotHaveBean(ReactiveConfiguration.class);
            });
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.REACTIVE)
  static class ReactiveConfiguration {
  }

}
