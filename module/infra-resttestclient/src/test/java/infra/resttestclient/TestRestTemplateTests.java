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

package infra.resttestclient;

import org.apache.hc.client5.http.config.RequestConfig;
import org.apache.hc.client5.http.cookie.StandardCookieSpec;
import org.apache.hc.client5.http.impl.DefaultRedirectStrategy;
import org.apache.hc.client5.http.impl.classic.RedirectExec;
import org.apache.hc.client5.http.protocol.RedirectStrategy;
import org.assertj.core.extractor.Extractors;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URI;
import java.net.http.HttpClient;
import java.util.Base64;
import java.util.stream.Stream;

import infra.resttestclient.TestRestTemplate.HttpClientOption;
import infra.core.ParameterizedTypeReference;
import infra.http.HttpEntity;
import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.HttpStatus;
import infra.http.RequestEntity;
import infra.http.client.ClientHttpRequest;
import infra.http.client.ClientHttpRequestFactory;
import infra.http.client.ClientHttpRequestFactoryBuilder;
import infra.http.client.HttpClientSettings;
import infra.http.client.HttpComponentsClientHttpRequestFactory;
import infra.http.client.HttpCookieHandling;
import infra.http.client.HttpRedirects;
import infra.http.client.JdkClientHttpRequestFactory;
import infra.test.mock.http.client.MockClientHttpRequest;
import infra.test.mock.http.client.MockClientHttpResponse;
import infra.test.http.server.LocalTestWebServer;
import infra.test.http.server.LocalTestWebServer.Scheme;
import infra.test.util.ReflectionTestUtils;
import infra.util.ReflectionUtils;
import infra.util.ReflectionUtils.MethodCallback;
import infra.restclient.NoOpResponseErrorHandler;
import infra.restclient.ResponseErrorHandler;
import infra.restclient.RestOperations;
import infra.restclient.RestTemplate;
import infra.restclient.RestTemplateBuilder;
import infra.web.util.DefaultUriBuilderFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link TestRestTemplate}.
 *
 * @author Dave Syer
 * @author Phillip Webb
 * @author Stephane Nicoll
 * @author Andy Wilkinson
 * @author Kristine Jetzke
 */
class TestRestTemplateTests {

  @Test
  void fromRestTemplateBuilder() {
    RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
    RestTemplate delegate = new RestTemplate();
    given(builder.build()).willReturn(delegate);
    assertThat(new TestRestTemplate(builder).getRestTemplate()).isEqualTo(delegate);
  }

  @Test
  void simple() {
    // The Apache client is on the classpath so we get the fully-fledged factory
    assertThat(new TestRestTemplate().getRestTemplate().getRequestFactory())
            .isInstanceOf(HttpComponentsClientHttpRequestFactory.class);
  }

  @Test
  void doNotReplaceCustomRequestFactory() {
    RestTemplateBuilder builder = new RestTemplateBuilder().requestFactory(TestClientHttpRequestFactory.class);
    TestRestTemplate testRestTemplate = new TestRestTemplate(builder);
    assertThat(testRestTemplate.getRestTemplate().getRequestFactory())
            .isInstanceOf(TestClientHttpRequestFactory.class);
  }

  @Test
  void useTheSameRequestFactoryClassWithBasicAuth() {
    TestClientHttpRequestFactory customFactory = new TestClientHttpRequestFactory();
    RestTemplateBuilder builder = new RestTemplateBuilder().requestFactory(() -> customFactory);
    TestRestTemplate testRestTemplate = new TestRestTemplate(builder).withBasicAuth("test", "test");
    RestTemplate restTemplate = testRestTemplate.getRestTemplate();
    assertThat(restTemplate.getRequestFactory()).isEqualTo(customFactory).hasSameClassAs(customFactory);
  }

  @Test
  void authenticated() {
    TestRestTemplate restTemplate = new TestRestTemplate("user", "password");
    assertBasicAuthorizationCredentials(restTemplate, "user", "password");
  }

  @Test
  void defaultCookieSpecMatchesRestTemplate() {
    RequestConfig config = getRequestConfig(new TestRestTemplate());
    assertThat(config.getCookieSpec()).isNull();
  }

