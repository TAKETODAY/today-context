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

package infra.http.client.support;

import org.junit.jupiter.api.Test;

import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import infra.core.AttributeAccessor;
import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.HttpRequest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
class DelegatingHttpRequestTests {

  @Test
  void constructorWithValidRequest() {
    HttpRequest request = mock(HttpRequest.class);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.delegate()).isSameAs(request);
  }

  @Test
  void constructorWithNullRequestThrowsException() {
    assertThatIllegalArgumentException()
            .isThrownBy(() -> new DelegatingHttpRequest(null))
            .withMessage("delegate is required");
  }

  @Test
  void getMethodDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    when(request.getMethod()).thenReturn(HttpMethod.POST);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.getMethod()).isEqualTo(HttpMethod.POST);
  }

  @Test
  void getMethodAsStringDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    when(request.getMethodAsString()).thenReturn("POST");
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.getMethodAsString()).isEqualTo("POST");
  }

  @Test
  void getURIDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    URI uri = URI.create("http://example.com");
    when(request.getURI()).thenReturn(uri);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.getURI()).isSameAs(uri);
  }

  @Test
  void getHeadersDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    HttpHeaders headers = HttpHeaders.forWritable();
    when(request.getHeaders()).thenReturn(headers);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.getHeaders()).isSameAs(headers);
  }

  @Test
  void getAttributesDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    Map<String, Object> attributes = Map.of("key", "value");
    when(request.getAttributes()).thenReturn(attributes);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.getAttributes()).isSameAs(attributes);
  }

  @Test
  void setAttributesDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    Map<String, Object> attributes = Map.of("key", "value");
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    decorator.setAttributes(attributes);
    verify(request).setAttributes(attributes);
  }

  @Test
  void attributeNamesDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    Iterable<String> attributeNames = List.of("attr1", "attr2");
    when(request.attributeNames()).thenReturn(attributeNames);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.attributeNames()).isSameAs(attributeNames);
  }

  @Test
  void clearAttributesDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    decorator.clearAttributes();
    verify(request).clearAttributes();
  }

  @Test
  void computeAttributeDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    Function<String, String> computeFunction = s -> "computed";
    when(request.computeAttribute("name", computeFunction)).thenReturn("computed");
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.computeAttribute("name", computeFunction)).isEqualTo("computed");
  }

  @Test
  void copyFromDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    AttributeAccessor source = mock(AttributeAccessor.class);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    decorator.copyAttributeFrom(source);
    verify(request).copyAttributeFrom(source);
  }

  @Test
  void getAttributeDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    when(request.getAttribute("name")).thenReturn("value");
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.getAttribute("name")).isEqualTo("value");
  }

  @Test
  void getAttributeNamesDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    String[] attributeNames = { "attr1", "attr2" };
    when(request.getAttributeNames()).thenReturn(attributeNames);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.getAttributeNames()).isSameAs(attributeNames);
  }

  @Test
  void hasAttributeDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    when(request.hasAttribute("name")).thenReturn(true);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.hasAttribute("name")).isTrue();
  }

  @Test
  void hasAttributesDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    when(request.hasAttributes()).thenReturn(true);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.hasAttributes()).isTrue();
  }

  @Test
  void removeAttributeDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    when(request.removeAttribute("name")).thenReturn("value");
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    assertThat(decorator.removeAttribute("name")).isEqualTo("value");
  }

  @Test
  void setAttributeDelegatesToWrappedRequest() {
    HttpRequest request = mock(HttpRequest.class);
    DelegatingHttpRequest decorator = new DelegatingHttpRequest(request);
    decorator.setAttribute("name", "value");
    verify(request).setAttribute("name", "value");
  }

}