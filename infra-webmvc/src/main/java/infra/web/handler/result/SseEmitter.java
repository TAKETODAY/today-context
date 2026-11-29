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

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;

import infra.http.MediaType;
import infra.http.SseUtils;
import infra.util.ObjectUtils;
import infra.util.StringUtils;
import infra.web.view.ModelAndView;

/**
 * A specialization of {@link ResponseBodyEmitter} for sending
 * <a href="https://html.spec.whatwg.org/multipage/server-sent-events.html">Server-Sent Events</a>.
 *
 * @author Rossen Stoyanchev
 * @author Juergen Hoeller
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see ResponseBodyEmitter#forServerSentEvents
 * @since 1.0
 */
public class SseEmitter extends ResponseBodyEmitter {

  /**
   * Create a SseEmitter with a custom timeout value.
   * <p>By default, not set in which case the default configured in the MVC
   * Java Config or the MVC namespace is used, or if that's not set, then the
   * timeout depends on the default of the underlying server.
   *
   * @param timeout the timeout value; if null, uses default configuration
   * @param charset the character set to use for the text/event-stream content type; if null, uses default charset
   */
  public SseEmitter(@Nullable Duration timeout, @Nullable Charset charset) {
    super(timeout, MediaType.TEXT_EVENT_STREAM.withCharset(charset));
  }

  /**
   * Send the object formatted as a single SSE "data" line. It's equivalent to:
   * <pre>{@code
   * // static import of SseEmitter.*
   *
   * SseEmitter emitter = forServerSentEvents();
   * emitter.send(event().data(myObject));
   * }</pre>
   * <p>Please, see {@link ResponseBodyEmitter#send(Object) parent Javadoc}
   * for important notes on exception handling.
   *
   * @param object the object to write
   * @throws IOException raised when an I/O error occurs
   * @throws java.lang.IllegalStateException wraps any other errors
   */
  @Override
  public void send(Object object) throws IOException {
    send(object, null);
  }

  /**
   * Send the object formatted as a single SSE "data" line. It's equivalent to:
   * <pre>{@code
   * // static import of SseEmitter.*
   *
   * SseEmitter emitter = forServerSentEvents();
   * emitter.send(event().data(myObject, MediaType.APPLICATION_JSON));
   * }</pre>
   * <p>Please, see {@link ResponseBodyEmitter#send(Object) parent Javadoc}
   * for important notes on exception handling.
   *
   * @param object the object to write
   * @param mediaType a MediaType hint for selecting an HttpMessageConverter
   * @throws IOException raised when an I/O error occurs
   */
  @Override
  public void send(Object object, @Nullable MediaType mediaType) throws IOException {
    send(event().data(object, mediaType));
  }

  /**
   * Send an SSE event prepared with the given builder. For example:
   * <pre>{@code
   * // static import of SseEmitter
   * SseEmitter emitter = forServerSentEvents();
   * emitter.send(event().name("update").id("1").data(myObject));
   * }</pre>
   *
   * @param builder a builder for an SSE formatted event.
   * @throws IOException raised when an I/O error occurs
   */
  public void send(SseEventBuilder builder) throws IOException {
    var dataToSend = builder.build();
    this.writeLock.lock();
    try {
      super.send(dataToSend);
    }
    finally {
      this.writeLock.unlock();
    }
  }

  @Override
  public String toString() {
    return "SseEmitter@" + ObjectUtils.getIdentityHexString(this);
  }

  public static SseEventBuilder event() {
    return new SseEventBuilderImpl();
  }

  /**
   * A builder for an SSE event.
   */
  public interface SseEventBuilder {

    /**
     * Add an SSE "id" line.
     */
    SseEventBuilder id(String id);

    /**
     * Add an SSE "event" line.
     */
    SseEventBuilder name(String eventName);

    /**
     * Add an SSE "retry" line.
     */
    SseEventBuilder reconnectTime(long reconnectTimeMillis);

    /**
     * Add an SSE "comment" line.
     */
    SseEventBuilder comment(String comment);

    /**
     * Add an SSE "data" line.
     */
    SseEventBuilder data(Object object);

    /**
     * Add an SSE "data" line.
     */
    SseEventBuilder data(Object object, @Nullable MediaType mediaType);

    /**
     * Return one or more Object-MediaType pairs to write via
     * {@link #send(Object, MediaType)}.
     */
    Collection<DataWithMediaType> build();
  }

  /**
   * Default implementation of SseEventBuilder.
   */
  private static final class SseEventBuilderImpl implements SseEventBuilder {

    private static final MediaType TEXT_PLAIN = MediaType.TEXT_PLAIN.withCharset(StandardCharsets.UTF_8);

    private final ArrayList<DataWithMediaType> dataToSend = new ArrayList<>(4);

    private final StringBuilder sb = new StringBuilder();

    private boolean hasName;

    @Override
    public SseEventBuilder id(String id) {
      SseUtils.assertNoLineSeparator(id);
      append("id:").append(id).append('\n');
      return this;
    }

    @Override
    public SseEventBuilder name(String name) {
      SseUtils.assertNoLineSeparator(name);
      this.hasName = true;
      append("event:").append(name).append('\n');
      return this;
    }

    @Override
    public SseEventBuilder reconnectTime(long reconnectTimeMillis) {
      append("retry:").append(String.valueOf(reconnectTimeMillis)).append('\n');
      return this;
    }

    @Override
    public SseEventBuilder comment(String comment) {
      append(':');
      SseUtils.appendFieldValue("", comment, this.sb);
      append('\n');
      return this;
    }

    @Override
    public SseEventBuilder data(Object object) {
      return data(object, null);
    }

    @Override
    public SseEventBuilder data(Object object, @Nullable MediaType mediaType) {
      if (object instanceof ModelAndView mav && !this.hasName && mav.getViewName() != null) {
        name(mav.getViewName());
      }
      append("data: ");
      saveAppendedText(TEXT_PLAIN);
      if (object instanceof String text) {
        writeStringData(text, mediaType);
      }
      else {
        this.dataToSend.add(new DataWithMediaType(object, mediaType));
      }
      append('\n');
      return this;
    }

    private void writeStringData(String input, @Nullable MediaType mediaType) {
      if (input.indexOf('\n') == -1 && input.indexOf('\r') == -1) {
        this.dataToSend.add(new DataWithMediaType(input, mediaType));
      }
      else {
        SseUtils.appendFieldValue("data", input, this.sb);
        saveAppendedText(mediaType);
      }
    }

    SseEventBuilderImpl append(String text) {
      this.sb.append(text);
      return this;
    }

    SseEventBuilderImpl append(char ch) {
      this.sb.append(ch);
      return this;
    }

    @Override
    public Collection<DataWithMediaType> build() {
      if (StringUtils.isEmpty(this.sb) && this.dataToSend.isEmpty()) {
        return Collections.emptySet();
      }
      append('\n');
      saveAppendedText(TEXT_PLAIN);
      return this.dataToSend;
    }

    private void saveAppendedText(@Nullable MediaType mediaType) {
      if (StringUtils.isNotEmpty(this.sb)) {
        this.dataToSend.add(new DataWithMediaType(this.sb.toString(), mediaType));
        this.sb.setLength(0);
      }
    }
  }

}