  @Test
  void withCookieHandling() {
    TestRestTemplate template = new TestRestTemplate();
    assertThat(getRequestConfig(template).getCookieSpec()).isNull();
    assertThat(getRequestConfig(template.withCookieHandling(HttpCookieHandling.ENABLE)).getCookieSpec())
            .isEqualTo(StandardCookieSpec.STRICT);
    assertThat(
            getRequestConfig(template.withCookieHandling(HttpCookieHandling.ENABLE_WHEN_POSSIBLE)).getCookieSpec())
            .isEqualTo(StandardCookieSpec.STRICT);
    assertThat(getRequestConfig(template.withCookieHandling(HttpCookieHandling.DISABLE)).getCookieSpec())
            .isEqualTo(StandardCookieSpec.IGNORE);
  }

  @Test
  void jdkBuilderCanBeSpecifiedWithSpecificRedirects() {
    RestTemplateBuilder builder = new RestTemplateBuilder()
            .requestFactoryBuilder(ClientHttpRequestFactoryBuilder.jdk());
    TestRestTemplate templateWithRedirects = new TestRestTemplate(builder.redirects(HttpRedirects.FOLLOW));
    assertThat(getJdkHttpClient(templateWithRedirects).followRedirects()).isEqualTo(HttpClient.Redirect.NORMAL);
    TestRestTemplate templateWithoutRedirects = new TestRestTemplate(builder.redirects(HttpRedirects.DONT_FOLLOW));
    assertThat(getJdkHttpClient(templateWithoutRedirects).followRedirects()).isEqualTo(HttpClient.Redirect.NEVER);
  }

  @Test
  void httpComponentsAreBuiltConsideringSettingsInRestTemplateBuilder() {
    RestTemplateBuilder builder = new RestTemplateBuilder()
            .requestFactoryBuilder(ClientHttpRequestFactoryBuilder.httpComponents());
    assertThat(getRedirectStrategy((RestTemplateBuilder) null)).matches(this::isFollowStrategy);
    assertThat(getRedirectStrategy(builder)).matches(this::isFollowStrategy);
    assertThat(getRedirectStrategy(builder.redirects(HttpRedirects.DONT_FOLLOW)))
            .matches(this::isDontFollowStrategy);
  }

  @Test
  void withClientSettingsRedirectsForHttpComponents() {
    TestRestTemplate template = new TestRestTemplate();
    assertThat(getRedirectStrategy(template)).matches(this::isFollowStrategy);
    assertThat(getRedirectStrategy(
            template.withClientSettings(HttpClientSettings.defaults().withRedirects(HttpRedirects.FOLLOW))))
            .matches(this::isFollowStrategy);
    assertThat(getRedirectStrategy(
            template.withClientSettings(HttpClientSettings.defaults().withRedirects(HttpRedirects.DONT_FOLLOW))))
            .matches(this::isDontFollowStrategy);
  }

  @Test
  void withRedirects() {
    TestRestTemplate template = new TestRestTemplate();
    assertThat(getRedirectStrategy(template)).matches(this::isFollowStrategy);
    assertThat(getRedirectStrategy(template.withRedirects(HttpRedirects.FOLLOW))).matches(this::isFollowStrategy);
    assertThat(getRedirectStrategy(template.withRedirects(HttpRedirects.DONT_FOLLOW)))
            .matches(this::isDontFollowStrategy);
  }

  @Test
  void withClientSettingsRedirectsForJdk() {
    TestRestTemplate template = new TestRestTemplate(
            new RestTemplateBuilder().requestFactoryBuilder(ClientHttpRequestFactoryBuilder.jdk()));
    assertThat(getJdkHttpClient(template).followRedirects()).isEqualTo(HttpClient.Redirect.NORMAL);
    assertThat(getJdkHttpClient(
            template.withClientSettings(HttpClientSettings.defaults().withRedirects(HttpRedirects.DONT_FOLLOW)))
            .followRedirects()).isEqualTo(HttpClient.Redirect.NEVER);
  }

  @Test
  void withClientSettingsUpdateRedirectsForJdk() {
    TestRestTemplate template = new TestRestTemplate(
            new RestTemplateBuilder().requestFactoryBuilder(ClientHttpRequestFactoryBuilder.jdk()));
    assertThat(getJdkHttpClient(template).followRedirects()).isEqualTo(HttpClient.Redirect.NORMAL);
    assertThat(getJdkHttpClient(
            template.withClientSettings((settings) -> settings.withRedirects(HttpRedirects.DONT_FOLLOW)))
            .followRedirects()).isEqualTo(HttpClient.Redirect.NEVER);
  }

