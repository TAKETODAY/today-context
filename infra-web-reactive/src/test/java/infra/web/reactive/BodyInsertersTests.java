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

package infra.web.reactive;

import com.fasterxml.jackson.annotation.JsonView;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.net.URI;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import infra.core.ParameterizedTypeReference;
import infra.core.codec.ByteBufferEncoder;
import infra.core.codec.CharSequenceEncoder;
import infra.core.io.ClassPathResource;
import infra.core.io.Resource;
import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DataBufferUtils;
import infra.core.io.buffer.DefaultDataBuffer;
import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.http.HttpMethod;
import infra.http.HttpRange;
import infra.http.MediaType;
import infra.http.reactive.ReactiveHttpOutputMessage;
import infra.http.codec.EncoderHttpMessageWriter;
import infra.http.codec.FormHttpMessageWriter;
import infra.http.codec.HttpMessageWriter;
import infra.http.codec.ResourceHttpMessageWriter;
import infra.http.ServerSentEvent;
import infra.http.codec.ServerSentEventHttpMessageWriter;
import infra.http.codec.json.JacksonJsonEncoder;
import infra.http.codec.multipart.MultipartHttpMessageWriter;
import infra.http.reactive.client.ClientHttpRequest;
import infra.http.reactive.server.ServerHttpRequest;
import infra.http.reactive.server.ServerHttpResponse;
import infra.test.classpath.resources.WithResource;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import infra.web.testfixture.http.client.reactive.MockClientHttpRequest;
import infra.web.testfixture.http.server.reactive.MockServerHttpRequest;
import infra.web.testfixture.http.server.reactive.MockServerHttpResponse;
import io.reactivex.rxjava3.core.Single;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

import static infra.http.codec.JacksonCodecSupport.JSON_VIEW_HINT;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Arjen Poutsma
 * @author Sebastien Deleuze
 */
class BodyInsertersTests {

  private static final String RESPONSE_TEXT = "Hello World\nThis is a sample response text file.\n";

  private BodyInserter.Context context;

  private Map<String, Object> hints;

  @BeforeEach
  void createContext() {
    final List<HttpMessageWriter<?>> messageWriters = new ArrayList<>();
    messageWriters.add(new EncoderHttpMessageWriter<>(new ByteBufferEncoder()));
    messageWriters.add(new EncoderHttpMessageWriter<>(CharSequenceEncoder.textPlainOnly()));
    messageWriters.add(new ResourceHttpMessageWriter());
    JacksonJsonEncoder jsonEncoder = new JacksonJsonEncoder();
    messageWriters.add(new EncoderHttpMessageWriter<>(jsonEncoder));
    messageWriters.add(new ServerSentEventHttpMessageWriter(jsonEncoder));
    messageWriters.add(new FormHttpMessageWriter());
    messageWriters.add(new EncoderHttpMessageWriter<>(CharSequenceEncoder.allMimeTypes()));
    messageWriters.add(new MultipartHttpMessageWriter(messageWriters));

    this.context = new BodyInserter.Context() {
      @Override
      public List<HttpMessageWriter<?>> messageWriters() {
        return messageWriters;
      }

      @Override
      public Optional<ServerHttpRequest> serverRequest() {
        return Optional.empty();
      }

      @Override
      public Map<String, Object> hints() {
        return hints;
      }
    };
    this.hints = new HashMap<>();
  }

  @Test
  void ofString() {
    String body = "foo";
    BodyInserter<String, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromValue(body);

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();
    StepVerifier.create(response.getBody())
            .consumeNextWith(buf -> {
              String actual = buf.toString(UTF_8);
              assertThat(actual).isEqualTo("foo");
            })
            .expectComplete()
            .verify();
  }

  @Test
  void ofObject() {
    User body = new User("foo", "bar");
    BodyInserter<User, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromValue(body);
    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();

    StepVerifier.create(response.getBodyAsString())
            .expectNext("{\"username\":\"foo\",\"password\":\"bar\"}")
            .expectComplete()
            .verify();
  }

