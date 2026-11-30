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

package infra.http.converter.protobuf;

import com.google.protobuf.Descriptors;
import com.google.protobuf.ExtensionRegistry;
import com.google.protobuf.Message;
import com.google.protobuf.MessageOrBuilder;
import com.google.protobuf.TextFormat;
import com.google.protobuf.util.JsonFormat;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Method;
import java.nio.charset.Charset;

import infra.http.HttpInputMessage;
import infra.http.HttpOutputMessage;
import infra.http.MediaType;
import infra.http.converter.AbstractHttpMessageConverter;
import infra.http.converter.HttpMessageConversionException;
import infra.http.converter.HttpMessageNotReadableException;
import infra.http.converter.HttpMessageNotWritableException;
import infra.lang.Constant;
import infra.util.Assert;
import infra.util.ConcurrentReferenceHashMap;
import infra.util.Feature;

import static infra.http.MediaType.APPLICATION_JSON;
import static infra.http.MediaType.TEXT_PLAIN;
import static infra.util.FeatureDetector.isPresent;

/**
 * An {@code HttpMessageConverter} that reads and writes
 * {@link com.google.protobuf.Message com.google.protobuf.Messages} using
 * <a href="https://developers.google.com/protocol-buffers/">Google Protocol Buffers</a>.
 *
 * <p>To generate {@code Message} Java classes, you need to install the {@code protoc} binary.
 *
 * <p>This converter supports by default {@code "application/x-protobuf"} and {@code "text/plain"}
 * with the official {@code "com.google.protobuf:protobuf-java"} library.
 * The {@code "application/json"} format is also supported with the {@code "com.google.protobuf:protobuf-java-util"}
 * dependency. See {@link ProtobufJsonFormatHttpMessageConverter} for a configurable variant.
 *
 * <p>This converter requires Protobuf 3 or higher as of 4.0
 *
 * @author Alex Antonov
 * @author Brian Clozel
 * @author Juergen Hoeller
 * @author Sebastien Deleuze
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see JsonFormat
 * @see ProtobufJsonFormatHttpMessageConverter
 * @since 1.0
 */
public class ProtobufHttpMessageConverter extends AbstractHttpMessageConverter<MessageOrBuilder> {

  /**
   * The media-type for protobuf {@code application/x-protobuf}.
   */
  public static final MediaType PROTOBUF = MediaType.APPLICATION_PROTOBUF;

  /**
   * The media-type for protobuf {@code application/*+x-protobuf}.
   */
  public static final MediaType PLUS_PROTOBUF = new MediaType("application", "*+x-protobuf");

  /**
   * The HTTP header containing the protobuf schema.
   */
  public static final String X_PROTOBUF_SCHEMA_HEADER = "X-Protobuf-Schema";

  /**
   * The HTTP header containing the protobuf message.
   */
  public static final String X_PROTOBUF_MESSAGE_HEADER = "X-Protobuf-Message";

  private static final ConcurrentReferenceHashMap<Class<?>, Method> methodCache = new ConcurrentReferenceHashMap<>();

  final ExtensionRegistry extensionRegistry;

  @Nullable
  private final ProtobufFormatSupport protobufFormatSupport;

  /**
   * Flag populate protobuf headers to response
   */
  private boolean populateProtoHeader = true;

  /**
   * Construct a new {@code ProtobufHttpMessageConverter}.
   */
  public ProtobufHttpMessageConverter() {
    this(null, null);
  }

  /**
   * Construct a new {@code ProtobufHttpMessageConverter} with a registry that specifies
   * protocol message extensions.
   *
   * @param extensionRegistry the registry to populate
   */
  public ProtobufHttpMessageConverter(ExtensionRegistry extensionRegistry) {
    this(null, extensionRegistry);
  }

  protected ProtobufHttpMessageConverter(@Nullable ProtobufFormatSupport formatSupport, @Nullable ExtensionRegistry extensionRegistry) {
    if (formatSupport != null) {
      this.protobufFormatSupport = formatSupport;
    }
    else if (isPresent(Feature.PROTOBUF_UTIL)) {
      this.protobufFormatSupport = new ProtobufJavaUtilSupport(null, null);
    }
    else {
      this.protobufFormatSupport = null;
    }

    setSupportedMediaTypes(this.protobufFormatSupport != null
            ? this.protobufFormatSupport.supportedMediaTypes()
            : new MediaType[] { PROTOBUF, PLUS_PROTOBUF, TEXT_PLAIN });

    this.extensionRegistry = (extensionRegistry == null ? ExtensionRegistry.newInstance() : extensionRegistry);
  }