  private RequestConfig getRequestConfig(TestRestTemplate template) {
    ClientHttpRequestFactory requestFactory = template.getRestTemplate().getRequestFactory();
    return (RequestConfig) Extractors.byName("httpClient.defaultConfig").apply(requestFactory);
  }

  private @Nullable RedirectStrategy getRedirectStrategy(@Nullable RestTemplateBuilder builder,
          HttpClientOption... httpClientOptions) {
    builder = (builder != null) ? builder : new RestTemplateBuilder();
    TestRestTemplate template = new TestRestTemplate(builder, null, null, httpClientOptions);
    return getRedirectStrategy(template);
  }

  private @Nullable RedirectStrategy getRedirectStrategy(TestRestTemplate template) {
    ClientHttpRequestFactory requestFactory = template.getRestTemplate().getRequestFactory();
    Object chain = Extractors.byName("httpClient.execChain").apply(requestFactory);
    while (chain != null) {
      Object handler = Extractors.byName("handler").apply(chain);
      if (handler instanceof RedirectExec) {
        return (RedirectStrategy) Extractors.byName("redirectStrategy").apply(handler);
      }
      chain = Extractors.byName("next").apply(chain);
    }
    return null;
  }

  private boolean isFollowStrategy(RedirectStrategy redirectStrategy) {
    return redirectStrategy instanceof DefaultRedirectStrategy;
  }

  private boolean isDontFollowStrategy(RedirectStrategy redirectStrategy) {
    return redirectStrategy.getClass().getName().contains("NoFollow");
  }

  private HttpClient getJdkHttpClient(TestRestTemplate template) {
    JdkClientHttpRequestFactory requestFactory = (JdkClientHttpRequestFactory) template.getRestTemplate()
            .getRequestFactory();
    HttpClient httpClient = (HttpClient) ReflectionTestUtils.getField(requestFactory, "httpClient");
    assertThat(httpClient).isNotNull();
    return httpClient;
  }

  @Test
  void restOperationsAreAvailable() {
    RestTemplate delegate = mock(RestTemplate.class);
    given(delegate.getRequestFactory()).willReturn(new JdkClientHttpRequestFactory());
    given(delegate.getUriTemplateHandler()).willReturn(new DefaultUriBuilderFactory());
    RestTemplateBuilder builder = mock(RestTemplateBuilder.class);
    given(builder.build()).willReturn(delegate);
    TestRestTemplate restTemplate = new TestRestTemplate(builder);
    ReflectionUtils.doWithMethods(RestOperations.class, new MethodCallback() {

      @Override
      public void doWith(Method method) {
        Method equivalent = ReflectionUtils.findMethod(TestRestTemplate.class, method.getName(),
                method.getParameterTypes());
        assertThat(equivalent).as("Method %s not found", method).isNotNull();
        assertThat(Modifier.isPublic(equivalent.getModifiers()))
                .as("Method %s should have been public", equivalent)
                .isTrue();
        try {
          equivalent.invoke(restTemplate, mockArguments(method.getParameterTypes()));
        }
        catch (Exception ex) {
          throw new IllegalStateException(ex);
        }
      }

      private Object[] mockArguments(Class<?>[] parameterTypes) throws Exception {
        Object[] arguments = new Object[parameterTypes.length];
        for (int i = 0; i < parameterTypes.length; i++) {
          arguments[i] = mockArgument(parameterTypes[i]);
        }
        return arguments;
      }

      @SuppressWarnings("rawtypes")
      private Object mockArgument(Class<?> type) throws Exception {
        if (String.class.equals(type)) {
          return "String";
        }
        if (Object[].class.equals(type)) {
          return new Object[0];
        }
        if (URI.class.equals(type)) {
          return new URI("http://localhost");
        }
        if (HttpMethod.class.equals(type)) {
          return HttpMethod.GET;
        }
        if (Class.class.equals(type)) {
          return Object.class;
        }
        if (RequestEntity.class.equals(type)) {
          return new RequestEntity(HttpMethod.GET, new URI("http://localhost"));
        }
        return mock(type);
      }

    }, (method) -> Modifier.isPublic(method.getModifiers()));

  }

