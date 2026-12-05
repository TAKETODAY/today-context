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

package infra.http.reactive;

import org.reactivestreams.Publisher;

import infra.core.io.buffer.DataBuffer;
import infra.http.HttpMessage;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * An "reactive" HTTP input message that exposes the input as {@link Publisher}.
 *
 * <p>Typically implemented by an HTTP request on the server-side or a response
 * on the client-side.
 *
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface ReactiveHttpInputMessage extends HttpMessage {

  /**
   * Return the body of the message as a {@link Publisher}.
   *
   * @return the body content publisher
   */
  Flux<DataBuffer> getBody();

  /**
   * Abandon an unread body when the transport requires explicit cleanup.
   * By default, leave the body unsubscribed.
   */
  default Mono<Void> discardBody() {
    return Mono.empty();
  }

}
