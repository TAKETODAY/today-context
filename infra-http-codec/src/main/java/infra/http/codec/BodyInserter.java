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

import java.util.List;
import java.util.Map;

import infra.core.ResolvableType;
import infra.http.MediaType;
import infra.http.reactive.ReactiveHttpOutputMessage;
import reactor.core.publisher.Mono;

/**
 * A combination of functions that can populate a {@link ReactiveHttpOutputMessage} body.
 *
 * @param <T> the type of data to insert
 * @param <M> the type of {@link ReactiveHttpOutputMessage} this inserter can be applied to
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @see BodyInserters
 * @since 1.0
 */
@FunctionalInterface
public interface BodyInserter<T, M extends ReactiveHttpOutputMessage> {

  /**
   * Insert into the given output message.
   *
   * @param outputMessage the response to insert into
   * @param context the context to use
   * @return a {@code Mono} that indicates completion or error
   */
  Mono<Void> insert(M outputMessage, Context context);

  /**
   * Defines the context used during the insertion.
   */
  interface Context {

    /**
     * Return the {@link HttpMessageWriter HttpMessageWriters} to be used for response body conversion.
     *
     * @return the stream of message writers
     */
    List<HttpMessageWriter<?>> messageWriters();

    /**
     * Write the body with the selected writer.
     */
    default <T> Mono<Void> write(HttpMessageWriter<T> writer, Publisher<? extends T> body,
            ResolvableType type, @Nullable MediaType mediaType, ReactiveHttpOutputMessage message) {
      return writer.write(body, type, mediaType, message, hints());
    }

    /**
     * Return the map of hints to use for response body conversion.
     */
    Map<String, Object> hints();
  }

}
