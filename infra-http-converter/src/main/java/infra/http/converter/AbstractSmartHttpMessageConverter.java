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

package infra.http.converter;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.OutputStream;
import java.util.Map;

import infra.core.ResolvableType;
import infra.http.HttpInputMessage;
import infra.http.HttpOutputMessage;
import infra.http.MediaType;
import infra.http.StreamingHttpOutputMessage;

/**
 * Abstract base class for most {@link SmartHttpMessageConverter} implementations.
 *
 * @param <T> the converted object type
 * @author Sebastien Deleuze
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public abstract class AbstractSmartHttpMessageConverter<T> extends AbstractHttpMessageConverter<T>
        implements SmartHttpMessageConverter<T> {

  /**
   * Construct an {@code AbstractSmartHttpMessageConverter} with multiple supported media type.
   *
   * @param supportedMediaTypes the supported media types
   */
  protected AbstractSmartHttpMessageConverter(MediaType... supportedMediaTypes) {
    super(supportedMediaTypes);
  }

  @Override
  protected boolean supports(Class<?> clazz) {
    return true;
  }

  @Override
  public boolean canRead(Class<?> clazz, @Nullable MediaType mediaType) {
    return canRead(ResolvableType.forClass(clazz), mediaType);
  }

  @Override
  public boolean canWrite(Class<?> clazz, @Nullable MediaType mediaType) {
    return canWrite(ResolvableType.forClass(clazz), clazz, mediaType);
  }

  /**
   * This implementation sets the default headers by calling {@link #addDefaultHeaders},
   * and then calls {@link #writeInternal}.
   */
  @Override
  public final void write(T t, ResolvableType type, @Nullable MediaType contentType,
          HttpOutputMessage outputMessage, @Nullable Map<String, Object> hints) throws IOException, HttpMessageNotWritableException //
  {
    addDefaultHeaders(outputMessage, t, contentType);

    if (outputMessage instanceof StreamingHttpOutputMessage som) {
      som.setBody(new StreamingHttpOutputMessage.Body() {

        @Override
        public void writeTo(OutputStream outputStream) throws IOException {
          writeInternal(t, type, new BodyHttpOutputMessage(outputMessage, outputStream), hints);
        }

        @Override
        public boolean repeatable() {
          return supportsRepeatableWrites(t);
        }

      });
    }
    else {
      writeInternal(t, type, outputMessage, hints);
      outputMessage.getBody().flush();
    }
  }

  @Override
  protected void writeInternal(T t, HttpOutputMessage outputMessage) throws IOException, HttpMessageNotWritableException {
    writeInternal(t, ResolvableType.NONE, outputMessage, null);
  }

  /**
   * Abstract template method that writes the actual body. Invoked from
   * {@link #write(Object, ResolvableType, MediaType, HttpOutputMessage, Map)}.
   *
   * @param t the object to write to the output message
   * @param type the type of object to write
   * @param outputMessage the HTTP output message to write to
   * @param hints additional information about how to encode
   * @throws IOException in case of I/O errors
   * @throws HttpMessageNotWritableException in case of conversion errors
   */
  protected abstract void writeInternal(T t, ResolvableType type, HttpOutputMessage outputMessage, @Nullable Map<String, Object> hints)
          throws IOException, HttpMessageNotWritableException;

  @Override
  protected T readInternal(Class<? extends T> clazz, HttpInputMessage inputMessage) throws IOException, HttpMessageNotReadableException {
    return read(ResolvableType.forClass(clazz), inputMessage, null);
  }

}
