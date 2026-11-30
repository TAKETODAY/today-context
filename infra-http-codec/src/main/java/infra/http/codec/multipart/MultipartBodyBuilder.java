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

package infra.http.codec.multipart;

import org.jspecify.annotations.Nullable;
import org.reactivestreams.Publisher;

import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import infra.core.ParameterizedTypeReference;
import infra.core.ReactiveAdapterRegistry;
import infra.core.ResolvableType;
import infra.core.ResolvableTypeProvider;
import infra.core.io.Resource;
import infra.core.io.buffer.DataBuffer;
import infra.http.HttpEntity;
import infra.http.HttpHeaders;
import infra.http.MediaType;
import infra.util.Assert;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;

/**
 * Prepare the body of a multipart request, resulting in a
 * {@code MultiValueMap<String, HttpEntity>}. Parts may be concrete values or
 * via asynchronous types such as Reactor {@code Mono}, {@code Flux}, and
 * others registered in the
 * {@link ReactiveAdapterRegistry ReactiveAdapterRegistry}.
 *
 * <p>Below are examples of using this builder:
 * <pre>{@code
 *
 * // Add form field
 * MultipartBodyBuilder builder = new MultipartBodyBuilder();
 * builder.part("form field", "form value").header("foo", "bar");
 *
 * // Add file part
 * Resource image = new ClassPathResource("image.jpg");
 * builder.part("image", image).header("foo", "bar");
 *
 * // Add content (e.g. JSON)
 * Account account = ...
 * builder.part("account", account).header("foo", "bar");
 *
 * // Add content from Publisher
 * Mono<Account> accountMono = ...
 * builder.asyncPart("account", accountMono).header("foo", "bar");
 *
 * // Build and use
 * MultiValueMap<String, HttpEntity<?>> multipartBody = builder.build();
 *
 * Mono<Void> result = webClient.post()
 *     .uri("...")
 *     .body(multipartBody)
 *     .retrieve()
 *     .bodyToMono(Void.class)
 * }</pre>
 *
 * @author Arjen Poutsma
 * @author Rossen Stoyanchev
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see <a href="https://tools.ietf.org/html/rfc7578">RFC 7578</a>
 * @since 1.0
 */
public final class MultipartBodyBuilder {

  private final LinkedMultiValueMap<String, DefaultPartBuilder> parts = MultiValueMap.forLinkedHashMap();

  /**
   * Add a part where the Object may be:
   * <ul>
   * <li>String -- form field
   * <li>{@link Resource Resource} -- file part
   * <li>Object -- content to be encoded (e.g. to JSON)
   * <li>{@link HttpEntity} -- part content and headers although generally it's
   * easier to add headers through the returned builder
   * <li>{@link Part} -- a part from a server request
   * </ul>
   *
   * @param name the name of the part to add
   * @param part the part data
   * @return builder that allows for further customization of part headers
   */
  public PartBuilder part(String name, Object part) {
    return part(name, part, null);
  }

  /**
   * Variant of {@link #part(String, Object)} that also accepts a MediaType.
   *
   * @param name the name of the part to add
   * @param part the part data
   * @param contentType the media type to help with encoding the part
   * @return builder that allows for further customization of part headers
   */
  public PartBuilder part(String name, Object part, @Nullable MediaType contentType) {
    Assert.hasLength(name, "'name' must not be empty");
    Assert.notNull(part, "'part' is required");

    if (part instanceof Part partObject) {
      PartBuilder builder = asyncPart(name, partObject.content(), DataBuffer.class);
      if (!partObject.headers().isEmpty()) {
        builder.headers(headers -> {
          headers.setAll(partObject.headers());
          String filename = headers.getContentDisposition().getFilename();
          // reset to parameter name
          headers.setContentDispositionFormData(name, filename);
        });
      }
      if (contentType != null) {
        builder.contentType(contentType);
      }
      return builder;
    }

    if (part instanceof PublisherEntity<?, ?> publisherEntity) {
      PublisherPartBuilder<?, ?> builder = new PublisherPartBuilder<>(name, publisherEntity);
      if (contentType != null) {
        builder.contentType(contentType);
      }
      this.parts.add(name, builder);
      return builder;
    }

    Object partBody;
    HttpHeaders partHeaders = null;
    if (part instanceof HttpEntity<?> httpEntity) {
      partBody = httpEntity.getBody();
      partHeaders = HttpHeaders.copyOf(httpEntity.getHeaders());
    }
    else {
      partBody = part;
    }

    if (partBody instanceof Publisher) {
      throw new IllegalArgumentException("""
              Use asyncPart(String, Publisher, Class) \
              or asyncPart(String, Publisher, TypeReference) \
              or MultipartBodyBuilder.PublisherEntity""");
    }

    DefaultPartBuilder builder = new DefaultPartBuilder(name, partHeaders, partBody);
    if (contentType != null) {
      builder.contentType(contentType);
    }
    this.parts.add(name, builder);
    return builder;
  }

  /**
   * Add a part from {@link Publisher} content.
   *
   * @param name the name of the part to add
   * @param publisher a Publisher of content for the part
   * @param elementClass the type of elements contained in the publisher
   * @return builder that allows for further customization of part headers
   */
  public <T, P extends Publisher<T>> PartBuilder asyncPart(String name, P publisher, Class<T> elementClass) {
    Assert.hasLength(name, "'name' must not be empty");
    Assert.notNull(publisher, "'publisher' is required");
    Assert.notNull(elementClass, "'elementClass' is required");

    PublisherPartBuilder<T, P> builder = new PublisherPartBuilder<>(name, null, publisher, elementClass);
    this.parts.add(name, builder);
    return builder;
  }