  @Test
  void withBasicAuthAddsBasicAuthWhenNotAlreadyPresent() {
    TestRestTemplate original = new TestRestTemplate();
    TestRestTemplate basicAuth = original.withBasicAuth("user", "password");
    assertThat(getConverterClasses(original)).containsExactlyElementsOf(getConverterClasses(basicAuth).toList());
    assertThat(basicAuth.getRestTemplate().getInterceptors()).isEmpty();
    assertBasicAuthorizationCredentials(original, null, null);
    assertBasicAuthorizationCredentials(basicAuth, "user", "password");
  }

  @Test
  void withBasicAuthReplacesBasicAuthWhenAlreadyPresent() {
    TestRestTemplate original = new TestRestTemplate("foo", "bar").withBasicAuth("replace", "replace");
    TestRestTemplate basicAuth = original.withBasicAuth("user", "password");
    assertThat(getConverterClasses(basicAuth)).containsExactlyElementsOf(getConverterClasses(original).toList());
    assertBasicAuthorizationCredentials(original, "replace", "replace");
    assertBasicAuthorizationCredentials(basicAuth, "user", "password");
  }

  private Stream<Class<?>> getConverterClasses(TestRestTemplate testRestTemplate) {
    return testRestTemplate.getRestTemplate().getMessageConverters().stream().map(Object::getClass);
  }

  @Test
  void withBasicAuthShouldUseNoOpErrorHandler() {
    TestRestTemplate originalTemplate = new TestRestTemplate("foo", "bar");
    ResponseErrorHandler errorHandler = mock(ResponseErrorHandler.class);
    originalTemplate.getRestTemplate().setErrorHandler(errorHandler);
    TestRestTemplate basicAuthTemplate = originalTemplate.withBasicAuth("user", "password");
    assertThat(basicAuthTemplate.getRestTemplate().getErrorHandler()).isInstanceOf(NoOpResponseErrorHandler.class);
  }

  @Test
  void exchangeWithRelativeTemplatedUrlRequestEntity() throws Exception {
    RequestEntity<Void> entity = RequestEntity.get("/a/b/c.{ext}", "txt").build();
    TestRestTemplate template = new TestRestTemplate();
    ClientHttpRequestFactory requestFactory = mock(ClientHttpRequestFactory.class);
    MockClientHttpRequest request = new MockClientHttpRequest();
    request.setResponse(new MockClientHttpResponse(new byte[0], HttpStatus.OK));
    URI absoluteUri = URI.create("http://localhost:8080/a/b/c.txt");
    given(requestFactory.createRequest(eq(absoluteUri), eq(HttpMethod.GET))).willReturn(request);
    template.getRestTemplate().setRequestFactory(requestFactory);
    template.setUriTemplateHandler(LocalTestWebServer.of(Scheme.HTTP, 8080).uriBuilderFactory());
    template.exchange(entity, String.class);
    then(requestFactory).should().createRequest(eq(absoluteUri), eq(HttpMethod.GET));
  }

  @Test
  void exchangeWithAbsoluteTemplatedUrlRequestEntity() throws Exception {
    RequestEntity<Void> entity = RequestEntity.get("https://api.example.com/a/b/c.{ext}", "txt").build();
    TestRestTemplate template = new TestRestTemplate();
    ClientHttpRequestFactory requestFactory = mock(ClientHttpRequestFactory.class);
    MockClientHttpRequest request = new MockClientHttpRequest();
    request.setResponse(new MockClientHttpResponse(new byte[0], HttpStatus.OK));
    URI absoluteUri = URI.create("https://api.example.com/a/b/c.txt");
    given(requestFactory.createRequest(eq(absoluteUri), eq(HttpMethod.GET))).willReturn(request);
    template.getRestTemplate().setRequestFactory(requestFactory);
    template.exchange(entity, String.class);
    then(requestFactory).should().createRequest(eq(absoluteUri), eq(HttpMethod.GET));
  }