  /**
   * Flag to indicate whether to populate protobuf headers in the response.
   *
   * @param populateProtoHeader whether to populate protobuf headers in the response
   * @see #X_PROTOBUF_SCHEMA_HEADER
   * @see #X_PROTOBUF_MESSAGE_HEADER
   * @see #setProtoHeader(HttpOutputMessage, MessageOrBuilder)
   */
  public void setPopulateProtoHeader(boolean populateProtoHeader) {
    this.populateProtoHeader = populateProtoHeader;
  }

  @Override
  protected boolean supports(Class<?> clazz) {
    return MessageOrBuilder.class.isAssignableFrom(clazz);
  }

  @Override
  public boolean canRead(Class<?> clazz, @Nullable MediaType mediaType) {
    return Message.class.isAssignableFrom(clazz) && canRead(mediaType);
  }

  @Override
  protected @Nullable MediaType getDefaultContentType(MessageOrBuilder message) {
    return PROTOBUF;
  }

  @Override
  protected Message readInternal(Class<? extends MessageOrBuilder> clazz, HttpInputMessage inputMessage)
          throws IOException, HttpMessageNotReadableException //
  {
    MediaType contentType = inputMessage.getContentType();
    if (contentType == null) {
      contentType = PROTOBUF;
    }

    var builder = createMessageBuilder(clazz);
    if (PROTOBUF.isCompatibleWith(contentType) || PLUS_PROTOBUF.isCompatibleWith(contentType)) {
      builder.mergeFrom(inputMessage.getBody(), this.extensionRegistry);
      return builder.build();
    }
    if (TEXT_PLAIN.isCompatibleWith(contentType)) {
      Charset charset = getCharset(contentType);
      InputStreamReader reader = new InputStreamReader(inputMessage.getBody(), charset);
      TextFormat.merge(reader, this.extensionRegistry, builder);
      return builder.build();
    }

    if (protobufFormatSupport != null) {
      for (MediaType supportedMediaType : protobufFormatSupport.supportedMediaTypes()) {
        if (supportedMediaType.includes(contentType)) {
          Charset charset = getCharset(contentType);
          protobufFormatSupport.merge(inputMessage, charset, contentType, this.extensionRegistry, builder);
          return builder.build();
        }
      }
    }

    // fallback to defaults, canRead is returns true
    builder.mergeFrom(inputMessage.getBody(), this.extensionRegistry);
    return builder.build();
  }

  /**
   * Create a new {@code Message.Builder} instance for the given class.
   * <p>This method uses a ConcurrentReferenceHashMap for caching method lookups.
   */
  private Message.Builder createMessageBuilder(Class<?> clazz) {
    try {
      Method method = methodCache.get(clazz);
      if (method == null) {
        method = clazz.getMethod("newBuilder");
        methodCache.put(clazz, method);
      }
      return (Message.Builder) method.invoke(clazz);
    }
    catch (Exception ex) {
      throw new HttpMessageConversionException(
              "Invalid Protobuf Message type: no invocable newBuilder() method on " + clazz, ex);
    }
  }

  @Override
  protected boolean canWrite(@Nullable MediaType mediaType) {
    return super.canWrite(mediaType)
            || (protobufFormatSupport != null && protobufFormatSupport.supportsWriteOnly(mediaType));
  }

