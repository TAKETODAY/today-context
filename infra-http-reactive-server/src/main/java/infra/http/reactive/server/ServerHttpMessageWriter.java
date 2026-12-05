/*
 * Copyright 2017 - 2026 the TODAY authors.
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

package infra.http.reactive.server;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;

import java.util.Map;

import infra.core.ResolvableType;
import infra.http.MediaType;
import infra.http.codec.HttpMessageWriter;
import reactor.core.publisher.Mono;

/**
 * An HTTP message writer that can use the current server request when writing a response.
 *
 * @param <T> the type of elements in the response body
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @see ServerBodyInserterContext
 * @since 1.0
 */
public interface ServerHttpMessageWriter<T> extends HttpMessageWriter<T> {

  /**
   * Write a response after this writer has been selected by {@link #canWrite}.
   *
   * @param body the elements to write
   * @param actualType the declared body type, which may contain a reactive wrapper
   * @param elementType the type of elements in the body
   * @param mediaType the media type to write, or {@code null} to use the writer's default
   * @param request the current request
   * @param response the response to write to
   * @param hints additional information for encoding and writing the body
   * @return a publisher that signals completion or failure
   */
  Mono<Void> write(Publisher<? extends T> body, ResolvableType actualType, ResolvableType elementType,
          @Nullable MediaType mediaType, ServerHttpRequest request, ServerHttpResponse response, Map<String, Object> hints);

}
