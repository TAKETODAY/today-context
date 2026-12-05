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
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;

import java.time.Duration;
import java.util.List;
import java.util.Map;

import infra.core.ResolvableType;
import infra.core.codec.CharSequenceEncoder;
import infra.core.io.Resource;
import infra.http.MediaType;
import infra.http.codec.BodyInserters;
import infra.http.codec.EncoderHttpMessageWriter;
import infra.http.codec.ResourceHttpMessageWriter;
import infra.http.codec.ServerCodecConfigurer;
import infra.web.testfixture.http.server.reactive.MockServerHttpRequest;
import infra.web.testfixture.http.server.reactive.MockServerHttpResponse;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;

class ServerBodyInserterContextTests {

  private static final Duration TIMEOUT = Duration.ofSeconds(5);

  @Test
  void configuresResourceWriterAsAnOverridableDefault() {
    var configurer = ServerCodecConfigurer.create();
    var resourceType = ResolvableType.forClass(Resource.class);

    assertThat(configurer.getWriters()).filteredOn(ResourceHttpMessageWriter.class::isInstance)
            .singleElement().isInstanceOf(ServerResourceHttpMessageWriter.class);
    var clone = configurer.clone();
    var customWriter = new ResourceHttpMessageWriter(1024);
    clone.customCodecs().register(customWriter);
    assertThat(clone.getWriters()).filteredOn(writer -> writer.canWrite(resourceType, null))
            .first().isSameAs(customWriter);

    clone.registerDefaults(false);
    assertThat(clone.getWriters()).containsExactly(customWriter);
    clone.registerDefaults(true);
    assertThat(clone.getWriters()).anyMatch(ServerResourceHttpMessageWriter.class::isInstance);
  }

  @Test
  void suppliesRequestAndResponseToSelectedServerWriter() {
    var request = MockServerHttpRequest.get("/custom").build();
    var response = new MockServerHttpResponse();
    var context = new ServerBodyInserterContext(request, List.of(new RequestPathWriter()), Map.of());

    BodyInserters.fromValue("body").insert(response, context).block(TIMEOUT);

    assertThat(response.getBodyAsString().block(TIMEOUT)).isEqualTo("/custom: body");
  }

  @Test
  void usesOrdinaryWriterWhenItDoesNotRequireServerContext() {
    var request = MockServerHttpRequest.get("/").build();
    var response = new MockServerHttpResponse();
    var writer = new EncoderHttpMessageWriter<>(CharSequenceEncoder.textPlainOnly());
    var context = new ServerBodyInserterContext(request, List.of(writer), Map.of());

    BodyInserters.fromValue("body").insert(response, context).block(TIMEOUT);

    assertThat(response.getBodyAsString().block(TIMEOUT)).isEqualTo("body");
  }

  private static class RequestPathWriter extends EncoderHttpMessageWriter<CharSequence>
          implements ServerHttpMessageWriter<CharSequence> {

    RequestPathWriter() {
      super(CharSequenceEncoder.textPlainOnly());
    }

    @Override
    public Mono<Void> write(Publisher<? extends CharSequence> body, ResolvableType actualType, ResolvableType elementType,
            @Nullable MediaType mediaType, ServerHttpRequest request, ServerHttpResponse response, Map<String, Object> hints) {
      return write(Mono.from(body).map(value -> request.getURI().getPath() + ": " + value),
              actualType, elementType, mediaType, response, hints);
    }
  }

}
