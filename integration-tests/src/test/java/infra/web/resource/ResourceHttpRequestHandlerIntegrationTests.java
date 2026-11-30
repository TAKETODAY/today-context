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

package infra.web.resource;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.io.IOException;
import java.net.MalformedURLException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Configuration;
import infra.core.io.ClassPathResource;
import infra.core.io.FileSystemResource;
import infra.core.io.UrlResource;
import infra.http.converter.HttpMessageConverter;
import infra.http.converter.json.JacksonJsonHttpMessageConverter;
import infra.test.classpath.resources.WithResource;
import infra.web.annotation.ControllerAdvice;
import infra.web.config.annotation.EnableWebMvc;
import infra.web.config.annotation.ResourceHandlerRegistry;
import infra.web.config.annotation.WebMvcConfigurer;
import infra.web.handler.ResponseEntityExceptionHandler;
import infra.web.mock.MockDispatcherHandler;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.util.UriUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for static resource handling.
 *
 * @author Rossen Stoyanchev
 */
@WithResource(name = "static/test/foo.css", content = "h1 { color:red; }")
@WithResource(name = "static/test/foo with spaces.css", content = "h1 { color:red; }")
public class ResourceHttpRequestHandlerIntegrationTests {

  public static Stream<Arguments> argumentSource() {
    return Stream.of(
            Arguments.arguments(true, "/cp"),
            Arguments.arguments(true, "/fs"),
            Arguments.arguments(true, "/url")
    );
  }

  @ParameterizedTest
  @MethodSource("argumentSource")
  void cssFile(boolean usePathPatterns, String pathPrefix) throws Exception {
    MockRequest request = initRequest(pathPrefix + "/test/foo.css");
    MockResponse response = new MockResponse();

    MockDispatcherHandler mock = initDispatcher(WebConfig.class);
    mock.service(request, response);

    String description = "usePathPattern=" + usePathPatterns + ", prefix=" + pathPrefix;
    assertThat(response.getStatus()).as(description).isEqualTo(200);
    assertThat(response.getContentType()).as(description).isEqualTo("text/css");
    assertThat(response.getContentAsString()).as(description).isEqualTo("h1 { color:red; }");
  }

  @ParameterizedTest
  @MethodSource("argumentSource")
  void classpathLocationWithEncodedPath(boolean usePathPatterns, String pathPrefix) throws Exception {
    MockRequest request = initRequest(pathPrefix + "/test/foo with spaces.css");
    MockResponse response = new MockResponse();

    MockDispatcherHandler mock = initDispatcher(WebConfig.class);
    mock.service(request, response);

    String description = "usePathPattern=" + usePathPatterns + ", prefix=" + pathPrefix;
    assertThat(response.getStatus()).as(description).isEqualTo(200);
    assertThat(response.getContentType()).as(description).isEqualTo("text/css");
    assertThat(response.getContentAsString()).as(description).isEqualTo("h1 { color:red; }");
  }

  @Test
  void testNoResourceFoundException() throws Exception {
    AnnotationConfigApplicationContext context = new AnnotationConfigApplicationContext();
    context.register(WebConfig.class);
    context.register(GlobalExceptionHandler.class);
    context.refresh();

    MockDispatcherHandler handler = new MockDispatcherHandler(context);
    handler.start();

    MockRequest request = initRequest("/cp/non-existing");
    MockResponse response = new MockResponse();

    handler.service(request, response);

    assertThat(response.getStatus()).isEqualTo(404);
    // The default not-found handler returns an empty 404 instead of raising an ErrorResponse.
    assertThat(response.getContentType()).isNull();
    assertThat(response.getContentAsString()).isEmpty();
  }

  private MockDispatcherHandler initDispatcher(Class<?>... configClasses) {
    var context = new AnnotationConfigApplicationContext();
    context.register(configClasses);
    context.refresh();

    MockDispatcherHandler handler = new MockDispatcherHandler(context);
    handler.start();
    return handler;
  }

  private MockRequest initRequest(String path) {
    path = UriUtils.encodePath(path, StandardCharsets.UTF_8);
    MockRequest request = new MockRequest("GET", path);
    request.setCharacterEncoding(StandardCharsets.UTF_8.name());
    return request;
  }

  @Configuration(proxyBeanMethods = false)
  @EnableWebMvc
  static class WebConfig implements WebMvcConfigurer {

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
      ClassPathResource classPathLocation = new ClassPathResource("static/");
      Path path = getPath(classPathLocation);
      registerClasspathLocation("/cp/**", classPathLocation, registry);
      registerFileSystemLocation("/fs/**", path, registry);
      registerUrlLocation("/url/**", path.toUri().toString(), registry);
    }

    protected void registerClasspathLocation(String pattern, ClassPathResource resource, ResourceHandlerRegistry registry) {
      registry.addResourceHandler(pattern).addResourceLocations(resource);
    }

    protected void registerFileSystemLocation(String pattern, Path path, ResourceHandlerRegistry registry) {
      FileSystemResource fileSystemLocation = new FileSystemResource(path + "/");
      registry.addResourceHandler(pattern).addResourceLocations(fileSystemLocation);
    }

    protected void registerUrlLocation(String pattern, String path, ResourceHandlerRegistry registry) {
      try {
        UrlResource urlLocation = new UrlResource(path);
        registry.addResourceHandler(pattern).addResourceLocations(urlLocation);
      }
      catch (MalformedURLException ex) {
        throw new IllegalStateException(ex);
      }
    }

    @Override
    public void configureMessageConverters(List<HttpMessageConverter<?>> converters) {
      converters.add(new JacksonJsonHttpMessageConverter());
    }

    private Path getPath(ClassPathResource resource) {
      try {
        return resource.getFile().toPath();
      }
      catch (IOException ex) {
        throw new IllegalStateException(ex);
      }
    }
  }

  @ControllerAdvice
  private static class GlobalExceptionHandler extends ResponseEntityExceptionHandler {
  }

}
