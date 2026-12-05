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
import org.reactivestreams.Publisher;

import java.util.List;
import java.util.Map;

import infra.core.ResolvableType;
import infra.core.codec.Hints;
import infra.core.codec.ResourceEncoder;
import infra.core.codec.ResourceRegionEncoder;
import infra.core.io.Resource;
import infra.core.io.ResourceRegion;
import infra.http.HttpHeaders;
import infra.http.HttpRange;
import infra.http.HttpStatus;
import infra.http.MediaType;
import infra.http.codec.ResourceHttpMessageWriter;
import infra.http.reactive.ReactiveHttpOutputMessage;
import infra.util.MimeTypeUtils;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Writes resources in a server response, including byte ranges requested by the client.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public class ServerResourceHttpMessageWriter extends ResourceHttpMessageWriter implements ServerHttpMessageWriter<Resource> {

  private static final ResolvableType REGION_TYPE = ResolvableType.forClass(ResourceRegion.class);

  private final ResourceRegionEncoder regionEncoder;

  /**
   * Create a writer with the default resource buffer size.
   */
  public ServerResourceHttpMessageWriter() {
    this(ResourceEncoder.DEFAULT_BUFFER_SIZE);
  }

  /**
   * Create a writer with the given buffer size for buffered file writes.
   */
  public ServerResourceHttpMessageWriter(int bufferSize) {
    super(bufferSize);
    this.regionEncoder = new ResourceRegionEncoder(bufferSize);
  }

  @Override
  public Mono<Void> addDefaultHeaders(ReactiveHttpOutputMessage message, Resource resource,
          @Nullable MediaType mediaType, Map<String, Object> hints) {
    return Mono.defer(() -> {
      message.getHeaders().setOrRemove(HttpHeaders.ACCEPT_RANGES, "bytes");
      return super.addDefaultHeaders(message, resource, mediaType, hints);
    });
  }

  @Override
  public Mono<Void> write(Publisher<? extends Resource> input, ResolvableType actualType, ResolvableType elementType,
          @Nullable MediaType mediaType, ServerHttpRequest request, ServerHttpResponse response, Map<String, Object> hints) {
    return write(input, elementType, mediaType, request, response, hints);
  }

  /**
   * Write the whole resource or the byte ranges selected from the request.
   */
  public Mono<Void> write(Publisher<? extends Resource> input, ResolvableType elementType,
          @Nullable MediaType mediaType, ServerHttpRequest request, ServerHttpResponse response,
          Map<String, Object> hints) {

    HttpHeaders headers = response.getHeaders();
    headers.setOrRemove(HttpHeaders.ACCEPT_RANGES, "bytes");
    List<HttpRange> ranges;
    try {
      ranges = HttpRange.resolveRanges(request.getHeaders(), headers);
    }
    catch (IllegalArgumentException ex) {
      return handleInvalidRange(response);
    }

    if (ranges.isEmpty()) {
      return super.write(input, elementType, mediaType, response, hints);
    }
    return Mono.from(input).flatMap(resource -> {
      response.setStatusCode(HttpStatus.PARTIAL_CONTENT);
      List<ResourceRegion> regions;
      try {
        regions = HttpRange.toResourceRegions(ranges, resource);
      }
      catch (IllegalArgumentException ex) {
        return handleInvalidRange(response);
      }
      MediaType resourceMediaType = getResourceMediaType(mediaType, resource, hints);
      if (regions.size() == 1) {
        ResourceRegion region = regions.get(0);
        headers.setContentType(resourceMediaType);
        return lengthOf(resource)
                .flatMap(contentLength -> {
                  long start = region.getPosition();
                  long end = Math.min(start + region.getCount() - 1, contentLength - 1);
                  headers.add("Content-Range", "bytes " + start + '-' + end + '/' + contentLength);
                  headers.setContentLength(end - start + 1);
                  return Mono.empty();
                })
                .then(writeSingleRegion(region, response, hints));
      }

      String boundary = MimeTypeUtils.generateMultipartBoundaryString();
      headers.setContentType(MediaType.parseMediaType("multipart/byteranges;boundary=" + boundary));
      Map<String, Object> allHints = Hints.merge(hints, ResourceRegionEncoder.BOUNDARY_STRING_HINT, boundary);
      return encodeAndWriteRegions(Flux.fromIterable(regions), resourceMediaType, response, allHints);
    });
  }

  private static Mono<Void> handleInvalidRange(ServerHttpResponse response) {
    response.setStatusCode(HttpStatus.REQUESTED_RANGE_NOT_SATISFIABLE);
    return response.setComplete();
  }

  private Mono<Void> writeSingleRegion(ResourceRegion region, ServerHttpResponse response, Map<String, Object> hints) {
    Mono<Void> result = zeroCopy(region.getResource(), region, response, hints);
    if (result != null) {
      return result;
    }
    return encodeAndWriteRegions(Mono.just(region), response.getContentType(), response, hints);
  }

  private Mono<Void> encodeAndWriteRegions(Publisher<? extends ResourceRegion> regions,
          @Nullable MediaType mediaType, ServerHttpResponse response, Map<String, Object> hints) {

    return response.writeWith(this.regionEncoder.encode(regions, response.bufferFactory(), REGION_TYPE, mediaType, hints)
            .subscribeOn(Schedulers.boundedElastic()));
  }

}
