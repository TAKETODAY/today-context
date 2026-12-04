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

package infra.test.web.mock.client;

import org.jspecify.annotations.Nullable;

import java.io.StringWriter;
import java.net.URI;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

import infra.core.ResolvableType;
import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DataBufferUtils;
import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.http.HttpCookie;
import infra.http.HttpMethod;
import infra.http.ResponseCookie;
import infra.http.codec.multipart.DefaultPartHttpMessageReader;
import infra.http.codec.multipart.FilePart;
import infra.http.codec.multipart.Part;
import infra.http.reactive.ReactiveHttpInputMessage;
import infra.http.reactive.client.ClientHttpConnector;
import infra.http.reactive.client.ClientHttpRequest;
import infra.http.reactive.client.ClientHttpResponse;
import infra.util.Assert;
import infra.test.mock.http.client.reactive.MockClientHttpRequest;
import infra.test.mock.http.client.reactive.MockClientHttpResponse;
import infra.test.mock.http.server.reactive.MockServerHttpRequest;
import infra.test.web.mock.MockMvc;
import infra.test.web.mock.MvcResult;
import infra.test.web.mock.RequestBuilder;
import infra.test.web.mock.request.MockHttpRequestBuilder;
import infra.test.web.mock.request.MockMultipartHttpRequestBuilder;
import infra.test.web.mock.request.MockMvcRequestBuilders;
import infra.test.web.mock.request.MockRequestCustomizer;
import infra.test.web.mock.result.MockMvcResultHandlers;
import infra.test.web.reactive.server.MockServerClientHttpResponse;
import infra.util.ObjectUtils;
import infra.util.StringUtils;
import infra.web.HandlerInterceptor;
import infra.web.ServerHttpExchange;
import infra.web.RedirectModel;
import infra.web.mock.MockMemoryPart;
import infra.web.mock.MockRequest;
import infra.web.mock.MockResponse;
import infra.web.mock.api.Cookie;
import infra.web.view.ModelAndView;
import reactor.core.publisher.Mono;

