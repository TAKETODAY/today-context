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

package infra.web.handler.method;

import org.apache.groovy.util.Maps;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.lang.reflect.Method;
import java.lang.reflect.Type;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.core.MethodParameter;
import infra.http.HttpHeaders;
import infra.http.HttpInputMessage;
import infra.http.HttpStatus;
import infra.http.MediaType;
import infra.http.ResponseEntity;
import infra.http.converter.HttpMessageConverter;
import infra.http.converter.StringHttpMessageConverter;
import infra.http.converter.json.JacksonJsonHttpMessageConverter;
import infra.session.config.EnableSession;
import infra.ui.Model;
import infra.ui.ModelMap;
import infra.web.BindingContext;
import infra.web.ServerHttpExchange;
import infra.web.RedirectModel;
import infra.web.RedirectModelManager;
import infra.web.annotation.ControllerAdvice;
import infra.web.annotation.RequestBody;
import infra.web.annotation.RequestParam;
import infra.web.annotation.ResponseBody;
import infra.web.bind.annotation.ModelAttribute;
import infra.web.bind.support.WebBindingInitializer;
import infra.web.config.annotation.EnableWebMvc;
import infra.web.handler.ReturnValueHandlerManager;
import infra.web.handler.method.support.HttpEntityMethodProcessor;
import infra.web.handler.method.support.RequestResponseBodyAdviceChain;
import infra.web.handler.method.support.RequestResponseBodyMethodProcessor;
import infra.web.handler.result.ResponseBodyEmitter;
import infra.web.handler.result.SseEmitter;
import infra.web.mock.MockServerHttpExchange;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.testfixture.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0 2023/11/10 15:24
 */
class RequestMappingHandlerAdapterTests {

  @Test
  void registeredAdapterUsesTheConfiguredOrderAndRejectsNonMethodHandlers() {
    var adapter = new RequestMappingHandlerAdapter();
    adapter.setOrder(-10);

    assertThat(adapter.getOrder()).isEqualTo(-10);
    assertThat(adapter.supports(new Object())).isFalse();
  }

  private RequestMappingHandlerAdapter handlerAdapter;

  private MockRequest request;

  private MockResponse response;

  private AnnotationConfigApplicationContext webAppContext;

  private MockServerHttpExchange context;

  private final AnnotationConfigApplicationContext parent = new AnnotationConfigApplicationContext(Config.class);

  @BeforeAll
  public static void setupOnce() {
    RequestMappingHandlerAdapter adapter = new RequestMappingHandlerAdapter();
    adapter.setApplicationContext(new AnnotationConfigApplicationContext(Object.class));
    adapter.afterPropertiesSet();
  }

  @BeforeEach
  public void setup() throws Exception {
    this.webAppContext = new AnnotationConfigApplicationContext();
    webAppContext.setParent(parent);
    webAppContext.refresh();

    handlerAdapter = new RequestMappingHandlerAdapter();
    handlerAdapter.setApplicationContext(this.webAppContext);
    handlerAdapter.setRedirectModelManager(webAppContext.getBean(RedirectModelManager.class));
    handlerAdapter.setControllerMethodResolver(new ControllerMethodResolver(webAppContext,
            webAppContext.getBean(ParameterResolvingRegistry.class)));

    this.request = new MockRequest("GET", "/");
    this.response = new MockResponse();

    context = new MockServerHttpExchange(webAppContext, request, response);
  }

  @EnableWebMvc
  @EnableSession
  static class Config {

  }

  @Test
  public void cacheControlWithoutSessionAttributes() throws Throwable {
    HandlerMethod handlerMethod = handlerMethod(new TestController(), "handle");
    this.handlerAdapter.setCacheSeconds(100);
    this.handlerAdapter.afterPropertiesSet();

    this.handlerAdapter.handle(context, handlerMethod);
    context.flush();
    assertThat(response.getHeader("Cache-Control")).contains("max-age");
  }

  @Test
  void responseEntityWithWildCardAndConditionalStream() throws Throwable {
    HandlerMethod handlerMethod = handlerMethod(new SseController(), "handle", String.class);
    this.handlerAdapter.afterPropertiesSet();

    this.request.setAsyncSupported(true);
    this.request.addParameter("q", "sse");

    Object result = this.handlerAdapter.handle(context, handlerMethod);

    webAppContext.getBean(ReturnValueHandlerManager.class)
            .handleReturnValue(context, handlerMethod, result);

    assertThat(this.response.getStatus()).isEqualTo(200);
    assertThat(this.response.getHeader("Content-Type")).isEqualTo("text/event-stream");
    assertThat(this.response.getContentAsString()).isEqualTo("data: event 1\n\ndata: event 2\n\n");
  }

