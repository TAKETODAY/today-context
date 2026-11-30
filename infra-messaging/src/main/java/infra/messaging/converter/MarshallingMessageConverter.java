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

package infra.messaging.converter;

import org.jspecify.annotations.Nullable;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.Writer;

import javax.xml.transform.Result;
import javax.xml.transform.Source;
import javax.xml.transform.stream.StreamResult;
import javax.xml.transform.stream.StreamSource;

import infra.beans.TypeMismatchException;
import infra.util.Assert;
import infra.messaging.Message;
import infra.messaging.MessageHeaders;
import infra.oxm.Marshaller;
import infra.oxm.Unmarshaller;
import infra.util.MimeType;

/**
 * Implementation of {@link MessageConverter} that can read and write XML using Infra
 * {@link Marshaller} and {@link Unmarshaller} abstractions.
 *
 * <p>This converter requires a {@code Marshaller} and {@code Unmarshaller} before it can
 * be used. These can be injected by the {@linkplain #MarshallingMessageConverter(Marshaller)
 * constructor} or {@linkplain #setMarshaller(Marshaller) bean properties}.
 *
 * @author Arjen Poutsma
 * @see Marshaller
 * @see Unmarshaller
 * @since 1.0
 */
public class MarshallingMessageConverter extends AbstractMessageConverter {

  private @Nullable Marshaller marshaller;

  private @Nullable Unmarshaller unmarshaller;

  /**
   * Default construct allowing for {@link #setMarshaller(Marshaller)} and/or
   * {@link #setUnmarshaller(Unmarshaller)} to be invoked separately.
   */
  public MarshallingMessageConverter() {
    this(new MimeType("application", "xml"), new MimeType("text", "xml"),
            new MimeType("application", "*+xml"));
  }

  /**
   * Constructor with a given list of MIME types to support.
   *
   * @param supportedMimeTypes the MIME types
   */
  public MarshallingMessageConverter(MimeType... supportedMimeTypes) {
    super(supportedMimeTypes);
  }

  /**
   * Constructor with {@link Marshaller}. If the given {@link Marshaller} also
   * implements {@link Unmarshaller}, it is also used for unmarshalling.
   * <p>Note that all {@code Marshaller} implementations in Infra also implement
   * {@code Unmarshaller} so that you can safely use this constructor.
   *
   * @param marshaller object used as marshaller and unmarshaller
   */
  public MarshallingMessageConverter(Marshaller marshaller) {
    this();
    Assert.notNull(marshaller, "Marshaller is required");
    this.marshaller = marshaller;
    if (marshaller instanceof Unmarshaller _unmarshaller) {
      this.unmarshaller = _unmarshaller;
    }
  }

  /**
   * Set the {@link Marshaller} to be used by this message converter.
   */
  public void setMarshaller(@Nullable Marshaller marshaller) {
    this.marshaller = marshaller;
  }

  /**
   * Return the configured Marshaller.
   */
  public @Nullable Marshaller getMarshaller() {
    return this.marshaller;
  }

  /**
   * Set the {@link Unmarshaller} to be used by this message converter.
   */
  public void setUnmarshaller(@Nullable Unmarshaller unmarshaller) {
    this.unmarshaller = unmarshaller;
  }

  /**
   * Return the configured unmarshaller.
   */
  public @Nullable Unmarshaller getUnmarshaller() {
    return this.unmarshaller;
  }

  @Override
  protected boolean canConvertFrom(Message<?> message, Class<?> targetClass) {
    return (supportsMimeType(message.getHeaders()) && this.unmarshaller != null &&
            this.unmarshaller.supports(targetClass));
  }

  @Override
  protected boolean canConvertTo(Object payload, @Nullable MessageHeaders headers) {
    return (supportsMimeType(headers) && this.marshaller != null &&
            this.marshaller.supports(payload.getClass()));
  }

  @Override
  protected boolean supports(Class<?> clazz) {
    // should not be called, since we override canConvertFrom/canConvertTo instead
    throw new UnsupportedOperationException();
  }

  @Override
  protected @Nullable Object convertFromInternal(Message<?> message, Class<?> targetClass, @Nullable Object conversionHint) {
    Assert.state(this.unmarshaller != null, "Property 'unmarshaller' is required");
    try {
      Source source = getSource(message.getPayload());
      Object result = this.unmarshaller.unmarshal(source);
      if (!targetClass.isInstance(result)) {
        throw new TypeMismatchException(result, targetClass);
      }
      return result;
    }
    catch (Exception ex) {
      throw new MessageConversionException(message, "Could not unmarshal XML: " + ex.getMessage(), ex);
    }
  }

  private Source getSource(Object payload) {
    if (payload instanceof byte[] bytes) {
      return new StreamSource(new ByteArrayInputStream(bytes));
    }
    else {
      return new StreamSource(new StringReader(payload.toString()));
    }
  }

  @Override
  protected @Nullable Object convertToInternal(Object payload, @Nullable MessageHeaders headers,
          @Nullable Object conversionHint) {

    Assert.state(this.marshaller != null, "Property 'marshaller' is required");
    try {
      if (byte[].class == getSerializedPayloadClass()) {
        ByteArrayOutputStream out = new ByteArrayOutputStream(1024);
        Result result = new StreamResult(out);
        this.marshaller.marshal(payload, result);
        payload = out.toByteArray();
      }
      else {
        Writer writer = new StringWriter(1024);
        Result result = new StreamResult(writer);
        this.marshaller.marshal(payload, result);
        payload = writer.toString();
      }
    }
    catch (Throwable ex) {
      throw new MessageConversionException("Could not marshal XML: " + ex.getMessage(), ex);
    }
    return payload;
  }

}