  @Test
  void ofObjectWithHints() {
    User body = new User("foo", "bar");
    BodyInserter<User, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromValue(body);
    this.hints.put(JSON_VIEW_HINT, SafeToSerialize.class);
    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();

    StepVerifier.create(response.getBodyAsString())
            .expectNext("{\"username\":\"foo\"}")
            .expectComplete()
            .verify();
  }

  @Test
  void ofProducerWithMono() {
    Mono<User> body = Mono.just(new User("foo", "bar"));
    BodyInserter<?, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromProducer(body, User.class);

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();
    StepVerifier.create(response.getBodyAsString())
            .expectNext("{\"username\":\"foo\",\"password\":\"bar\"}")
            .expectComplete()
            .verify();
  }

  @Test
  void ofProducerWithFlux() {
    Flux<String> body = Flux.just("foo");
    BodyInserter<?, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromProducer(body, String.class);

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();
    StepVerifier.create(response.getBody())
            .consumeNextWith(buf -> {
              String actual = buf.toString(UTF_8);
              assertThat(actual).isEqualTo("foo");
            })
            .expectComplete()
            .verify();
  }

  @Test
  void ofProducerWithSingle() {
    Single<User> body = Single.just(new User("foo", "bar"));
    BodyInserter<?, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromProducer(body, User.class);

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();
    StepVerifier.create(response.getBodyAsString())
            .expectNext("{\"username\":\"foo\",\"password\":\"bar\"}")
            .expectComplete()
            .verify();
  }

  @Test
  void ofPublisher() {
    Flux<String> body = Flux.just("foo");
    BodyInserter<Flux<String>, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromPublisher(body, String.class);

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();
    StepVerifier.create(response.getBody())
            .consumeNextWith(buf -> {
              String actual = buf.toString(UTF_8);
              assertThat(actual).isEqualTo("foo");
            })
            .expectComplete()
            .verify();
  }

  @Test
  @WithResource(name = "response.txt", content = RESPONSE_TEXT)
  void ofResource() throws IOException {
    Resource resource = new ClassPathResource("response.txt");

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = infra.web.reactive.BodyInserters.fromResource(resource).insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();

    byte[] expectedBytes = Files.readAllBytes(resource.getFile().toPath());

    StepVerifier.create(response.getBody())
            .consumeNextWith(dataBuffer -> {
              byte[] resultBytes = new byte[dataBuffer.readableBytes()];
              dataBuffer.read(resultBytes);
              dataBuffer.release();
              assertThat(resultBytes).isEqualTo(expectedBytes);
            })
            .expectComplete()
            .verify();
  }

  @Test
  @WithResource(name = "response.txt", content = RESPONSE_TEXT)
  public void ofResourceWithExplicitMediaType() throws IOException {
    Resource resource = new ClassPathResource("response.txt");

    MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.POST, "/");
    request.getHeaders().setContentType(MediaType.TEXT_MARKDOWN);
    Mono<Void> result = infra.web.reactive.BodyInserters.fromResource(resource).insert(request, this.context);
    StepVerifier.create(result).expectComplete().verify();

    byte[] expectedBytes = Files.readAllBytes(resource.getFile().toPath());