  @Test
  public void modelAttributeAdvice() throws Throwable {
    this.webAppContext.registerSingleton("maa", ModelAttributeAdvice.class);

    HandlerMethod handlerMethod = handlerMethod(new TestController(), "handle");
    this.handlerAdapter.afterPropertiesSet();
    this.handlerAdapter.handle(context, handlerMethod);

    ModelMap model = BindingContext.obtain(context).getModel();

    assertThat(model.get("attr1")).isEqualTo("lAttr1");
    assertThat(model.get("attr2")).isEqualTo("gAttr2");
  }

  @Test
  public void prototypeControllerAdvice() throws Throwable {
    this.webAppContext.registerPrototype("maa", ModelAttributeAdvice.class);

    HandlerMethod handlerMethod = handlerMethod(new TestController(), "handle");
    this.handlerAdapter.afterPropertiesSet();
    BindingContext.set(context, new BindingContext());
    this.handlerAdapter.handle(context, handlerMethod);
    ModelMap model = BindingContext.obtain(context).getModel();

    Object instance = model.get("instance");
    context = new MockServerHttpExchange(null, request, response);
    BindingContext.set(context, new BindingContext());
    model = BindingContext.obtain(context).getModel();
    this.handlerAdapter.handle(context, handlerMethod);
    model = BindingContext.obtain(context).getModel();
    assertThat(instance).isNotSameAs(model.get("instance"));
  }

  @Test
  public void modelAttributeAdviceInParentContext() throws Throwable {
    parent.registerSingleton("maa", ModelAttributeAdvice.class);

    HandlerMethod handlerMethod = handlerMethod(new TestController(), "handle");
    this.handlerAdapter.afterPropertiesSet();

    BindingContext.set(context, new BindingContext());
    this.handlerAdapter.handle(context, handlerMethod);
    ModelMap model = BindingContext.obtain(context).getModel();

    assertThat(model.get("attr1")).isEqualTo("lAttr1");
    assertThat(model.get("attr2")).isEqualTo("gAttr2");
  }

  @Test
  public void modelAttributePackageNameAdvice() throws Throwable {
    this.webAppContext.registerSingleton("mapa", ModelAttributePackageAdvice.class);
    this.webAppContext.registerSingleton("manupa", ModelAttributeNotUsedPackageAdvice.class);

    HandlerMethod handlerMethod = handlerMethod(new TestController(), "handle");
    this.handlerAdapter.afterPropertiesSet();

    BindingContext.set(context, new BindingContext());
    this.handlerAdapter.handle(context, handlerMethod);
    ModelMap model = BindingContext.obtain(context).getModel();

    assertThat(model.get("attr1")).isEqualTo("lAttr1");
    assertThat(model.get("attr2")).isEqualTo("gAttr2");
    assertThat(model.get("attr3")).isNull();
  }

  @Test
  public void responseBodyAdvice() throws Throwable {
    parent.registerSingleton("rba", ResponseCodeSuppressingAdvice.class);

    HandlerMethod handlerMethod = handlerMethod(new TestController(), "handleBadRequest");
    this.handlerAdapter.afterPropertiesSet();

    Object handle = this.handlerAdapter.handle(context, handlerMethod);

    List<Object> rba = List.of(webAppContext.getBean("rba"));
    new HttpEntityMethodProcessor(List.of(new JacksonJsonHttpMessageConverter()), rba, null)
            .handleReturnValue(context, handlerMethod, handle);

    assertThat(this.response.getStatus()).isEqualTo(200);
    assertThat(response.getContentAsString()).isEqualTo("{\"status\":400,\"message\":\"body\"}");
  }

  @Test
  public void responseBodyAdviceWithEmptyBody() throws Throwable {
    webAppContext.registerBean("rba", EmptyBodyAdvice.class);

    RequestResponseBodyMethodProcessor processor = webAppContext.getBean(ParameterResolvingRegistry.class)
            .getDefaultStrategies().get(RequestResponseBodyMethodProcessor.class);
    RequestResponseBodyAdviceChain advice = (RequestResponseBodyAdviceChain) ReflectionTestUtils.getField(processor, "advice");
    List requestBodyAdvice = (List) ReflectionTestUtils.getField(advice, "requestBodyAdvice");
    requestBodyAdvice.add(webAppContext.getBean("rba"));

    HandlerMethod handlerMethod = handlerMethod(new TestController(), "handleBody", Map.class);
    this.handlerAdapter.afterPropertiesSet();
    Object handle = this.handlerAdapter.handle(context, handlerMethod);

    assertThat(this.response.getStatus()).isEqualTo(200);
    assertThat(handle).isEqualTo("Body: {foo=bar}");
  }