  /**
   * Variant of {@link #asyncPart(String, Publisher, Class)} with a
   * {@link ParameterizedTypeReference} for the element type information.
   *
   * @param name the name of the part to add
   * @param publisher the part contents
   * @param typeReference the type of elements contained in the publisher
   * @return builder that allows for further customization of part headers
   */
  public <T, P extends Publisher<T>> PartBuilder asyncPart(String name, P publisher, ParameterizedTypeReference<T> typeReference) {
    Assert.hasLength(name, "'name' must not be empty");
    Assert.notNull(publisher, "'publisher' is required");
    Assert.notNull(typeReference, "'typeReference' is required");

    PublisherPartBuilder<T, P> builder = new PublisherPartBuilder<>(name, null, publisher, typeReference);
    this.parts.add(name, builder);
    return builder;
  }

  /**
   * Return a {@code MultiValueMap} with the configured parts.
   */
  public MultiValueMap<String, HttpEntity<?>> build() {
    var result = MultiValueMap.<String, HttpEntity<?>>forLinkedHashMap(this.parts.size());
    for (Map.Entry<String, List<DefaultPartBuilder>> entry : this.parts.entrySet()) {
      for (DefaultPartBuilder builder : entry.getValue()) {
        HttpEntity<?> entity = builder.build();
        result.add(entry.getKey(), entity);
      }
    }
    return result;
  }

  /**
   * Builder that allows for further customization of part headers.
   */
  public interface PartBuilder {

    /**
     * Set the {@linkplain MediaType media type} of the part.
     *
     * @param contentType the content type
     * @see HttpHeaders#setContentType(MediaType)
     */
    PartBuilder contentType(MediaType contentType);

    /**
     * Set the filename parameter for a file part. This should not be
     * necessary with {@link Resource Resource}
     * based parts that expose a filename but may be useful for
     * {@link Publisher} parts.
     *
     * @param filename the filename to set on the Content-Disposition
     */
    PartBuilder filename(String filename);

    /**
     * Add part header values.
     *
     * @param headerName the part header name
     * @param headerValues the part header value(s)
     * @return this builder
     * @see HttpHeaders#setOrRemove
     */
    PartBuilder header(String headerName, String @Nullable ... headerValues);

    /**
     * Manipulate the part headers through the given consumer.
     *
     * @param headersConsumer consumer to manipulate the part headers with
     * @return this builder
     */
    PartBuilder headers(Consumer<HttpHeaders> headersConsumer);
  }

  private static class DefaultPartBuilder implements PartBuilder {

    private final String name;

    protected @Nullable HttpHeaders headers;

    protected final @Nullable Object body;

    public DefaultPartBuilder(String name, @Nullable HttpHeaders headers, @Nullable Object body) {
      this.name = name;
      this.headers = headers;
      this.body = body;
    }

    @Override
    public PartBuilder contentType(MediaType contentType) {
      headers().setContentType(contentType);
      return this;
    }

    @Override
    public PartBuilder filename(String filename) {
      headers().setContentDispositionFormData(this.name, filename);
      return this;
    }

    @Override
    public PartBuilder header(String headerName, String @Nullable ... headerValues) {
      headers().setOrRemove(headerName, headerValues);
      return this;
    }

    @Override
    public PartBuilder headers(Consumer<HttpHeaders> headersConsumer) {
      headersConsumer.accept(headers());
      return this;
    }

    private HttpHeaders headers() {
      if (this.headers == null) {
        this.headers = HttpHeaders.forWritable();
      }
      return this.headers;
    }

    public HttpEntity<?> build() {
      return new HttpEntity<>(this.body, this.headers);
    }
  }

  private static class PublisherPartBuilder<S, P extends Publisher<S>> extends DefaultPartBuilder {

    private final ResolvableType resolvableType;

    public PublisherPartBuilder(String name, @Nullable HttpHeaders headers, P body, Class<S> elementClass) {
      super(name, headers, body);
      this.resolvableType = ResolvableType.forClass(elementClass);
    }

    public PublisherPartBuilder(String name, @Nullable HttpHeaders headers, P body, ParameterizedTypeReference<S> typeRef) {
      super(name, headers, body);
      this.resolvableType = ResolvableType.forType(typeRef);
    }

    public PublisherPartBuilder(String name, PublisherEntity<S, P> other) {
      super(name, other.getHeaders(), other.getBody());
      this.resolvableType = other.getResolvableType();
    }

    @Override
    @SuppressWarnings("unchecked")
    public HttpEntity<?> build() {
      P publisher = (P) this.body;
      Assert.state(publisher != null, "Publisher is required");
      return new PublisherEntity<>(this.headers, publisher, this.resolvableType);
    }
  }

  /**
   * Specialization of {@link HttpEntity} for use with a
   * {@link Publisher}-based body, for which we also need to keep track of
   * the element type.
   *
   * @param <T> the type contained in the publisher
   * @param <P> the publisher
   */
  static final class PublisherEntity<T, P extends Publisher<T>> extends HttpEntity<P>
          implements ResolvableTypeProvider {

    private final ResolvableType resolvableType;

    PublisherEntity(@Nullable HttpHeaders headers, P publisher, ResolvableType resolvableType) {
      super(publisher, headers);
      Assert.notNull(publisher, "'publisher' is required");
      Assert.notNull(resolvableType, "'resolvableType' is required");
      this.resolvableType = resolvableType;
    }

    /**
     * Return the element type for the {@code Publisher} body.
     */
    @Override
    public ResolvableType getResolvableType() {
      return this.resolvableType;
    }
  }

}
