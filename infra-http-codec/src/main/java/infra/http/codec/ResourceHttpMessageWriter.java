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

package infra.http.codec;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;

import infra.core.ResolvableType;
import infra.core.codec.Hints;
import infra.core.codec.ResourceDecoder;
import infra.core.codec.ResourceEncoder;
import infra.core.io.InputStreamResource;
import infra.core.io.Resource;
import infra.core.io.ResourceRegion;
import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DataBufferFactory;
import infra.http.HttpHeaders;
import infra.http.HttpLogging;
import infra.http.MediaType;
import infra.http.MediaTypeFactory;
import infra.http.reactive.ReactiveHttpOutputMessage;
import infra.http.reactive.ZeroCopyHttpOutputMessage;
import infra.logging.Logger;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * {@code HttpMessageWriter} that can write a {@link Resource}.
 *
 * <p>Also an implementation of {@code HttpMessageWriter} with support for writing one
 * or more {@link ResourceRegion}'s based on the HTTP ranges specified in the request.
 *
 * <p>For reading to a Resource, use {@link ResourceDecoder} wrapped with
 * {@link DecoderHttpMessageReader}.
 *
 * @author Arjen Poutsma
 * @author Brian Clozel
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see ResourceEncoder
 * @see ResourceRegionEncoder
 * @see HttpRange
 * @since 1.0
 */
public class ResourceHttpMessageWriter implements HttpMessageWriter<Resource> {

  private static final Logger logger = HttpLogging.forLogName(ResourceHttpMessageWriter.class);

  private final ResourceEncoder encoder;

  private final List<MediaType> mediaTypes;

  public ResourceHttpMessageWriter() {
    this(ResourceEncoder.DEFAULT_BUFFER_SIZE);
  }

  public ResourceHttpMessageWriter(int bufferSize) {
    this.encoder = new ResourceEncoder(bufferSize);
    this.mediaTypes = MediaType.asMediaTypes(this.encoder.getEncodableMimeTypes());
  }

  @Override
  public boolean canWrite(ResolvableType elementType, @Nullable MediaType mediaType) {
    return this.encoder.canEncode(elementType, mediaType);
  }

  @Override
  public List<MediaType> getWritableMediaTypes() {
    return this.mediaTypes;
  }

  // Client or server: single Resource...

  @Override
  public Mono<Void> write(Publisher<? extends Resource> inputStream, ResolvableType elementType,
          @Nullable MediaType mediaType, ReactiveHttpOutputMessage message, Map<String, Object> hints) {

    return Mono.from(inputStream)
            .flatMap(resource -> writeResource(resource, elementType, mediaType, message, hints));
  }

  private Mono<Void> writeResource(Resource resource, ResolvableType type,
          @Nullable MediaType mediaType, ReactiveHttpOutputMessage message, Map<String, Object> hints) {

    return addDefaultHeaders(message, resource, mediaType, hints)
            .then(Mono.defer(() -> {
              Mono<Void> result = zeroCopy(resource, null, message, hints);
              if (result != null) {
                return result;
              }
              else {
                Mono<Resource> input = Mono.just(resource);
                DataBufferFactory factory = message.bufferFactory();
                Flux<DataBuffer> body = this.encoder.encode(input, factory, type, message.getContentType(), hints)
                        .subscribeOn(Schedulers.boundedElastic());
                if (logger.isDebugEnabled()) {
                  body = body.doOnNext(buffer -> Hints.touchDataBuffer(buffer, hints, logger));
                }
                return message.writeWith(body);
              }
            }));
  }

  /**
   * Adds the default headers for the given resource to the given message.
   */
  public Mono<Void> addDefaultHeaders(ReactiveHttpOutputMessage message,
          Resource resource, @Nullable MediaType contentType, Map<String, Object> hints) {
    return Mono.defer(() -> {
      HttpHeaders headers = message.getHeaders();
      MediaType resourceMediaType = getResourceMediaType(contentType, resource, hints);
      headers.setContentType(resourceMediaType);
      if (headers.contains(HttpHeaders.CONTENT_LENGTH)) {
        return Mono.empty();
      }
      return lengthOf(resource)
              .flatMap(contentLength -> {
                headers.setContentLength(contentLength);
                return Mono.empty();
              });
    });
  }

  protected static MediaType getResourceMediaType(@Nullable MediaType mediaType, Resource resource, Map<String, Object> hints) {
    if (mediaType != null && mediaType.isConcrete() && !mediaType.equals(MediaType.APPLICATION_OCTET_STREAM)) {
      return mediaType;
    }
    mediaType = MediaTypeFactory.getMediaType(resource)
            .orElse(MediaType.APPLICATION_OCTET_STREAM);
    if (logger.isDebugEnabled() && !Hints.isLoggingSuppressed(hints)) {
      logger.debug("{}Resource associated with '{}'", Hints.getLogPrefix(hints), mediaType);
    }
    return mediaType;
  }

  protected static Mono<Long> lengthOf(Resource resource) {
    // Don't consume InputStream...
    if (InputStreamResource.class != resource.getClass()) {
      return Mono.fromCallable(resource::contentLength)
              .filter(length -> length != -1L)
              .onErrorComplete(IOException.class)
              .subscribeOn(Schedulers.boundedElastic());
    }
    else {
      return Mono.empty();
    }
  }

  protected static @Nullable Mono<Void> zeroCopy(Resource resource,
          @Nullable ResourceRegion region, ReactiveHttpOutputMessage message, Map<String, Object> hints) {

    if (message instanceof ZeroCopyHttpOutputMessage zchom && resource.isFile()) {
      try {
        Path filePath = resource.getFilePath();
        long pos = region != null ? region.getPosition() : 0;
        long count = region != null ? region.getCount() : Files.size(filePath);
        if (logger.isDebugEnabled()) {
          String formatted = region != null ? "region " + pos + "-" + (count) + " of " : "";
          logger.debug("{}Zero-copy {}[{}]", Hints.getLogPrefix(hints), formatted, resource);
        }
        return zchom.writeWith(filePath, pos, count);
      }
      catch (IOException ex) {
        // returning null below leads to fallback code path
      }
    }
    return null;
  }

}
