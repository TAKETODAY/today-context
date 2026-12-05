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

import java.util.List;
import java.util.Map;

import infra.core.ResolvableType;
import infra.core.io.Resource;
import infra.http.MediaType;
import infra.http.codec.BodyInserter;
import infra.http.codec.HttpMessageWriter;
import infra.http.reactive.ReactiveHttpOutputMessage;
import reactor.core.publisher.Mono;

/**
 * Supplies the current request to a range-capable writer selected by a body inserter.
 * Register a {@link ServerResourceHttpMessageWriter} in the writer list to enable range handling.
 */
public record ServerBodyInserterContext(ServerHttpRequest request,
        List<HttpMessageWriter<?>> messageWriters, Map<String, Object> hints) implements BodyInserter.Context {

  @Override
  @SuppressWarnings("unchecked")
  public <T> Mono<Void> write(HttpMessageWriter<T> writer, Publisher<? extends T> body,
          ResolvableType type, @Nullable MediaType mediaType, ReactiveHttpOutputMessage message) {
    if (writer instanceof ServerResourceHttpMessageWriter resourceWriter && message instanceof ServerHttpResponse response) {
      // Selection of this writer implies the publisher contains Resource values.
      return resourceWriter.write((Publisher<? extends Resource>) body, type, mediaType, this.request, response, this.hints);
    }
    return writer.write(body, type, type, mediaType, message, this.hints);
  }
}