/**
 * Connector that handles requests by invoking a {@link MockMvc} rather than
 * making actual requests over HTTP.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class MockMvcHttpConnector implements ClientHttpConnector {

  private static final DefaultPartHttpMessageReader MULTIPART_READER = new DefaultPartHttpMessageReader();

  private static final Duration TIMEOUT = Duration.ofSeconds(5);

  private final MockMvc mockMvc;

  private final List<MockRequestCustomizer> requestCustomizers;

  public MockMvcHttpConnector(MockMvc mockMvc) {
    this(mockMvc, Collections.emptyList());
  }

  private MockMvcHttpConnector(MockMvc mockMvc, List<MockRequestCustomizer> requestCustomizers) {
    this.mockMvc = mockMvc;
    this.requestCustomizers = new ArrayList<>(requestCustomizers);
  }

  @Override
  public Mono<ClientHttpResponse> connect(
          HttpMethod method, URI uri, Function<? super ClientHttpRequest, Mono<Void>> requestCallback) {

    RequestBuilder requestBuilder = adaptRequest(method, uri, requestCallback);
    try {
      MvcResult mvcResult = this.mockMvc.perform(requestBuilder).andReturn();
      if (mvcResult.getRequest().isAsyncStarted()) {
        mvcResult = this.mockMvc.perform(MockMvcRequestBuilders.asyncDispatch(mvcResult)).andReturn();
      }
      return Mono.just(adaptResponse(mvcResult));
    }
    catch (Exception ex) {
      return Mono.error(ex);
    }
  }

  private RequestBuilder adaptRequest(
          HttpMethod httpMethod, URI uri, Function<? super ClientHttpRequest, Mono<Void>> requestCallback) {

    MockClientHttpRequest httpRequest = new MockClientHttpRequest(httpMethod, uri);

    AtomicReference<byte[]> contentRef = new AtomicReference<>();
    httpRequest.setWriteHandler(dataBuffers ->
            DataBufferUtils.join(dataBuffers)
                    .doOnNext(buffer -> {
                      byte[] bytes = new byte[buffer.readableBytes()];
                      buffer.read(bytes);
                      buffer.release();
                      contentRef.set(bytes);
                    })
                    .then());

    // Initialize the client request
    requestCallback.apply(httpRequest).block(TIMEOUT);

    MockHttpRequestBuilder requestBuilder =
            initRequestBuilder(httpMethod, uri, httpRequest, contentRef.get());

    requestBuilder.headers(httpRequest.getHeaders());
    for (List<HttpCookie> cookies : httpRequest.getCookies().values()) {
      for (HttpCookie cookie : cookies) {
        requestBuilder.cookie(new Cookie(cookie.getName(), cookie.getValue()));
      }
    }

    this.requestCustomizers.forEach(requestBuilder::with);

    return requestBuilder;
  }

  private MockHttpRequestBuilder initRequestBuilder(
          HttpMethod httpMethod, URI uri, MockClientHttpRequest httpRequest, byte @Nullable [] bytes) {

    String contentType = httpRequest.getContentTypeAsString();
    if (!StringUtils.startsWithIgnoreCase(contentType, "multipart/")) {
      MockHttpRequestBuilder requestBuilder = MockMvcRequestBuilders.request(httpMethod, uri);
      if (ObjectUtils.isNotEmpty(bytes)) {
        requestBuilder.content(bytes);
      }
      return requestBuilder;
    }

    // Parse the multipart request in order to adapt to Web Part's
    MockMultipartHttpRequestBuilder requestBuilder = MockMvcRequestBuilders.multipart(httpMethod, uri);

    Assert.notNull(bytes, "No multipart content");
    ReactiveHttpInputMessage inputMessage = MockServerHttpRequest.post(uri.toString())
            .headers(httpRequest.getHeaders())
            .body(Mono.just(DefaultDataBufferFactory.sharedInstance.wrap(bytes)));

    MULTIPART_READER.read(ResolvableType.forClass(Part.class), inputMessage, Collections.emptyMap())
            .flatMap(part ->
                    DataBufferUtils.join(part.content())
                            .doOnNext(buffer -> {
                              byte[] partBytes = new byte[buffer.readableBytes()];
                              buffer.read(partBytes);
                              buffer.release();

                              // Adapt to infra.mock.api.http.Part...
                              MockMemoryPart mockPart = (part instanceof FilePart filePart ?
                                      new MockMemoryPart(part.name(), filePart.filename(), partBytes) :
                                      new MockMemoryPart(part.name(), partBytes));
                              mockPart.getHeaders().setAll(part.headers());
                              requestBuilder.part(mockPart);
                            }))
            .blockLast(TIMEOUT);

    return requestBuilder;
  }

  private MockClientHttpResponse adaptResponse(MvcResult mvcResult) {
    MockClientHttpResponse clientResponse = new MockMvcServerClientHttpResponse(mvcResult);
    MockResponse mockResponse = mvcResult.getResponse();
    for (String header : mockResponse.getHeaderNames()) {
      for (String value : mockResponse.getHeaders(header)) {
        clientResponse.getHeaders().add(header, value);
      }
    }
    if (mockResponse.getForwardedUrl() != null) {
      clientResponse.getHeaders().add("Forwarded-Url", mockResponse.getForwardedUrl());
    }
    for (Cookie cookie : mockResponse.getCookies()) {
      ResponseCookie httpCookie =
              ResponseCookie.forClientResponse(cookie.getName(), cookie.getValue())
                      .maxAge(Duration.ofSeconds(cookie.getMaxAge()))
                      .domain(cookie.getDomain())
                      .path(cookie.getPath())
                      .secure(cookie.getSecure())
                      .httpOnly(cookie.isHttpOnly())
                      .sameSite(cookie.getAttribute("samesite"))
                      .build();
      clientResponse.getCookies().add(httpCookie.getName(), httpCookie);
    }
    byte[] bytes = mockResponse.getContentAsByteArray();
    DataBuffer dataBuffer = DefaultDataBufferFactory.sharedInstance.wrap(bytes);
    clientResponse.setBody(Mono.just(dataBuffer));
    return clientResponse;
  }

  /**
   * Create a new instance that applies the given {@link MockRequestCustomizer}s
   * to performed requests.
   */
  public MockMvcHttpConnector with(List<MockRequestCustomizer> postProcessors) {
    return new MockMvcHttpConnector(this.mockMvc, postProcessors);
  }

  private static class MockMvcServerClientHttpResponse
          extends MockClientHttpResponse implements MockServerClientHttpResponse {

    private final MvcResult mvcResult;

    public MockMvcServerClientHttpResponse(MvcResult result) {
      super(result.getResponse().getStatus());
      this.mvcResult = new PrintingMvcResult(result);
    }

    @Override
    public Object getServerResult() {
      return this.mvcResult;
    }
  }

  private static class PrintingMvcResult implements MvcResult {

    private final MvcResult mvcResult;

    public PrintingMvcResult(MvcResult mvcResult) {
      this.mvcResult = mvcResult;
    }

    @Override
    public MockRequest getRequest() {
      return this.mvcResult.getRequest();
    }

    @Override
    public MockResponse getResponse() {
      return this.mvcResult.getResponse();
    }

    @Override
    public ServerHttpExchange getExchange() {
      return mvcResult.getExchange();
    }

    @Nullable
    @Override
    public Object getHandler() {
      return this.mvcResult.getHandler();
    }

    @Override
    public HandlerInterceptor @Nullable [] getInterceptors() {
      return this.mvcResult.getInterceptors();
    }

    @Nullable
    @Override
    public ModelAndView getModelAndView() {
      return this.mvcResult.getModelAndView();
    }

    @Nullable
    @Override
    public Throwable getResolvedException() {
      return this.mvcResult.getResolvedException();
    }

    @Override
    public @Nullable Throwable getUnresolvedException() {
      return mvcResult.getUnresolvedException();
    }

    @Override
    public RedirectModel getOutputRedirectModel() {
      return this.mvcResult.getOutputRedirectModel();
    }

    @Override
    public Object getAsyncResult() {
      return this.mvcResult.getAsyncResult();
    }

    @Override
    public Object getAsyncResult(long timeToWait) {
      return this.mvcResult.getAsyncResult(timeToWait);
    }

    @Override
    public String toString() {
      StringWriter writer = new StringWriter();
      try {
        MockMvcResultHandlers.print(writer).handle(this);
      }
      catch (Exception ex) {
        writer.append("Unable to format ")
                .append(String.valueOf(this))
                .append(": ")
                .append(ex.getMessage());
      }
      return writer.toString();
    }
  }

}