  @Override
  protected void writeInternal(MessageOrBuilder message, HttpOutputMessage outputMessage)
          throws IOException, HttpMessageNotWritableException //
  {

    MediaType contentType = outputMessage.getContentType();
    if (contentType == null) {
      contentType = getDefaultContentType(message);
      Assert.state(contentType != null, "No content type");
    }

    if (PROTOBUF.isCompatibleWith(contentType) || PLUS_PROTOBUF.isCompatibleWith(contentType)) {
      if (populateProtoHeader) {
        setProtoHeader(outputMessage, message);
      }
      if (message instanceof Message.Builder builder) {
        builder.build().writeTo(outputMessage.getBody());
      }
      else {
        ((Message) message).writeTo(outputMessage.getBody());
      }
    }
    else if (TEXT_PLAIN.isCompatibleWith(contentType)) {
      OutputStreamWriter outputStreamWriter = new OutputStreamWriter(outputMessage.getBody(), getCharset(contentType));
      TextFormat.printer().print(message, outputStreamWriter);
      outputStreamWriter.flush();
    }
    else if (protobufFormatSupport != null) {
      protobufFormatSupport.print(message, outputMessage, contentType);
    }
  }

  private static Charset getCharset(MediaType contentType) {
    Charset charset = contentType.getCharset();
    if (charset == null) {
      charset = Constant.DEFAULT_CHARSET;
    }
    return charset;
  }

  /**
   * Set the "X-Protobuf-*" HTTP headers when responding with a message of
   * content type "application/x-protobuf"
   * <p><b>Note:</b> <code>outputMessage.getBody()</code> should not have been called
   * before because it writes HTTP headers (making them read only).</p>
   */
  protected void setProtoHeader(HttpOutputMessage response, MessageOrBuilder message) {
    Descriptors.Descriptor descriptorForType = message.getDescriptorForType();
    response.setHeader(X_PROTOBUF_SCHEMA_HEADER, descriptorForType.getFile().getName());
    response.setHeader(X_PROTOBUF_MESSAGE_HEADER, descriptorForType.getFullName());
  }

  @Override
  protected boolean supportsRepeatableWrites(MessageOrBuilder message) {
    return true;
  }

  /**
   * Protobuf format support.
   */
  protected interface ProtobufFormatSupport {

    MediaType[] supportedMediaTypes();

    boolean supportsWriteOnly(@Nullable MediaType mediaType);

    void merge(HttpInputMessage input, Charset charset, MediaType contentType,
            ExtensionRegistry extensionRegistry, Message.Builder builder)
            throws IOException, HttpMessageConversionException;

    void print(MessageOrBuilder message, HttpOutputMessage output, MediaType contentType)
            throws IOException, HttpMessageConversionException;
  }

  /**
   * {@link ProtobufFormatSupport} implementation used when
   * {@code com.google.protobuf.util.JsonFormat} is available.
   */
  static class ProtobufJavaUtilSupport implements ProtobufFormatSupport {

    private final JsonFormat.Parser parser;

    private final JsonFormat.Printer printer;

    public ProtobufJavaUtilSupport(JsonFormat.@Nullable Parser parser, JsonFormat.@Nullable Printer printer) {
      this.parser = parser != null ? parser : JsonFormat.parser();
      this.printer = printer != null ? printer : JsonFormat.printer();
    }

    @Override
    public MediaType[] supportedMediaTypes() {
      return new MediaType[] { PROTOBUF, PLUS_PROTOBUF, TEXT_PLAIN, APPLICATION_JSON };
    }

    @Override
    public boolean supportsWriteOnly(@Nullable MediaType mediaType) {
      return false;
    }

    @Override
    public void merge(HttpInputMessage input, Charset charset, MediaType contentType,
            ExtensionRegistry extensionRegistry, Message.Builder builder)
            throws IOException, HttpMessageConversionException //
    {

      if (contentType.isCompatibleWith(APPLICATION_JSON)) {
        InputStreamReader reader = new InputStreamReader(input.getBody(), charset);
        this.parser.merge(reader, builder);
      }
      else {
        throw new HttpMessageConversionException(
                "protobuf-java-util does not support parsing " + contentType);
      }
    }

    @Override
    public void print(MessageOrBuilder message, HttpOutputMessage output, MediaType contentType)
            throws IOException, HttpMessageConversionException //
    {

      if (contentType.isCompatibleWith(APPLICATION_JSON)) {
        OutputStreamWriter writer = new OutputStreamWriter(output.getBody(), getCharset(contentType));
        this.printer.appendTo(message, writer);
        writer.flush();
      }
      else {
        throw new HttpMessageConversionException(
                "protobuf-java-util does not support printing " + contentType);
      }
    }
  }

}
