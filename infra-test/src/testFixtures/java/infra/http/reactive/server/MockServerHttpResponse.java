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
import org.reactivestreams.Processor;
import org.reactivestreams.Publisher;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.Charset;
import java.util.List;
import java.util.Map;

import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DataBufferFactory;
import infra.http.HttpHeaders;
import infra.http.HttpStatus;
import infra.http.HttpStatusCode;
import infra.http.MediaType;
import infra.http.ResponseCookie;
import infra.util.Assert;
import infra.web.mock.MockResponse;
import infra.web.mock.api.MockOutputStream;

/**
 * Adapt {@link ServerHttpResponse} to the mock {@link MockResponse}.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0
 */
class MockServerHttpResponse extends AbstractListenerServerHttpResponse {

  private final int bufferSize;

  private volatile boolean flushOnNext;

  private final MockResponse response;

  private final MockOutputStream outputStream;

  private final MockServerHttpRequest request;

  @Nullable
  private volatile ResponseBodyProcessor bodyProcessor;

  @Nullable
  private volatile ResponseBodyFlushProcessor bodyFlushProcessor;

  public MockServerHttpResponse(MockResponse response,
          DataBufferFactory bufferFactory, int bufferSize, MockServerHttpRequest request) throws IOException {

    this(HttpHeaders.forWritable(), response, bufferFactory, bufferSize, request);
  }

  public MockServerHttpResponse(HttpHeaders headers, MockResponse response,
          DataBufferFactory bufferFactory, int bufferSize, MockServerHttpRequest request) throws IOException {
    super(bufferFactory, headers);

    Assert.notNull(response, "MockResponse is required");
    Assert.notNull(bufferFactory, "DataBufferFactory is required");
    Assert.isTrue(bufferSize > 0, "Buffer size must be greater than 0");

    this.response = response;
    this.outputStream = response.getOutputStream();
    this.bufferSize = bufferSize;
    this.request = request;

    this.outputStream.setWriteCallbacks(this::writeReady, this::failBody);
  }

  @SuppressWarnings("unchecked")
  @Override
  public <T> T getNativeResponse() {
    return (T) this.response;
  }

  @Override
  public HttpStatusCode getStatusCode() {
    HttpStatusCode status = super.getStatusCode();
    return (status != null ? status : HttpStatus.resolve(this.response.getStatus()));
  }

  @Override
  public Integer getRawStatusCode() {
    Integer status = super.getRawStatusCode();
    return (status != null ? status : this.response.getStatus());
  }

  @Override
  protected void applyStatusCode() {
    Integer status = super.getRawStatusCode();
    if (status != null) {
      this.response.setStatus(status);
    }
  }

  @Override
  protected void applyHeaders() {
    HttpHeaders httpHeaders = getHeaders();
    for (Map.Entry<String, List<String>> entry : httpHeaders.entries()) {
      String headerName = entry.getKey();
      for (String headerValue : entry.getValue()) {
        response.addHeader(headerName, headerValue);
      }
    }
    MediaType contentType = null;
    try {
      contentType = httpHeaders.getContentType();
    }
    catch (Exception ex) {
      String rawContentType = httpHeaders.getFirst(HttpHeaders.CONTENT_TYPE);
      response.setContentType(rawContentType);
    }
    if (response.getContentType() == null && contentType != null) {
      response.setContentType(contentType.toString());
    }
    Charset charset = (contentType != null ? contentType.getCharset() : null);
    if (response.getCharacterEncoding() == null && charset != null) {
      response.setCharacterEncoding(charset.name());
    }
    long contentLength = httpHeaders.getContentLength();
    if (contentLength != -1) {
      response.setContentLengthLong(contentLength);
    }
  }

  @Override
  protected void applyCookies() {
    for (List<ResponseCookie> cookies : getCookies().values()) {
      for (ResponseCookie cookie : cookies) {
        response.addHeader(HttpHeaders.SET_COOKIE, cookie.toString());
      }
    }
  }

  @Override
  protected Processor<? super Publisher<? extends DataBuffer>, Void> createBodyFlushProcessor() {
    ResponseBodyFlushProcessor processor = new ResponseBodyFlushProcessor();
    this.bodyFlushProcessor = processor;
    return processor;
  }

  /**
   * Return the {@link MockOutputStream} for the current response.
   */
  protected final MockOutputStream getOutputStream() {
    return this.outputStream;
  }

  /**
   * Write the DataBuffer to the response body OutputStream.
   * Invoked only when {@link MockOutputStream#isReady()} returns "true"
   * and the readable bytes in the DataBuffer is greater than 0.
   *
   * @return the number of bytes written
   */
  protected int writeToOutputStream(DataBuffer dataBuffer) throws IOException {
    MockOutputStream outputStream = this.outputStream;
    InputStream input = dataBuffer.asInputStream();
    int bytesWritten = 0;
    byte[] buffer = new byte[this.bufferSize];
    int bytesRead;
    while (outputStream.isReady() && (bytesRead = input.read(buffer)) != -1) {
      outputStream.write(buffer, 0, bytesRead);
      bytesWritten += bytesRead;
    }
    return bytesWritten;
  }