  @Test
  void deleteHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(TestRestTemplate::delete);
  }

  @Test
  void exchangeWithRequestEntityAndClassHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling((testRestTemplate, relativeUri) -> testRestTemplate
            .exchange(new RequestEntity<>(HttpMethod.GET, relativeUri), String.class));
  }

  @Test
  void exchangeWithRequestEntityAndParameterizedTypeReferenceHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling((testRestTemplate, relativeUri) -> testRestTemplate
            .exchange(new RequestEntity<>(HttpMethod.GET, relativeUri), new ParameterizedTypeReference<String>() {
            }));
  }

  @Test
  void exchangeHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling((testRestTemplate, relativeUri) -> testRestTemplate.exchange(relativeUri,
            HttpMethod.GET, new HttpEntity<>(new byte[0]), String.class));
  }

  @Test
  void exchangeWithParameterizedTypeReferenceHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling((testRestTemplate, relativeUri) -> testRestTemplate.exchange(relativeUri,
            HttpMethod.GET, new HttpEntity<>(new byte[0]), new ParameterizedTypeReference<String>() {
            }));
  }

  @Test
  void executeHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(
            (testRestTemplate, relativeUri) -> testRestTemplate.execute(relativeUri, HttpMethod.GET, null, null));
  }

  @Test
  void getForEntityHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(
            (testRestTemplate, relativeUri) -> testRestTemplate.getForEntity(relativeUri, String.class));
  }

  @Test
  void getForObjectHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(
            (testRestTemplate, relativeUri) -> testRestTemplate.getForObject(relativeUri, String.class));
  }

  @Test
  void headForHeadersHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(TestRestTemplate::headForHeaders);
  }

  @Test
  void optionsForAllowHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(TestRestTemplate::optionsForAllow);
  }

  @Test
  void patchForObjectHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(
            (testRestTemplate, relativeUri) -> testRestTemplate.patchForObject(relativeUri, "hello", String.class));
  }

  @Test
  void postForEntityHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(
            (testRestTemplate, relativeUri) -> testRestTemplate.postForEntity(relativeUri, "hello", String.class));
  }

  @Test
  void postForLocationHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(
            (testRestTemplate, relativeUri) -> testRestTemplate.postForLocation(relativeUri, "hello"));
  }

  @Test
  void postForObjectHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling(
            (testRestTemplate, relativeUri) -> testRestTemplate.postForObject(relativeUri, "hello", String.class));
  }

  @Test
  void putHandlesRelativeUris() throws IOException {
    verifyRelativeUriHandling((testRestTemplate, relativeUri) -> testRestTemplate.put(relativeUri, "hello"));
  }

  private void verifyRelativeUriHandling(TestRestTemplateCallback callback) throws IOException {
    ClientHttpRequestFactory requestFactory = mock(ClientHttpRequestFactory.class);
    MockClientHttpRequest request = new MockClientHttpRequest();
    request.setResponse(new MockClientHttpResponse(new byte[0], HttpStatus.OK));
    URI absoluteUri = URI.create("http://localhost:8080/a/b/c.txt?param=%7Bsomething%7D");
    given(requestFactory.createRequest(eq(absoluteUri), any(HttpMethod.class))).willReturn(request);
    TestRestTemplate template = new TestRestTemplate();
    template.getRestTemplate().setRequestFactory(requestFactory);
    template.setUriTemplateHandler(LocalTestWebServer.of(Scheme.HTTP, 8080).uriBuilderFactory());
    callback.doWithTestRestTemplate(template, URI.create("/a/b/c.txt?param=%7Bsomething%7D"));
    then(requestFactory).should().createRequest(eq(absoluteUri), any(HttpMethod.class));
  }

  private void assertBasicAuthorizationCredentials(TestRestTemplate testRestTemplate, @Nullable String username,
          @Nullable String password) {
    ClientHttpRequest request = ReflectionTestUtils.invokeMethod(testRestTemplate.getRestTemplate(),
            "createRequest", URI.create("http://localhost"), HttpMethod.POST);
    assertThat(request).isNotNull();
    if (username == null) {
      assertThat(request.getHeaders().names()).doesNotContain(HttpHeaders.AUTHORIZATION);
    }
    else {
      assertThat(request.getHeaders().names()).contains(HttpHeaders.AUTHORIZATION);
      assertThat(request.getHeaders().get(HttpHeaders.AUTHORIZATION)).containsExactly("Basic "
              + Base64.getEncoder().encodeToString(String.format("%s:%s", username, password).getBytes()));
    }

  }

  interface TestRestTemplateCallback {

    void doWithTestRestTemplate(TestRestTemplate testRestTemplate, URI relativeUri);

  }

  static class TestClientHttpRequestFactory extends JdkClientHttpRequestFactory {

  }

}
