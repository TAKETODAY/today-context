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

package infra.web.handler.function;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.util.Collections;
import java.util.List;
import java.util.Map;

import infra.core.ParameterizedTypeReference;
import infra.core.ResolvableType;
import infra.http.HttpCookie;
import infra.http.HttpInputMessage;
import infra.http.HttpMethod;
import infra.http.MediaType;
import infra.http.converter.GenericHttpMessageConverter;
import infra.http.converter.HttpMessageConverter;
import infra.http.converter.SmartHttpMessageConverter;
import infra.http.converter.StringHttpMessageConverter;
import infra.http.server.PathContainer;
import infra.validation.BindException;
import infra.web.HandlerMatchingMetadata;
import infra.web.HttpMediaTypeNotSupportedException;
import infra.web.accept.ApiVersionStrategy;
import infra.web.mock.MockRequest;
import infra.web.mock.MockCookie;
import infra.web.mock.MockServerHttpExchange;
import infra.web.multipart.Part;
import infra.web.util.pattern.PathPatternParser;
import infra.web.view.PathPatternsTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * @author Arjen Poutsma
 */
class DefaultServerRequestBuilderTests {

  private final List<HttpMessageConverter<?>> messageConverters =
          Collections.singletonList(new StringHttpMessageConverter());

  @Test
  void from() throws IOException {
    MockRequest request = PathPatternsTestUtils.initRequest("POST", "https://example.com", true);
    request.addHeader("foo", "bar");
    request.setCookies(new MockCookie("foo", "bar"));
    request.addParameter("foo", "bar");
    request.setRemoteHost("127.0.0.1");
    request.setRemotePort(80);

    MockServerHttpExchange context = new MockServerHttpExchange(null, request, null);
    context.setAttribute("foo", "bar");

    ServerRequest other = ServerRequest.create(context, messageConverters);

    ServerRequest result = ServerRequest.from(other)
            .method(HttpMethod.HEAD)
            .header("baz", "qux")
            .headers(httpHeaders -> httpHeaders.setOrRemove("quux", "quuz"))
            .cookie("baz", "qux")
            .cookies(cookies -> cookies.setOrRemove("quux", new HttpCookie("quux", "quuz")))
            .attribute("baz", "qux")
            .attributes(attributes -> attributes.put("quux", "quuz"))
            .param("baz", "qux")
            .params(params -> params.setOrRemove("quux", "quuz"))
            .body("baz")
            .build();

    assertThat(result.method()).isEqualTo(HttpMethod.HEAD);
    assertThat(result.headers().asHttpHeaders().getFirst("foo")).isEqualTo("bar");
    assertThat(result.headers().asHttpHeaders().getFirst("baz")).isEqualTo("qux");
    assertThat(result.headers().asHttpHeaders().getFirst("quux")).isEqualTo("quuz");

    assertThat(result.cookies().getFirst("foo").getValue()).isEqualTo("bar");
    assertThat(result.cookies().getFirst("baz").getValue()).isEqualTo("qux");
    assertThat(result.cookies().getFirst("quux").getValue()).isEqualTo("quuz");

    assertThat(result.attributes().get("foo")).isEqualTo("bar");
    assertThat(result.attributes().get("baz")).isEqualTo("qux");
    assertThat(result.attributes().get("quux")).isEqualTo("quuz");

    assertThat(result.params().getFirst("foo")).isEqualTo("bar");
    assertThat(result.params().getFirst("baz")).isEqualTo("qux");
    assertThat(result.params().getFirst("quux")).isEqualTo("quuz");

    assertThat(result.remoteAddress()).isEqualTo(InetSocketAddress.createUnresolved("127.0.0.1", 80));

    String body = result.body(String.class);
    assertThat(body).isEqualTo("baz");
  }

  @Test
  void appliesUriAndAddressOverridesWhileRetainingExchangeMetadata() {
    MockRequest request = PathPatternsTestUtils.initRequest("POST", "https://example.com/items/42", true);
    request.setContentType(MediaType.MULTIPART_FORM_DATA_VALUE);
    Part part = mock(Part.class);
    given(part.getName()).willReturn("file");
    request.addPart(part);
    var exchange = new MockServerHttpExchange(null, request, null);
    var strategy = mock(ApiVersionStrategy.class);
    var parser = PathPatternParser.defaultInstance;
    var path = exchange.getRequestPath();
    var address = InetSocketAddress.createUnresolved("proxy.example", 8080);
    var uri = URI.create("https://proxy.example/new");
    ServerRequest result = ServerRequest.from(ServerRequest.create(exchange, messageConverters, strategy))
            .uri(uri).remoteAddress(address)
            .attribute(RouterFunctions.URI_TEMPLATE_VARIABLES_ATTRIBUTE, Map.of("item", "fallback"))
            .build();

    assertThat(result.methodAsString()).isEqualTo("POST");
    assertThat(result.uri()).isEqualTo(uri);
    assertThat(result.uriBuilder().build()).isEqualTo(uri);
    assertThat(result.remoteAddress()).isEqualTo(address);
    assertThat(result.requestPath()).isSameAs(path);
    assertThat(result.apiVersionStrategy()).isSameAs(strategy);
    assertThat(result.messageConverters()).containsExactlyElementsOf(messageConverters);
    assertThat(result.parts().get("file")).containsExactly(part);
    assertThat(result.pathVariables()).containsEntry("item", "fallback");

    PathContainer lookupPath = PathContainer.parsePath("/items/42");
    HandlerMatchingMetadata.set(exchange, new HandlerMatchingMetadata(this, lookupPath.value(),
            lookupPath, parser.parse("/items/{item}"), parser));
    assertThat(result.pathVariables()).containsEntry("item", "42");
  }