  @Test
  void handleMethodWithoutSessionSynchronization() throws Throwable {
    this.handlerAdapter.setSynchronizeOnSession(false);
    MockRequest request = new MockRequest();
    HandlerMethod handlerMethod = new HandlerMethod(new TestController(), "handle");

    handlerAdapter.afterPropertiesSet();
    Object result = this.handlerAdapter.handleInternal(new MockServerHttpExchange(request), handlerMethod);

    assertThat(result).isNull();
  }

  @Test
  void handleMethodWithSessionSynchronizationNoSession() throws Throwable {
    this.handlerAdapter.setSynchronizeOnSession(true);
    MockRequest request = new MockRequest();
    HandlerMethod handlerMethod = new HandlerMethod(new TestController(), "handle");
    handlerAdapter.afterPropertiesSet();
    Object result = this.handlerAdapter.handleInternal(new MockServerHttpExchange(webAppContext, request), handlerMethod);
    assertThat(result).isNull();
  }

  @Test
  void handleMethodWithRedirectModel() throws Throwable {
    RedirectModelManager redirectModelManager = mock(RedirectModelManager.class);
    RedirectModel redirectModel = new RedirectModel();
    redirectModel.addAttribute("attr", "value");
    when(redirectModelManager.retrieveAndUpdate(any())).thenReturn(redirectModel);

    this.handlerAdapter.setRedirectModelManager(redirectModelManager);
    handlerAdapter.afterPropertiesSet();
    MockRequest request = new MockRequest();
    HandlerMethod handlerMethod = new HandlerMethod(new InputRedirectModelController(), "handle");

    MockServerHttpExchange request1 = new MockServerHttpExchange(request);
    Object result = this.handlerAdapter.handleInternal(request1, handlerMethod);

    assertThat(BindingContext.obtain(request1).getModel())
            .containsEntry("attr", "value")
            .containsEntry("redirectAttributeSeenByModelMethod", "value");
  }

  @Test
  void handleMethodWithCustomWebBindingInitializer() throws Throwable {
    WebBindingInitializer initializer = mock(WebBindingInitializer.class);
    this.handlerAdapter.setWebBindingInitializer(initializer);
    handlerAdapter.afterPropertiesSet();
    MockRequest request = new MockRequest();
    HandlerMethod handlerMethod = new HandlerMethod(new TestController(), "handle");

    this.handlerAdapter.handleInternal(new MockServerHttpExchange(request), handlerMethod);

//    verify(initializer).initBinder(any());
  }

  @Test
  void handleMethodWithoutCacheControlHeader() throws Throwable {
    MockRequest request = new MockRequest();
    HandlerMethod handlerMethod = new HandlerMethod(new TestController(), "handle");

    MockServerHttpExchange exchange = new MockServerHttpExchange(request);
    handlerAdapter.afterPropertiesSet();
    this.handlerAdapter.handleInternal(exchange, handlerMethod);

    assertThat(exchange.responseHeaders().get(HttpHeaders.CACHE_CONTROL)).isNull();
  }

  private HandlerMethod handlerMethod(Object handler, String methodName, Class<?>... paramTypes) throws Exception {
    Method method = handler.getClass().getDeclaredMethod(methodName, paramTypes);
    return new HandlerMethod(handler, method);
  }

  @SuppressWarnings("unused")
  private static class TestController {

    @ModelAttribute
    public void addAttributes(Model model) {
      model.addAttribute("attr1", "lAttr1");
    }

    public String handle() {
      return null;
    }

    public ResponseEntity<Map<String, String>> handleWithResponseEntity() {
      return new ResponseEntity<>(Collections.singletonMap("foo", "bar"), HttpStatus.OK);
    }

    public ResponseEntity<String> handleBadRequest() {
      return new ResponseEntity<>("body", HttpStatus.BAD_REQUEST);
    }

    @ResponseBody
    public String handleBody(@Nullable @RequestBody Map<String, String> body) {
      return "Body: " + body;
    }
  }

