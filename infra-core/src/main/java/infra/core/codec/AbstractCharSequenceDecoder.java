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

package infra.core.codec;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;

import java.nio.charset.Charset;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import infra.core.ResolvableType;
import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DataBufferUtils;
import infra.core.io.buffer.LimitedDataBufferList;
import infra.lang.Constant;
import infra.util.Assert;
import infra.util.LogFormatUtils;
import infra.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Abstract base class that decodes from a data buffer stream to a
 * {@code CharSequence} stream.
 *
 * @param <T> the character sequence type
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class AbstractCharSequenceDecoder<T extends CharSequence> extends AbstractDataBufferDecoder<T> {

  /** The default delimiter strings to use, i.e. {@code \r\n} and {@code \n}. */
  public static final List<String> DEFAULT_DELIMITERS = List.of("\r\n", "\n");

  private final ArrayList<String> delimiters;

  private final boolean stripDelimiter;

  private Charset defaultCharset = Constant.DEFAULT_CHARSET;

  private final ConcurrentHashMap<Charset, byte[][]> delimitersCache = new ConcurrentHashMap<>();

  /**
   * Create a new {@code AbstractCharSequenceDecoder} with the given parameters.
   */
  protected AbstractCharSequenceDecoder(List<String> delimiters, boolean stripDelimiter, MimeType... mimeTypes) {
    super(mimeTypes);
    Assert.notEmpty(delimiters, "'delimiters' must not be empty");
    this.delimiters = new ArrayList<>(delimiters);
    this.stripDelimiter = stripDelimiter;
  }

  /**
   * Set the default character set to fall back on if the MimeType does not specify any.
   * <p>By default this is {@code UTF-8}.
   *
   * @param defaultCharset the charset to fall back on
   */
  public void setDefaultCharset(Charset defaultCharset) {
    this.defaultCharset = defaultCharset;
  }

  /**
   * Return the configured {@link #setDefaultCharset(Charset) defaultCharset}.
   */
  public Charset getDefaultCharset() {
    return this.defaultCharset;
  }

  @Override
  public final Flux<T> decode(Publisher<DataBuffer> input, ResolvableType elementType,
          @Nullable MimeType mimeType, @Nullable Map<String, Object> hints) {

    byte[][] delimiterBytes = getDelimiterBytes(mimeType);

    LimitedDataBufferList chunks = new LimitedDataBufferList(getMaxInMemorySize());
    DataBufferUtils.Matcher matcher = DataBufferUtils.matcher(delimiterBytes);

    return Flux.from(input)
            .concatMapIterable(buffer -> processDataBuffer(buffer, matcher, chunks))
            .concatWith(Mono.defer(() -> {
              if (chunks.isEmpty()) {
                return Mono.empty();
              }
              DataBuffer lastBuffer = chunks.get(0).factory().join(chunks);
              chunks.clear();
              return Mono.just(lastBuffer);
            }))
            .doFinally(signalType -> chunks.releaseAndClear())
            .doOnDiscard(DataBuffer.class, DataBuffer.RELEASE_CONSUMER)
            .map(buffer -> decode(buffer, elementType, mimeType, hints));
  }

  private byte[][] getDelimiterBytes(@Nullable MimeType mimeType) {
    return this.delimitersCache.computeIfAbsent(getCharset(mimeType), charset -> {
      byte[][] result = new byte[this.delimiters.size()][];
      for (int i = 0; i < this.delimiters.size(); i++) {
        result[i] = this.delimiters.get(i).getBytes(charset);
      }
      return result;
    });
  }

  private Collection<DataBuffer> processDataBuffer(DataBuffer buffer, DataBufferUtils.Matcher matcher,
          LimitedDataBufferList chunks) {

    ArrayList<DataBuffer> result = null;
    DataBuffer split = null;
    try {
      do {
        int endIndex = matcher.match(buffer);
        if (endIndex == -1) {
          chunks.add(buffer);
          return (result != null ? result : Collections.emptyList());
        }
        split = buffer.split(endIndex + 1);
        if (result == null) {
          result = new ArrayList<>();
        }
        int delimiterLength = matcher.delimiter().length;
        if (chunks.isEmpty()) {
          if (this.stripDelimiter) {
            split.writePosition(split.writePosition() - delimiterLength);
          }
          result.add(split);
          split = null;
        }
        else {
          chunks.add(split);
          split = null;
          DataBuffer joined = buffer.factory().join(chunks);
          if (this.stripDelimiter) {
            joined.writePosition(joined.writePosition() - delimiterLength);
          }
          result.add(joined);
          chunks.clear();
        }
      }
      while (buffer.readableBytes() > 0);
      buffer.release();
      return (result != null ? result : Collections.emptyList());
    }
    catch (Throwable ex) {
      // The source buffer is discarded by doOnDiscard; release only the split buffers here.
      if (split != null) {
        split.release();
      }
      if (result != null) {
        for (DataBuffer frame : result) {
          frame.release();
        }
      }
      throw ex;
    }
  }

  @Override
  public final T decode(DataBuffer dataBuffer, ResolvableType elementType,
          @Nullable MimeType mimeType, @Nullable Map<String, Object> hints) {

    try {
      Charset charset = getCharset(mimeType);
      T value = decodeInternal(dataBuffer, charset);
      LogFormatUtils.traceDebug(logger, traceOn -> {
        String formatted = LogFormatUtils.formatValue(value, !traceOn);
        return Hints.getLogPrefix(hints) + "Decoded " + formatted;
      });
      return value;
    }
    finally {
      dataBuffer.release();
    }
  }

  private Charset getCharset(@Nullable MimeType mimeType) {
    if (mimeType != null) {
      Charset charset = mimeType.getCharset();
      if (charset != null) {
        return charset;
      }
    }
    return getDefaultCharset();
  }

  /**
   * Template method that decodes the given data buffer into {@code T}, given
   * the charset.
   */
  protected abstract T decodeInternal(DataBuffer dataBuffer, Charset charset);

}
