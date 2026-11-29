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

package infra.web.handler.result;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.mockito.Mockito;
import org.reactivestreams.Publisher;

import java.util.Collections;
import java.time.Duration;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

import infra.web.ServerHttpExchange;
import infra.core.ResolvableType;
import infra.http.MediaType;
import infra.http.ResponseEntity;
import infra.http.converter.HttpMessageConverter;
import infra.http.converter.json.JacksonJsonHttpMessageConverter;
import infra.web.mock.MockServerHttpExchange;
import infra.web.mock.MockRequest;
import infra.web.mock.MockAsyncContext;
import infra.web.mock.MockResponse;
import infra.web.async.WebAsyncRequest;
import infra.web.async.WebAsyncManager;
import infra.web.handler.method.HandlerMethod;
import infra.web.mock.StandardMockWebAsyncRequest;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

import static infra.core.ResolvableType.forClassWithGenerics;
import static infra.web.ResolvableMethod.on;
import static infra.web.handler.result.ResponseBodyEmitter.forChunkedTransferEncoding;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0 2022/5/28 15:37
 */
class ResponseBodyEmitterReturnValueHandlerTests {

  private ResponseBodyEmitterReturnValueHandler handler;

  private MockRequest request;

  private MockResponse response;

  private MockServerHttpExchange webRequest;

  @BeforeEach
  public void setup() throws Exception {

    List<HttpMessageConverter<?>> converters =
            Collections.singletonList(new JacksonJsonHttpMessageConverter());

    this.handler = new ResponseBodyEmitterReturnValueHandler(converters);
    this.request = new MockRequest();
    this.response = new MockResponse();
    this.webRequest = new MockServerHttpExchange(null, this.request, this.response);

    WebAsyncRequest asyncRequest = new StandardMockWebAsyncRequest(this.request, this.response);
    webRequest.setAsyncRequest(asyncRequest);
    this.request.setAsyncSupported(true);
  }

