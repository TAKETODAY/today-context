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

package infra.web.config.annotation;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.test.classpath.resources.WithResource;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.stereotype.Controller;
import infra.ui.ModelMap;
import infra.web.annotation.GetMapping;
import infra.web.mock.MockDispatcherHandler;
import infra.web.view.freemarker.FreeMarkerConfigurer;
import infra.web.view.freemarker.FreeMarkerViewResolver;
import infra.web.view.groovy.GroovyMarkupConfigurer;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatRuntimeException;

/**
 * Integration tests for view resolution with {@code @EnableWebMvc}.
 *
 * @author Rossen Stoyanchev
 * @author Sam Brannen
 */
class ViewResolutionIntegrationTests {

  @Nested
  @WithResource(name = "templates/index.ftl", content = """
      <html>
      <body>
      <h1>${hello}, Java Café</h1>
      </body>
      </html>
      """)
  class FreeMarkerTests {

    private static final String DEFAULT_ENCODING = "UTF-8";

    private static final String EXPECTED_BODY = """
            <html>
            <body>
            <h1>Hello, Java Café</h1>
            </body>
            </html>
            """;

    @Test
    void freemarkerWithInvalidConfig() {
      assertThatRuntimeException()
              .isThrownBy(() -> runTest(InvalidFreeMarkerWebConfig.class))
              .withMessageContaining("In addition to a FreeMarker view resolver ");
    }

    @Test
    void freemarkerWithDefaultEncoding() throws Exception {
      runTestAndAssertResults(DEFAULT_ENCODING, FreeMarkerDefaultEncodingConfig.class);
    }

    @Test
    void freemarkerWithExistingViewResolverWithDefaultEncoding() throws Exception {
      runTestAndAssertResults(DEFAULT_ENCODING, ExistingViewResolverConfig.class);
    }

    @Test
    void freemarkerWithExplicitDefaultEncoding() throws Exception {
      runTestAndAssertResults("UTF-8", ExplicitDefaultEncodingConfig.class);
    }

    private static void runTestAndAssertResults(String encoding, Class<?> configClass) throws Exception {
      MockResponse response = runTest(configClass);
      assertThat(response.isCharset()).as("character encoding set in response").isTrue();
      assertThat(response.getContentAsString()).isEqualTo(EXPECTED_BODY);
      assertThat(response.getCharacterEncoding()).isEqualTo(encoding);
      assertThat(response.getContentType()).isEqualTo("text/html;charset=" + encoding);
    }

    @Configuration
    static class InvalidFreeMarkerWebConfig extends WebMvcConfigurationSupport {

      @Override
      public void configureViewResolvers(ViewResolverRegistry registry) {
        registry.freeMarker();
      }
    }

    @Configuration
    static class FreeMarkerDefaultEncodingConfig extends AbstractWebConfig {

      @Override
      public void configureViewResolvers(ViewResolverRegistry registry) {
        registry.freeMarker();
      }

      @Bean
      public FreeMarkerConfigurer freeMarkerConfigurer() {
        FreeMarkerConfigurer configurer = new FreeMarkerConfigurer();
        configurer.setTemplateLoaderPath("classpath:templates/");
        return configurer;
      }
    }

    @Configuration
    static class ExistingViewResolverConfig extends AbstractWebConfig {

      @Bean
      public FreeMarkerViewResolver freeMarkerViewResolver() {
        return new FreeMarkerViewResolver("", ".ftl");
      }

      @Bean
      public FreeMarkerConfigurer freeMarkerConfigurer() {
        FreeMarkerConfigurer configurer = new FreeMarkerConfigurer();
        configurer.setTemplateLoaderPath("classpath:templates/");
        return configurer;
      }
    }

    @Configuration
    static class ExplicitDefaultEncodingConfig extends AbstractWebConfig {

      @Override
      public void configureViewResolvers(ViewResolverRegistry registry) {
        registry.freeMarker();
      }

      @Bean
      public FreeMarkerConfigurer freeMarkerConfigurer() {
        FreeMarkerConfigurer configurer = new FreeMarkerConfigurer();
        configurer.setTemplateLoaderPath("classpath:templates/");
        configurer.setDefaultCharset(UTF_8);
        return configurer;
      }
    }

  }

  @Nested
  @WithResource(name = "templates/index.tpl", content = "html { body(hello + \", Java Café\") }")
  class GroovyMarkupTests {

    @Test
    void groovyMarkupInvalidConfig() {
      assertThatRuntimeException()
              .isThrownBy(() -> runTest(InvalidGroovyMarkupWebConfig.class))
              .withMessageContaining("In addition to a Groovy markup view resolver ");
    }

    @Test
    void groovyMarkup() throws Exception {
      MockResponse response = runTest(GroovyMarkupWebConfig.class);
      assertThat(response.getContentAsString()).isEqualTo("<html><body>Hello, Java Café</body></html>");
    }

    @Configuration
    static class InvalidGroovyMarkupWebConfig extends WebMvcConfigurationSupport {

      @Override
      public void configureViewResolvers(ViewResolverRegistry registry) {
        registry.groovy();
      }
    }

    @Configuration
    static class GroovyMarkupWebConfig extends AbstractWebConfig {

      @Override
      public void configureViewResolvers(ViewResolverRegistry registry) {
        registry.groovy();
      }

      @Bean
      public GroovyMarkupConfigurer groovyMarkupConfigurer() {
        GroovyMarkupConfigurer configurer = new GroovyMarkupConfigurer();
        configurer.setResourceLoaderPath("classpath:templates/");
        return configurer;
      }
    }
  }

  private static MockResponse runTest(Class<?> configClass) throws Exception {
    MockRequest request = new MockRequest("GET", "/");
    MockResponse response = new MockResponse();

    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.register(configClass);
    context.refresh();
    MockDispatcherHandler dispatcher = new MockDispatcherHandler(context);
    dispatcher.start();
    dispatcher.service(request, response);
    return response;
  }

  @Controller
  static class SampleController {

    @GetMapping
    String index(ModelMap model) {
      model.put("hello", "Hello");
      return "index";
    }
  }

  @EnableWebMvc
  abstract static class AbstractWebConfig implements WebMvcConfigurer {

    @Bean
    public SampleController sampleController() {
      return new SampleController();
    }
  }

}
