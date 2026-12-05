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
import infra.http.MediaType;
import infra.http.codec.BodyInserter;
import infra.http.codec.HttpMessageWriter;
import infra.http.reactive.ReactiveHttpOutputMessage;
import reactor.core.publisher.Mono;

/**
 * Supplies the current request to a selected {@link ServerHttpMessageWriter}
 * when a body inserter writes to a server response.
 * Use {@link infra.http.codec.ServerCodecConfigurer#create()} to configure the default server writers.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public record ServerBodyInserterContext(ServerHttpRequest request,
        List<HttpMessageWriter<?>> messageWriters, Map<String, Object> hints) implements BodyInserter.Context {

  @Override
  public <T> Mono<Void> write(HttpMessageWriter<T> writer, Publisher<? extends T> body,
          ResolvableType type, @Nullable MediaType mediaType, ReactiveHttpOutputMessage message) {
    if (writer instanceof ServerHttpMessageWriter<T> serverWriter && message instanceof ServerHttpResponse response) {
      return serverWriter.write(body, type, type, mediaType, this.request, response, this.hints);
    }
    return writer.write(body, type, type, mediaType, message, this.hints);
  }
}
