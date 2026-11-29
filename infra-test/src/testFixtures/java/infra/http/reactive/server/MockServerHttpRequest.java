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

package infra.http.reactive.server;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URI;
import java.net.URISyntaxException;
import java.nio.charset.Charset;
import java.security.cert.X509Certificate;
import java.util.Enumeration;
import java.util.Locale;
import java.util.Map;

import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DataBufferFactory;
import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.http.DefaultHttpHeaders;
import infra.http.HttpCookie;
import infra.http.HttpHeaders;
import infra.http.HttpMethod;
import infra.http.MediaType;
import infra.logging.Logger;
import infra.util.Assert;
import infra.util.LinkedCaseInsensitiveMap;
import infra.util.MultiValueMap;
import infra.util.StringUtils;
import infra.web.mock.MockRequest;
import infra.web.mock.api.Cookie;
import infra.web.mock.api.MockInputStream;
import reactor.core.publisher.Flux;

/**
 * Adapt {@link ServerHttpRequest} to the Mock {@link MockRequest}.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0
 */
class MockServerHttpRequest extends AbstractServerHttpRequest {

  static final DataBuffer EOF_BUFFER = DefaultDataBufferFactory.sharedInstance.allocateBuffer(0);

  private final Object cookieLock = new Object();

  private final byte[] buffer;

  private final MockRequest request;

  private final MockInputStream inputStream;

  private final DataBufferFactory bufferFactory;

  private final RequestBodyPublisher bodyPublisher;

  public MockServerHttpRequest(MockRequest request,
          String contextPath, DataBufferFactory bufferFactory, int bufferSize)
          throws IOException, URISyntaxException {
    this(createDefaultHttpHeaders(request), request, contextPath, bufferFactory, bufferSize);
  }

  public MockServerHttpRequest(MultiValueMap<String, String> headers, MockRequest request,
          String contextPath, DataBufferFactory bufferFactory, int bufferSize)
          throws IOException, URISyntaxException {

    super(initMethod(request), initUri(request), contextPath, HttpHeaders.forWritable(initHeaders(headers, request)).asReadOnly());

    Assert.notNull(bufferFactory, "'bufferFactory' is required");
    Assert.isTrue(bufferSize > 0, "'bufferSize' must be higher than 0");

    this.request = request;
    this.bufferFactory = bufferFactory;
    this.buffer = new byte[bufferSize];

    this.inputStream = request.getInputStream();
    this.bodyPublisher = new RequestBodyPublisher(inputStream);
    this.inputStream.setReadCallbacks(this.bodyPublisher::onDataAvailable,
            this.bodyPublisher::onAllDataRead, this.bodyPublisher::onError);
  }

  private static MultiValueMap<String, String> createDefaultHttpHeaders(MockRequest request) {
    var headers = MultiValueMap.<String, String>forAdaptation(new LinkedCaseInsensitiveMap<>(8, Locale.ENGLISH));
    for (Enumeration<String> names = request.getHeaderNames(); names.hasMoreElements(); ) {
      String name = names.nextElement();
      headers.addAll(name, request.getHeaders(name));
    }
    return headers;
  }

  private static URI initUri(MockRequest request) throws URISyntaxException {
    Assert.notNull(request, "'request' is required");
    StringBuffer url = request.getRequestURL();
    String query = request.getQueryString();
    if (StringUtils.hasText(query)) {
      url.append('?').append(query);
    }
    return new URI(url.toString());
  }

  private static MultiValueMap<String, String> initHeaders(
          MultiValueMap<String, String> headerValues, MockRequest request) {

    HttpHeaders headers = null;
    MediaType contentType = null;
    if (StringUtils.isEmpty(headerValues.getFirst(HttpHeaders.CONTENT_TYPE))) {
      String requestContentType = request.getContentType();
      if (StringUtils.isNotEmpty(requestContentType)) {
        contentType = MediaType.parseMediaType(requestContentType);
        headers = new DefaultHttpHeaders(headerValues);
        headers.setContentType(contentType);
      }
    }
    if (contentType != null && contentType.getCharset() == null) {
      String encoding = request.getCharacterEncoding();
      if (StringUtils.isNotEmpty(encoding)) {
        Map<String, String> params = new LinkedCaseInsensitiveMap<>();
        params.putAll(contentType.getParameters());
        params.put("charset", Charset.forName(encoding).toString());
        headers.setContentType(new MediaType(contentType, params));
      }
    }
    if (headerValues.getFirst(HttpHeaders.CONTENT_TYPE) == null) {
      int contentLength = request.getContentLength();
      if (contentLength != -1) {
        headers = (headers != null ? headers : new DefaultHttpHeaders(headerValues));
        headers.setContentLength(contentLength);
      }
    }
    return (headers != null ? headers.asMultiValueMap() : headerValues);
  }