    assertThat(request.getHeaders().getContentType()).isEqualTo(MediaType.TEXT_MARKDOWN);
    StepVerifier.create(request.getBody())
            .consumeNextWith(dataBuffer -> {
              byte[] resultBytes = new byte[dataBuffer.readableBytes()];
              dataBuffer.read(resultBytes);
              dataBuffer.release();
              assertThat(resultBytes).isEqualTo(expectedBytes);
            })
            .expectComplete()
            .verify();
  }

  @Test
  @WithResource(name = "response.txt", content = RESPONSE_TEXT)
  void ofResourceRange() throws IOException {
    final int rangeStart = 10;
    Resource body = new ClassPathResource("response.txt");
    BodyInserter<Resource, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromResource(body);

    MockServerHttpRequest request = MockServerHttpRequest.get("/foo")
            .range(HttpRange.createByteRange(rangeStart))
            .build();
    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, new BodyInserter.Context() {
      @Override
      public List<HttpMessageWriter<?>> messageWriters() {
        return Collections.singletonList(new ResourceHttpMessageWriter());
      }

      @Override
      public Optional<ServerHttpRequest> serverRequest() {
        return Optional.of(request);
      }

      @Override
      public Map<String, Object> hints() {
        return hints;
      }
    });
    StepVerifier.create(result).expectComplete().verify();

    byte[] allBytes = Files.readAllBytes(body.getFile().toPath());
    byte[] expectedBytes = new byte[allBytes.length - rangeStart];
    System.arraycopy(allBytes, rangeStart, expectedBytes, 0, expectedBytes.length);

    StepVerifier.create(response.getBody())
            .consumeNextWith(dataBuffer -> {
              byte[] resultBytes = new byte[dataBuffer.readableBytes()];
              dataBuffer.read(resultBytes);
              dataBuffer.release();
              assertThat(resultBytes).isEqualTo(expectedBytes);
            })
            .expectComplete()
            .verify();
  }

  @Test
  void ofServerSentEventFlux() {
    ServerSentEvent<String> event = ServerSentEvent.builder("foo").build();
    Flux<ServerSentEvent<String>> body = Flux.just(event);
    BodyInserter<Flux<ServerSentEvent<String>>, ServerHttpResponse> inserter =
            infra.web.reactive.BodyInserters.fromServerSentEvents(body);

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectNextCount(0).expectComplete().verify();
  }

  @Test
  void fromFormDataMap() {
    MultiValueMap<String, String> body = new LinkedMultiValueMap<>();
    body.setOrRemove("name 1", "value 1");
    body.add("name 2", "value 2+1");
    body.add("name 2", "value 2+2");
    body.add("name 3", null);

    BodyInserter<MultiValueMap<String, String>, ClientHttpRequest>
            inserter = infra.web.reactive.BodyInserters.fromFormData(body);

    MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("https://example.com"));
    Mono<Void> result = inserter.insert(request, this.context);
    StepVerifier.create(result).expectComplete().verify();

    StepVerifier.create(request.getBody())
            .consumeNextWith(dataBuffer -> {
              byte[] resultBytes = new byte[dataBuffer.readableBytes()];
              dataBuffer.read(resultBytes);
              dataBuffer.release();
              assertThat(resultBytes).isEqualTo("name+1=value+1&name+2=value+2%2B1&name+2=value+2%2B2&name+3".getBytes(StandardCharsets.UTF_8));
            })
            .expectComplete()
            .verify();

  }

  @Test
  void fromFormDataWith() {
    BodyInserter<MultiValueMap<String, String>, ClientHttpRequest>
            inserter = infra.web.reactive.BodyInserters.fromFormData("name 1", "value 1")
            .with("name 2", "value 2+1")
            .with("name 2", "value 2+2")
            .with("name 3", null);

    MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("https://example.com"));
    Mono<Void> result = inserter.insert(request, this.context);
    StepVerifier.create(result).expectComplete().verify();

    StepVerifier.create(request.getBody())
            .consumeNextWith(dataBuffer -> {
              byte[] resultBytes = new byte[dataBuffer.readableBytes()];
              dataBuffer.read(resultBytes);
              dataBuffer.release();
              assertThat(resultBytes).isEqualTo("name+1=value+1&name+2=value+2%2B1&name+2=value+2%2B2&name+3".getBytes(StandardCharsets.UTF_8));
            })
            .expectComplete()
            .verify();

  }

  @Test
  void fromMultipartData() {
    MultiValueMap<String, Object> map = new LinkedMultiValueMap<>();
    map.setOrRemove("name 3", "value 3");

    infra.web.reactive.BodyInserters.FormInserter<Object> inserter =
            infra.web.reactive.BodyInserters.fromMultipartData("name 1", "value 1")
                    .withPublisher("name 2", Flux.just("foo", "bar", "baz"), String.class)
                    .with(map);

    MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("https://example.com"));
    Mono<Void> result = inserter.insert(request, this.context);
    StepVerifier.create(result).expectComplete().verify();

  }

  @Test  // SPR-16350
  public void fromMultipartDataWithMultipleValues() {
    MultiValueMap<String, Object> map = new LinkedMultiValueMap<>();
    map.put("name", Arrays.asList("value1", "value2"));
    infra.web.reactive.BodyInserters.FormInserter<Object> inserter = infra.web.reactive.BodyInserters.fromMultipartData(map);

    MockClientHttpRequest request = new MockClientHttpRequest(HttpMethod.GET, URI.create("https://example.com"));
    Mono<Void> result = inserter.insert(request, this.context);
    StepVerifier.create(result).expectComplete().verify();

    StepVerifier.create(DataBufferUtils.join(request.getBody()))
            .consumeNextWith(dataBuffer -> {
              byte[] resultBytes = new byte[dataBuffer.readableBytes()];
              dataBuffer.read(resultBytes);
              dataBuffer.release();
              String content = new String(resultBytes, StandardCharsets.UTF_8);
              assertThat(content).contains("""
                      Content-Disposition: form-data; name="name"\r
                      Content-Type: text/plain;charset=UTF-8\r
                      Content-Length: 6\r
                      \r
                      value1""");
              assertThat(content).contains("""
                      Content-Disposition: form-data; name="name"\r
                      Content-Type: text/plain;charset=UTF-8\r
                      Content-Length: 6\r
                      \r
                      value2""");
            })
            .expectComplete()
            .verify();
  }

  @Test
  void fromMultipartAsyncDataWritesPlainAndGenericParts() {
    var type = new ParameterizedTypeReference<List<String>>() { };
    MockClientHttpRequest plain = new MockClientHttpRequest(HttpMethod.POST, "/");
    MockClientHttpRequest generic = new MockClientHttpRequest(HttpMethod.POST, "/");

    BodyInserters.fromMultipartAsyncData("text", Mono.just("plain value"), String.class)
            .withPublisher("list", Mono.just(List.of("first")), type)
            .insert(plain, this.context).block();
    BodyInserters.fromMultipartAsyncData("list", Mono.just(List.of("second")), type)
            .insert(generic, this.context).block();

    assertThat(plain.getHeaders().getContentType().isCompatibleWith(MediaType.MULTIPART_FORM_DATA)).isTrue();
    assertThat(plain.getBodyAsString().block()).contains("name=\"text\"", "plain value", "name=\"list\"", "[\"first\"]");
    assertThat(generic.getBodyAsString().block()).contains("name=\"list\"", "[\"second\"]");
  }

  @Test
  void ofDataBuffers() {
    byte[] bytes = "foo".getBytes(UTF_8);
    DefaultDataBuffer dataBuffer = DefaultDataBufferFactory.sharedInstance.wrap(ByteBuffer.wrap(bytes));
    Flux<DataBuffer> body = Flux.just(dataBuffer);

    BodyInserter<Flux<DataBuffer>, ReactiveHttpOutputMessage> inserter = infra.web.reactive.BodyInserters.fromDataBuffers(body);

    MockServerHttpResponse response = new MockServerHttpResponse();
    Mono<Void> result = inserter.insert(response, this.context);
    StepVerifier.create(result).expectComplete().verify();

    StepVerifier.create(response.getBody())
            .expectNext(dataBuffer)
            .expectComplete()
            .verify();
  }

  interface SafeToSerialize { }

  @SuppressWarnings("unused")
  private static class User {

    @JsonView(SafeToSerialize.class)
    private String username;

    private String password;

    public User() {
    }

    public User(String username, String password) {
      this.username = username;
      this.password = password;
    }

    public String getUsername() {
      return username;
    }

    public void setUsername(String username) {
      this.username = username;
    }

    public String getPassword() {
      return password;
    }

    public void setPassword(String password) {
      this.password = password;
    }
  }

}