  @Test
  public void supportsHandlerMethods() throws Exception {

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(ResponseBodyEmitter.class), null)).isTrue();

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(SseEmitter.class), null)).isTrue();

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(ResponseEntity.class, ResponseBodyEmitter.class), null)).isTrue();

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(Flux.class, String.class), null)).isTrue();

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(
                    ResolvableType.forClassWithGenerics(ResponseEntity.class, forClassWithGenerics(Flux.class, String.class))), null)).isTrue();
  }

  @Test
  public void doesNotSupportReturnTypes() throws Exception {

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(ResponseEntity.class, String.class))).isFalse();

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(ResolvableType.forClassWithGenerics(ResponseEntity.class,
                    forClassWithGenerics(AtomicReference.class, String.class))))).isFalse();

    assertThat(this.handler.supportsHandler(
            on(TestController.class).resolveHandlerMethod(ResponseEntity.class))).isFalse();
  }

  @Test
  void notifiesEmitterWhenAsyncStartupFails() throws Exception {
    ServerHttpExchange context = mock(ServerHttpExchange.class);
    IllegalStateException failure = new IllegalStateException("async unavailable");
    Mockito.when(context.asyncManager()).thenThrow(failure);
    ResponseBodyEmitter emitter = forChunkedTransferEncoding();
    AtomicReference<Throwable> notification = new AtomicReference<>();
    emitter.onError(notification::set);
    emitter.send("buffered");

    org.assertj.core.api.Assertions.assertThatThrownBy(() -> handler.handleReturnValue(context, null, emitter))
            .isSameAs(failure);

    assertThat(notification.get()).isSameAs(failure);
    org.assertj.core.api.Assertions.assertThatIllegalStateException()
            .isThrownBy(() -> emitter.send(List.of(new ResponseBodyEmitter.DataWithMediaType("late", MediaType.TEXT_PLAIN))))
            .withMessageContaining("async unavailable");
  }

  @Test
  void handlesNullAndRecognizesAnEmitterWithoutAHandlerMethod() throws Exception {
    ServerHttpExchange context = mock(ServerHttpExchange.class);
    assertThat(handler.supportsHandler(new Object(), forChunkedTransferEncoding())).isTrue();
    assertThat(handler.supportsHandler(new Object(), "not an emitter")).isFalse();

    handler.handleReturnValue(context, null, null);

    Mockito.verifyNoInteractions(context);
  }

  @Test
  public void responseBodyEmitter() throws Exception {
    HandlerMethod handlerMethod = on(TestController.class).resolveHandlerMethod(ResponseBodyEmitter.class);
    ResponseBodyEmitter emitter = forChunkedTransferEncoding();
    this.handler.handleReturnValue(webRequest, handlerMethod, emitter);

    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(this.response.getContentAsString()).isEqualTo("");

    SimpleBean bean = new SimpleBean();
    bean.setId(1L);
    bean.setName("Joe");
    emitter.send(bean);
    emitter.send("\n");

    bean.setId(2L);
    bean.setName("John");
    emitter.send(bean);
    emitter.send("\n");

    bean.setId(3L);
    bean.setName("Jason");
    emitter.send(bean);

    assertThat(this.response.getContentAsString()).isEqualTo(("{\"id\":1,\"name\":\"Joe\"}\n" +
            "{\"id\":2,\"name\":\"John\"}\n" +
            "{\"id\":3,\"name\":\"Jason\"}"));

    MockAsyncContext asyncContext = this.request.getAsyncContext();
    assertThat(asyncContext.getConcurrentResult().isDone()).isFalse();

    emitter.complete();
    assertThat(asyncContext.getConcurrentResult().isSuccess()).isTrue();
  }

  @Test
  public void responseBodyEmitterWithTimeoutValue() throws Exception {
    WebAsyncRequest asyncRequest = mock(WebAsyncRequest.class);
    webRequest.setAsyncRequest(asyncRequest);

    ResponseBodyEmitter emitter = ResponseBodyEmitter.forChunkedTransferEncoding(Duration.ofSeconds(19));
    emitter.onTimeout(Mockito.mock(Runnable.class));
    emitter.onCompletion(Mockito.mock(Runnable.class));

    HandlerMethod handlerMethod = on(TestController.class).resolveHandlerMethod(ResponseBodyEmitter.class);
    this.handler.handleReturnValue(webRequest, handlerMethod, emitter);

    verify(asyncRequest).setTimeout(Duration.ofSeconds(19));
    verify(asyncRequest).addTimeoutHandler(ArgumentMatchers.any(Runnable.class));
    verify(asyncRequest, times(1)).addCompletionHandler(ArgumentMatchers.any(Runnable.class));
    verify(asyncRequest).startAsync();
  }

  @SuppressWarnings("unchecked")
  @Test
  public void responseBodyEmitterWithErrorValue() throws Exception {

    WebAsyncRequest asyncRequest = mock(WebAsyncRequest.class);
    webRequest.setAsyncRequest(asyncRequest);

    ResponseBodyEmitter emitter = ResponseBodyEmitter.forChunkedTransferEncoding(Duration.ofSeconds(19));
    emitter.onError(Mockito.mock(Consumer.class));
    emitter.onCompletion(Mockito.mock(Runnable.class));

    HandlerMethod type = on(TestController.class).resolveHandlerMethod(ResponseBodyEmitter.class);
    this.handler.handleReturnValue(webRequest, type, emitter);

    verify(asyncRequest).addErrorHandler(ArgumentMatchers.any(Consumer.class));
    verify(asyncRequest, times(1)).addCompletionHandler(ArgumentMatchers.any(Runnable.class));
    verify(asyncRequest).startAsync();
  }

  @Test
  public void sseEmitter() throws Exception {
    HandlerMethod type = on(TestController.class).resolveHandlerMethod(SseEmitter.class);
    SseEmitter emitter = ResponseBodyEmitter.forServerSentEvents();
    this.handler.handleReturnValue(webRequest, type, emitter);

    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(this.response.getStatus()).isEqualTo(200);

    SimpleBean bean1 = new SimpleBean();
    bean1.setId(1L);
    bean1.setName("Joe");

    SimpleBean bean2 = new SimpleBean();
    bean2.setId(2L);
    bean2.setName("John");

    emitter.send(SseEmitter.event().
            comment("a test").name("update").id("1").reconnectTime(5000L).data(bean1).data(bean2));

    assertThat(this.response.getContentType()).isEqualTo("text/event-stream");
    assertThat(this.response.getContentAsString()).isEqualTo((":a test\n" +
            "event:update\n" +
            "id:1\n" +
            "retry:5000\n" +
            "data: {\"id\":1,\"name\":\"Joe\"}\n" +
            "data: {\"id\":2,\"name\":\"John\"}\n" +
            "\n"));
  }

  @Test
  public void responseBodyFlux() throws Exception {

    this.request.addHeader("Accept", "text/event-stream");

    HandlerMethod type = on(TestController.class).resolveHandlerMethod(Flux.class, String.class);
    Sinks.Many<String> sink = Sinks.many().unicast().onBackpressureBuffer();
    this.handler.handleReturnValue(webRequest, type, sink.asFlux());

    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(this.response.getStatus()).isEqualTo(200);

    sink.tryEmitNext("foo");
    sink.tryEmitNext("bar");
    sink.tryEmitNext("baz");
    sink.tryEmitComplete();

    assertThat(this.response.getContentType()).isEqualTo("text/event-stream");
    assertThat(this.response.getContentAsString()).isEqualTo("data: foo\n\ndata: bar\n\ndata: baz\n\n");
  }

  @Test // gh-21972
  public void responseBodyFluxWithError() throws Exception {
    this.request.addHeader("Accept", "text/event-stream");
    IllegalStateException ex = new IllegalStateException("wah wah");
    HandlerMethod type = on(TestController.class).resolveHandlerMethod(Flux.class, String.class);
    this.handler.handleReturnValue(webRequest, type, Flux.error(ex));

    assertThat(this.request.isAsyncStarted()).isTrue();

    WebAsyncManager asyncManager = webRequest.asyncManager();
    assertThat(asyncManager.getConcurrentResult()).isSameAs(ex);
    assertThat(this.response.getContentType()).isEqualTo("text/event-stream");
  }

  @Test
  public void responseEntitySse() throws Exception {
    HandlerMethod type = on(TestController.class).resolveHandlerMethod(ResponseEntity.class, SseEmitter.class);
    SseEmitter emitter = ResponseBodyEmitter.forServerSentEvents(null, null);
    ResponseEntity<SseEmitter> entity = ResponseEntity.ok().header("foo", "bar").body(emitter);
    this.handler.handleReturnValue(webRequest, type, entity);
    emitter.complete();

    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(this.response.getStatus()).isEqualTo(200);
    assertThat(this.response.getContentType()).isEqualTo("text/event-stream");
    assertThat(this.response.getHeader("foo")).isEqualTo("bar");
  }

  @Test
  public void responseEntitySseNoContent() throws Exception {
    HandlerMethod type = on(TestController.class).resolveHandlerMethod(ResponseEntity.class, SseEmitter.class);
    ResponseEntity<?> entity = ResponseEntity.noContent().header("foo", "bar").build();
    this.handler.handleReturnValue(webRequest, type, entity);

    assertThat(this.request.isAsyncStarted()).isFalse();
    assertThat(this.response.getStatus()).isEqualTo(204);
    assertThat(this.response.getHeaders("foo")).isEqualTo(Collections.singletonList("bar"));
  }

  @Test
  public void responseEntityFlux() throws Exception {

    Sinks.Many<String> sink = Sinks.many().unicast().onBackpressureBuffer();
    ResponseEntity<Flux<String>> entity = ResponseEntity.ok().body(sink.asFlux());
    ResolvableType bodyType = forClassWithGenerics(Flux.class, String.class);
    HandlerMethod type = on(TestController.class).resolveHandlerMethod(ResponseEntity.class, bodyType);
    this.handler.handleReturnValue(webRequest, type, entity);

    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(this.response.getStatus()).isEqualTo(200);

    sink.tryEmitNext("foo");
    sink.tryEmitNext("bar");
    sink.tryEmitNext("baz");
    sink.tryEmitComplete();

    assertThat(this.response.getContentType()).isEqualTo("text/plain");
    assertThat(this.response.getContentAsString()).isEqualTo("foobarbaz");
  }

  @Test
  public void responseEntityFluxWithCustomHeader() throws Exception {

    Sinks.Many<SimpleBean> sink = Sinks.many().unicast().onBackpressureBuffer();
    ResponseEntity<Flux<SimpleBean>> entity = ResponseEntity.ok().header("x-foo", "bar").body(sink.asFlux());
    ResolvableType bodyType = forClassWithGenerics(Flux.class, SimpleBean.class);
    HandlerMethod type = on(TestController.class).resolveHandlerMethod(ResponseEntity.class, bodyType);
    this.handler.handleReturnValue(webRequest, type, entity);
    webRequest.flush();
    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(this.response.getStatus()).isEqualTo(200);
    assertThat(this.response.getHeader("x-foo")).isEqualTo("bar");
    assertThat(this.response.isCommitted()).isFalse();
  }

  @Test
  void responseEntityFluxSseWithPresetContentType() throws Exception {
    ResponseEntity<Publisher<?>> entity = ResponseEntity.ok()
            .contentType(MediaType.TEXT_EVENT_STREAM).body(Flux.just("foo", "bar"));

    var handlerMethod = on(TestController.class).resolveHandlerMethod(ResponseEntity.class, Publisher.class);
    this.handler.handleReturnValue(webRequest, handlerMethod, entity);
    webRequest.flush();

    assertThat(this.request.isAsyncStarted()).isTrue();
    assertThat(this.response.getStatus()).isEqualTo(200);
    assertThat(this.response.getContentType()).isEqualTo("text/event-stream");
    assertThat(this.response.getContentAsString()).isEqualTo("data: foo\n\ndata: bar\n\n");
  }

  @Test
  void responseEntityMono() throws Exception {

    ResponseEntity<Publisher<?>> entity = ResponseEntity.ok()
            .contentType(MediaType.TEXT_PLAIN)
            .header("X-Custom", "value")
            .body(Mono.just("foo"));

    ResolvableType bodyType = forClassWithGenerics(Mono.class, String.class);
    var handlerMethod = on(TestController.class).resolveHandlerMethod(ResponseEntity.class, bodyType);

    this.handler.handleReturnValue(webRequest, handlerMethod, entity);
    webRequest.flush();

    assertThat(this.response.getStatus()).isEqualTo(200);
    assertThat(this.response.getHeaders("Content-Type")).containsExactly("text/plain");
    assertThat(this.response.getHeaders("X-Custom")).containsExactly("value");

    assertThat(webRequest.isConcurrentHandlingStarted()).isTrue();

    assertThat(webRequest.asyncManager().getConcurrentResult()).isEqualTo("foo");
  }

  @SuppressWarnings("unused")
  private static class TestController {

    private ResponseBodyEmitter h1() { return null; }

    private ResponseEntity<ResponseBodyEmitter> h2() { return null; }

    private SseEmitter h3() { return null; }

    private ResponseEntity<SseEmitter> h4() { return null; }

    private ResponseEntity<String> h5() { return null; }

    private ResponseEntity<AtomicReference<String>> h6() { return null; }

    private ResponseEntity<?> h7() { return null; }

    private Flux<String> h8() { return null; }

    private ResponseEntity<Flux<String>> h9() { return null; }

    private ResponseEntity<Flux<SimpleBean>> h10() { return null; }

    private ResponseEntity<Publisher<?>> h11() { return null; }

    private ResponseEntity<Mono<String>> h12() { return null; }

  }

  @SuppressWarnings("unused")
  private static class SimpleBean {

    private Long id;

    private String name;

    public Long getId() {
      return id;
    }

    public void setId(Long id) {
      this.id = id;
    }

    public String getName() {
      return name;
    }

    public void setName(String name) {
      this.name = name;
    }
  }

}