  static HttpMethod initMethod(MockRequest request) {
    return HttpMethod.valueOf(request.getMethod());
  }

  @Override
  protected MultiValueMap<String, HttpCookie> initCookies() {
    MultiValueMap<String, HttpCookie> httpCookies = MultiValueMap.forLinkedHashMap();
    Cookie[] cookies;
    synchronized(this.cookieLock) {
      cookies = this.request.getCookies();
    }
    if (cookies != null) {
      for (Cookie cookie : cookies) {
        String name = cookie.getName();
        HttpCookie httpCookie = new HttpCookie(name, cookie.getValue());
        httpCookies.add(name, httpCookie);
      }
    }
    return httpCookies;
  }

  @Override
  public InetSocketAddress getLocalAddress() {
    return new InetSocketAddress(this.request.getLocalAddr(), this.request.getLocalPort());
  }

  @Override
  public InetSocketAddress getRemoteAddress() {
    return new InetSocketAddress(this.request.getRemoteHost(), this.request.getRemotePort());
  }

  @Override
  @Nullable
  protected SslInfo initSslInfo() {
    X509Certificate[] certificates = getX509Certificates();
    return certificates != null ? new DefaultSslInfo(getSslSessionId(), certificates) : null;
  }

  @Nullable
  private String getSslSessionId() {
    return (String) this.request.getAttribute("infra.mock.api.request.ssl_session_id");
  }

  @Nullable
  private X509Certificate[] getX509Certificates() {
    String name = "infra.mock.api.request.X509Certificate";
    return (X509Certificate[]) this.request.getAttribute(name);
  }

  @Override
  public Flux<DataBuffer> getBody() {
    return Flux.from(this.bodyPublisher);
  }

  @SuppressWarnings("unchecked")
  @Override
  public <T> T getNativeRequest() {
    return (T) this.request;
  }

  /** Notify the request body publisher of a failure in async processing. */
  void failBody(Throwable failure) {
    this.bodyPublisher.onError(failure);
  }

  /** Finish the request body when async processing ends. */
  void completeBody() {
    this.bodyPublisher.onAllDataRead();
  }

  /**
   * Return the {@link MockInputStream} for the current request.
   */
  protected final MockInputStream getInputStream() {
    return this.inputStream;
  }

  /**
   * Read from the request body InputStream and return a DataBuffer.
   * Invoked only when {@link MockInputStream#isReady()} returns "true".
   *
   * @return a DataBuffer with data read, or
   * {@link AbstractListenerReadPublisher#EMPTY_BUFFER} if 0 bytes were read,
   * or {@link #EOF_BUFFER} if the input stream returned -1.
   */
  @Nullable
  DataBuffer readFromInputStream() throws IOException {
    int read = inputStream.read(buffer);
    logBytesRead(read);

    if (read > 0) {
      DataBuffer dataBuffer = bufferFactory.allocateBuffer(read);
      dataBuffer.write(buffer, 0, read);
      return dataBuffer;
    }

    if (read == -1) {
      return EOF_BUFFER;
    }

    return AbstractListenerReadPublisher.EMPTY_BUFFER;
  }

  protected final void logBytesRead(int read) {
    Logger rsReadLogger = AbstractListenerReadPublisher.rsReadLogger;
    if (rsReadLogger.isTraceEnabled()) {
      rsReadLogger.trace("{}Read {}{}", getLogPrefix(), read, (read != -1 ? " bytes" : ""));
    }
  }

  private class RequestBodyPublisher extends AbstractListenerReadPublisher<DataBuffer> {
    private final MockInputStream inputStream;

    public RequestBodyPublisher(MockInputStream inputStream) {
      super(MockServerHttpRequest.this.getLogPrefix());
      this.inputStream = inputStream;
    }

    @Override
    protected void checkOnDataAvailable() {
      if (this.inputStream.isFinished()) {
        onAllDataRead();
      }
      else if (this.inputStream.isReady()) {
        onDataAvailable();
      }
    }

    @Override
    @Nullable
    protected DataBuffer read() {
      if (this.inputStream.isFinished()) {
        onAllDataRead();
        return null;
      }
      if (!this.inputStream.isReady()) {
        return null;
      }
      try {
        DataBuffer dataBuffer = readFromInputStream();
        if (dataBuffer == EOF_BUFFER) {
          onAllDataRead();
          return null;
        }
        if (this.inputStream.isFinished()) {
          onAllDataRead();
        }
        return dataBuffer;
      }
      catch (IOException ex) {
        onError(ex);
        return null;
      }
    }

    @Override
    protected void readingPaused() {
      // no-op
    }

    @Override
    protected void discardData() {
      // Nothing to discard since we pass data buffers on immediately..
    }
  }

}