  @Test
  void bindsFromTheUnderlyingExchangeAndReportsTypeMismatches() throws Exception {
    MockRequest request = PathPatternsTestUtils.initRequest("GET", "https://example.com/items", true);
    request.setParameter("quantity", "12");
    var exchange = new MockServerHttpExchange(null, request, null);
    ServerRequest result = ServerRequest.from(ServerRequest.create(exchange, messageConverters)).build();

    assertThat(result.pathVariables()).isEmpty();
    assertThat(result.bind(Order.class, binder -> binder.setDeclarativeBinding(true))).isEqualTo(new Order(12));

    request.setParameter("quantity", "not a number");
    var invalid = new MockServerHttpExchange(null, request, null);
    ServerRequest invalidResult = ServerRequest.from(ServerRequest.create(invalid, messageConverters)).build();
    assertThatExceptionOfType(BindException.class)
            .isThrownBy(() -> invalidResult.bind(Order.class, binder -> binder.setDeclarativeBinding(true)))
            .satisfies(ex -> assertThat(ex.getFieldError("quantity")).isNotNull());
  }

  @Test
  @SuppressWarnings("unchecked")
  void readsParameterizedBodiesWithGenericAndSmartConverters() throws Exception {
    var type = new ParameterizedTypeReference<List<String>>() { };
    GenericHttpMessageConverter<List<String>> generic = mock(GenericHttpMessageConverter.class);
    SmartHttpMessageConverter<List<String>> smart = mock(SmartHttpMessageConverter.class);
    given(generic.canRead(type.getType(), List.class, MediaType.APPLICATION_JSON)).willReturn(true);
    given(generic.read(eq(type.getType()), eq(List.class), any(HttpInputMessage.class))).willReturn(List.of("generic"));
    ResolvableType resolvableType = ResolvableType.forType(type.getType());
    given(smart.canRead(resolvableType, MediaType.APPLICATION_JSON)).willReturn(true);
    given(smart.read(eq(resolvableType), any(HttpInputMessage.class), isNull())).willAnswer(invocation -> {
      HttpInputMessage input = invocation.getArgument(1);
      assertThat(input.getHeaders().getContentType()).isEqualTo(MediaType.APPLICATION_JSON);
      try (var body = input.getBody()) {
        assertThat(body.markSupported()).isTrue();
        assertThat(body.available()).isEqualTo(4);
        body.mark(4);
        assertThat(body.read()).isEqualTo('d');
        assertThat(body.skip(1)).isEqualTo(1);
        byte[] buffer = new byte[2];
        assertThat(body.read(buffer)).isEqualTo(2);
        assertThat(buffer).containsExactly((byte) 't', (byte) 'a');
        body.reset();
        assertThat(body.read(buffer, 1, 1)).isEqualTo(1);
        assertThat(buffer[1]).isEqualTo((byte) 'd');
      }
      return List.of("smart");
    });

    assertThat(requestWithBody(generic).body(type)).containsExactly("generic");
    assertThat(requestWithBody(smart).body(type)).containsExactly("smart");
    assertThatExceptionOfType(HttpMediaTypeNotSupportedException.class)
            .isThrownBy(() -> requestWithBody(new StringHttpMessageConverter()).body(type))
            .satisfies(ex -> assertThat(ex.getContentType()).isEqualTo(MediaType.APPLICATION_JSON));
  }

  private ServerRequest requestWithBody(HttpMessageConverter<?> converter) {
    var request = PathPatternsTestUtils.initRequest("POST", "https://example.com/items", true);
    var exchange = new MockServerHttpExchange(null, request, null);
    return ServerRequest.from(ServerRequest.create(exchange, List.of(converter)))
            .header("Content-Type", MediaType.APPLICATION_JSON_VALUE).body("data").build();
  }

  record Order(int quantity) { }

}
