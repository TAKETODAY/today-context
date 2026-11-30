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

package infra.web.reactive.client;

import org.jspecify.annotations.Nullable;

import java.nio.charset.Charset;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalLong;
import java.util.function.Function;
import java.util.function.Supplier;

import infra.core.ParameterizedTypeReference;
import infra.core.ResolvableType;
import infra.core.codec.Decoder;
import infra.core.codec.Hints;
import infra.core.io.buffer.DataBuffer;
import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.http.HttpHeaders;
import infra.http.HttpRequest;
import infra.http.HttpStatus;
import infra.http.HttpStatusCode;
import infra.http.MediaType;
import infra.http.ResponseCookie;
import infra.http.ResponseEntity;
import infra.http.codec.DecoderHttpMessageReader;
import infra.http.codec.HttpMessageReader;
import infra.http.reactive.client.ClientHttpResponse;
import infra.http.reactive.server.ServerHttpResponse;
import infra.util.Assert;
import infra.lang.Constant;
import infra.util.MimeType;
import infra.util.MultiValueMap;
import infra.web.reactive.BodyExtractor;
import infra.web.reactive.BodyExtractors;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Default implementation of {@link ClientResponse}.
 *
 * @author Arjen Poutsma
 * @author Brian Clozel
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
final class DefaultClientResponse implements ClientResponse {

  private static final byte[] EMPTY = Constant.EMPTY_BYTES;

  private final ClientHttpResponse response;

  private final Headers headers;

  private final ExchangeStrategies strategies;

  private final String logPrefix;

  private final String requestDescription;

  private final Supplier<HttpRequest> requestSupplier;

  private final BodyExtractor.Context bodyExtractorContext;

  public DefaultClientResponse(ClientHttpResponse response, ExchangeStrategies strategies,
          String logPrefix, String requestDescription, Supplier<HttpRequest> requestSupplier) {

    this.response = response;
    this.logPrefix = logPrefix;
    this.strategies = strategies;
    this.headers = new DefaultHeaders();
    this.requestSupplier = requestSupplier;
    this.requestDescription = requestDescription;
    this.bodyExtractorContext = new BodyExtractor.Context() {
      @Override
      public List<HttpMessageReader<?>> messageReaders() {
        return strategies.messageReaders();
      }

      @Override
      public Optional<ServerHttpResponse> serverResponse() {
        return Optional.empty();
      }

      @Override
      public Map<String, Object> hints() {
        return Hints.from(Hints.LOG_PREFIX_HINT, logPrefix);
      }
    };
  }

  @Override
  public ExchangeStrategies strategies() {
    return strategies;
  }

  @Override
  public HttpStatusCode statusCode() {
    return response.getStatusCode();
  }

  @Override
  public int rawStatusCode() {
    return response.getRawStatusCode();
  }

  @Override
  public Headers headers() {
    return headers;
  }

  @Override
  public MultiValueMap<String, ResponseCookie> cookies() {
    return response.getCookies();
  }

  @SuppressWarnings("unchecked")
  @Override
  public <T> T body(BodyExtractor<T, ? super ClientHttpResponse> extractor) {
    T result = extractor.extract(response, bodyExtractorContext);
    if (result instanceof Mono<?> mono) {
      return (T) mono.checkpoint("Body from " + requestDescription + " [DefaultClientResponse]");
    }
    else if (result instanceof Flux<?> flux) {
      return (T) flux.checkpoint("Body from " + requestDescription + " [DefaultClientResponse]");
    }
    else {
      return result;
    }
  }

  @Override
  public <T> Mono<T> bodyToMono(Class<? extends T> elementClass) {
    return body(BodyExtractors.toMono(elementClass));
  }