  private static class InputRedirectModelController {

    @ModelAttribute
    public void copyRedirectAttribute(Model model) {
      model.addAttribute("redirectAttributeSeenByModelMethod", model.getAttribute("attr"));
    }

    public String handle() {
      return "view";
    }
  }

  @SuppressWarnings("unused")
  private static class RedirectAttributeController {

    public String handle(Model model) {
      model.addAttribute("someAttr", "someAttrValue");
      return "redirect:/path";
    }
  }

  @ControllerAdvice
  private static class ModelAttributeAdvice {

    @SuppressWarnings("unused")
    @ModelAttribute
    public void addAttributes(Model model) {
      model.addAttribute("attr1", "gAttr1");
      model.addAttribute("attr2", "gAttr2");
      model.addAttribute("instance", this);
    }
  }

  @ControllerAdvice({ "infra.web.handler.method", "java.lang" })
  private static class ModelAttributePackageAdvice {

    @SuppressWarnings("unused")
    @ModelAttribute
    public void addAttributes(Model model) {
      model.addAttribute("attr2", "gAttr2");
    }
  }

  @ControllerAdvice("java.lang")
  private static class ModelAttributeNotUsedPackageAdvice {

    @SuppressWarnings("unused")
    @ModelAttribute
    public void addAttributes(Model model) {
      model.addAttribute("attr3", "gAttr3");
    }
  }

  /**
   * This class additionally implements {@link RequestBodyAdvice} solely for the purpose
   * of verifying that controller advice implementing both {@link ResponseBodyAdvice}
   * and {@link RequestBodyAdvice} does not get registered twice.
   */
  @ControllerAdvice
  private static class ResponseCodeSuppressingAdvice implements ResponseBodyAdvice<Object>, RequestBodyAdvice {

    @Override
    public boolean supports(@Nullable Object body, @Nullable MethodParameter returnType, HttpMessageConverter<?> converter) {
      return converter instanceof JacksonJsonHttpMessageConverter;
    }

    @Override
    public boolean supports(MethodParameter methodParameter, Type targetType,
            HttpMessageConverter<?> converterType) {

      return converterType instanceof StringHttpMessageConverter;
    }

    @Override
    public HttpInputMessage beforeBodyRead(HttpInputMessage inputMessage,
            MethodParameter parameter, Type targetType, HttpMessageConverter<?> converterType) {

      return inputMessage;
    }

    @Override
    public @Nullable Object beforeBodyWrite(@Nullable Object body, @Nullable MethodParameter returnType,
            MediaType contentType, HttpMessageConverter<?> selected, ServerHttpExchange context) {

      Map<String, Object> map = new LinkedHashMap<>();
      map.put("status", context.getStatus());
      map.put("message", body);

      context.setStatus(HttpStatus.OK);
      return map;
    }

    @Override
    public Object handleEmptyBody(@Nullable Object body, HttpInputMessage inputMessage, MethodParameter parameter,
            Type targetType, HttpMessageConverter<?> converterType) {

      return "default value for empty body";
    }
  }

  @ControllerAdvice
  private static class EmptyBodyAdvice implements RequestBodyAdvice {

    @Override
    public boolean supports(MethodParameter parameter, Type targetType, HttpMessageConverter<?> converter) {
      return true;
    }

    @Override
    public HttpInputMessage beforeBodyRead(HttpInputMessage inputMessage, MethodParameter parameter,
            Type targetType, HttpMessageConverter<?> converter) throws IOException {

      throw new UnsupportedOperationException();
    }

    @Override
    public Object afterBodyRead(Object body, HttpInputMessage inputMessage,
            MethodParameter parameter, Type targetType, HttpMessageConverter<?> converter) {

      throw new UnsupportedOperationException();
    }

    @Nullable
    @Override
    public Object handleEmptyBody(@Nullable Object body, HttpInputMessage inputMessage,
            MethodParameter parameter, Type targetType, HttpMessageConverter<?> converter) {

      return Maps.of("foo", "bar");
    }
  }

  private static class SseController {

    public ResponseEntity<?> handle(@RequestParam String q) throws IOException {
      if (q.equals("sse")) {
        SseEmitter emitter = ResponseBodyEmitter.forServerSentEvents();
        emitter.send("event 1");
        emitter.send("event 2");
        emitter.complete();
        return ResponseEntity.ok().body(emitter);
      }
      return ResponseEntity.ok("text");
    }

  }
}