  private void flush() throws IOException {
    MockOutputStream outputStream = this.outputStream;
    if (outputStream.isReady()) {
      try {
        outputStream.flush();
        this.flushOnNext = false;
      }
      catch (IOException ex) {
        this.flushOnNext = true;
        throw ex;
      }
    }
    else {
      this.flushOnNext = true;
    }
  }

  private boolean isWritePossible() {
    return this.outputStream.isReady();
  }

  /** Cancel pending writes and propagate a failure to the response body. */
  void failBody(Throwable ex) {
    ResponseBodyFlushProcessor flushProcessor = this.bodyFlushProcessor;
    ResponseBodyProcessor processor = this.bodyProcessor;
    if (flushProcessor != null) {
      // Cancel the upstream source of "write" Publishers
      flushProcessor.cancel();
      // Cancel the current "write" Publisher and propagate the failure downstream
      if (processor != null) {
        processor.cancel();
        processor.onError(ex);
      }
      // This is a no-op if the failure has already propagated through the processor.
      flushProcessor.onError(ex);
    }
  }

  /** Finish pending response body processing when the async request ends. */
  void completeBody() {
    ResponseBodyFlushProcessor flushProcessor = this.bodyFlushProcessor;
    ResponseBodyProcessor processor = this.bodyProcessor;
    if (flushProcessor != null) {
      // Cancel the upstream source of "write" Publishers
      flushProcessor.cancel();
      // Cancel the current "write" Publisher and propagate onComplete downstream
      if (processor != null) {
        processor.cancel();
        processor.onComplete();
      }
      // This is a no-op if processor was connected and onComplete propagated all the way
      flushProcessor.onComplete();
    }
  }

  private void writeReady() {
    ResponseBodyProcessor processor = this.bodyProcessor;
    if (processor != null) {
      processor.onWritePossible();
    }
    else {
      ResponseBodyFlushProcessor flushProcessor = this.bodyFlushProcessor;
      if (flushProcessor != null) {
        flushProcessor.onFlushPossible();
      }
    }
  }

  private class ResponseBodyFlushProcessor extends AbstractListenerWriteFlushProcessor<DataBuffer> {

    public ResponseBodyFlushProcessor() {
      super(request.getLogPrefix());
    }

    @Override
    protected Processor<? super DataBuffer, Void> createWriteProcessor() {
      ResponseBodyProcessor processor = new ResponseBodyProcessor();
      bodyProcessor = processor;
      return processor;
    }

    @Override
    protected void flush() throws IOException {
      if (rsWriteFlushLogger.isTraceEnabled()) {
        rsWriteFlushLogger.trace("{}flushing", getLogPrefix());
      }
      MockServerHttpResponse.this.flush();
    }

    @Override
    protected boolean isWritePossible() {
      return MockServerHttpResponse.this.isWritePossible();
    }

    @Override
    protected boolean isFlushPending() {
      return flushOnNext;
    }
  }

  private class ResponseBodyProcessor extends AbstractListenerWriteProcessor<DataBuffer> {

    public ResponseBodyProcessor() {
      super(request.getLogPrefix());
    }

    @Override
    protected boolean isWritePossible() {
      return MockServerHttpResponse.this.isWritePossible();
    }

    @Override
    protected boolean isDataEmpty(DataBuffer dataBuffer) {
      return dataBuffer.readableBytes() == 0;
    }

    @Override
    protected boolean write(DataBuffer dataBuffer) throws IOException {
      if (MockServerHttpResponse.this.flushOnNext) {
        if (rsWriteLogger.isTraceEnabled()) {
          rsWriteLogger.trace("{}flushing", getLogPrefix());
        }
        flush();
      }

      boolean ready = MockServerHttpResponse.this.isWritePossible();
      int remaining = dataBuffer.readableBytes();
      if (ready && remaining > 0) {
        // In case of IOException, onError handling should call discardData(DataBuffer)..
        int written = writeToOutputStream(dataBuffer);
        if (rsWriteLogger.isTraceEnabled()) {
          rsWriteLogger.trace("{}Wrote {} of {} bytes", getLogPrefix(), written, remaining);
        }
        if (written == remaining) {
          dataBuffer.release();
          return true;
        }
      }
      else {
        if (rsWriteLogger.isTraceEnabled()) {
          rsWriteLogger.trace("{}ready: {}, remaining: {}", getLogPrefix(), ready, remaining);
        }
      }

      return false;
    }

    @Override
    protected void writingComplete() {
      bodyProcessor = null;
    }

    @Override
    protected void writingFailed(Throwable ex) {
      cancel();
      onError(ex);
    }

    @Override
    protected void discardData(DataBuffer dataBuffer) {
      dataBuffer.release();
    }
  }

}