  @Override
  public <T> Mono<T> bodyToMono(ParameterizedTypeReference<T> elementTypeRef) {
    return body(BodyExtractors.toMono(elementTypeRef));
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T> Flux<T> bodyToFlux(Class<? extends T> elementClass) {
    return elementClass.equals(DataBuffer.class) ?
            (Flux<T>) body(BodyExtractors.toDataBuffers()) : body(BodyExtractors.toFlux(elementClass));
  }

  @Override
  public <T> Flux<T> bodyToFlux(ParameterizedTypeReference<T> elementTypeRef) {
    return body(BodyExtractors.toFlux(elementTypeRef));
  }

  @Override
  public Mono<Void> releaseBody() {
    return body(BodyExtractors.toDataBuffers())
            .map(DataBuffer::release).then();
  }

  @Override
  public Mono<ResponseEntity<Void>> toBodilessEntity() {
    return releaseBody().then(WebClientUtils.mapToEntity(this, Mono.empty()));
  }

  @Override
  public <T> Mono<ResponseEntity<T>> toEntity(Class<T> bodyType) {
    return WebClientUtils.mapToEntity(this, bodyToMono(bodyType));
  }

  @Override
  public <T> Mono<ResponseEntity<T>> toEntity(ParameterizedTypeReference<T> bodyTypeReference) {
    return WebClientUtils.mapToEntity(this, bodyToMono(bodyTypeReference));
  }

  @Override
  public <T> Mono<ResponseEntity<List<T>>> toEntityList(Class<T> elementClass) {
    return WebClientUtils.mapToEntityList(this, bodyToFlux(elementClass));
  }

  @Override
  public <T> Mono<ResponseEntity<List<T>>> toEntityList(ParameterizedTypeReference<T> elementTypeRef) {
    return WebClientUtils.mapToEntityList(this, bodyToFlux(elementTypeRef));
  }

  @Override
  @SuppressWarnings("NullAway")
  public Mono<WebClientResponseException> createException() {
    return bodyToMono(byte[].class)
            .defaultIfEmpty(EMPTY)
            .onErrorReturn(ex -> !(ex instanceof Error), EMPTY)
            .map(bodyBytes -> {
              HttpRequest request = requestSupplier.get();
              Optional<MediaType> mediaType = headers().contentType();
              Charset charset = mediaType.map(MimeType::getCharset).orElse(null);
              HttpStatusCode statusCode = statusCode();

              WebClientResponseException exception;
              if (statusCode instanceof HttpStatus httpStatus) {
                exception = WebClientResponseException.create(
                        statusCode,
                        httpStatus.getReasonPhrase(),
                        headers().asHttpHeaders(),
                        bodyBytes,
                        charset,
                        request);
              }
              else {
                exception = new UnknownHttpStatusCodeException(
                        statusCode,
                        headers().asHttpHeaders(),
                        bodyBytes,
                        charset,
                        request);
              }
              exception.setBodyDecodeFunction(initDecodeFunction(bodyBytes, mediaType.orElse(null)));
              return exception;
            });
  }

  @SuppressWarnings("NullAway")
  private Function<ResolvableType, ? extends @Nullable Object> initDecodeFunction(byte @Nullable [] body, @Nullable MediaType contentType) {
    return targetType -> {
      if (body == null || body.length == 0) {
        return null;
      }
      Decoder<?> decoder = null;
      for (HttpMessageReader<?> reader : strategies().messageReaders()) {
        if (reader.canRead(targetType, contentType)) {
          if (reader instanceof DecoderHttpMessageReader<?> decoderReader) {
            decoder = decoderReader.getDecoder();
            break;
          }
        }
      }
      Assert.state(decoder != null, "No suitable decoder");
      DataBuffer buffer = DefaultDataBufferFactory.sharedInstance.wrap(body);
      return decoder.decode(buffer, targetType, null, Collections.emptyMap());
    };
  }

  @Override
  public <T> Mono<T> createError() {
    return createException().flatMap(Mono::error);
  }

  @Override
  public String logPrefix() {
    return logPrefix;
  }

  // Used by DefaultClientResponseBuilder
  HttpRequest request() {
    return requestSupplier.get();
  }

  private final class DefaultHeaders implements Headers {

    private final HttpHeaders httpHeaders = response.getHeaders().asReadOnly();

    @Override
    public OptionalLong contentLength() {
      return toOptionalLong(httpHeaders.getContentLength());
    }

    @Override
    public Optional<MediaType> contentType() {
      return Optional.ofNullable(httpHeaders.getContentType());
    }

    @Override
    public List<String> header(String headerName) {
      List<String> headerValues = httpHeaders.get(headerName);
      return (headerValues != null ? headerValues : Collections.emptyList());
    }

    @Override
    public HttpHeaders asHttpHeaders() {
      return httpHeaders;
    }

    private OptionalLong toOptionalLong(long value) {
      return (value != -1 ? OptionalLong.of(value) : OptionalLong.empty());
    }
  }

}
