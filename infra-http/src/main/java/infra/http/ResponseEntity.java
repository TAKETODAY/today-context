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

package infra.http;

import org.jspecify.annotations.Nullable;

import java.net.URI;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.Arrays;
import java.util.LinkedHashSet;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

import infra.util.Assert;
import infra.util.DataSize;

/**
 * Extension of {@link HttpEntity} that adds a {@link HttpStatusCode} status code.
 * Used in {@code RestTemplate} as well {@code @Controller} methods.
 *
 * <p>Can also be used in Web MVC, as the return value from a @Controller method:
 * <pre>{@code
 * @RequestMapping("/handle")
 * public ResponseEntity<String> handle() {
 *   URI location = ...;
 *   HttpHeaders responseHeaders = HttpHeaders.create();
 *   responseHeaders.setLocation(location);
 *   responseHeaders.set("MyResponseHeader", "MyValue");
 *   return new ResponseEntity<>("Hello World", responseHeaders, HttpStatus.CREATED);
 * }
 * }</pre>
 *
 * Or, by using a builder accessible via static methods:
 * <pre>{@code
 * @RequestMapping("/handle")
 * public ResponseEntity<String> handle() {
 *   URI location = ...;
 *   return ResponseEntity.created(location)
 *              .header("MyResponseHeader", "MyValue")
 *              .body("Hello World");
 * }
 * }</pre>
 *
 * @param <T> the body type
 * @author Arjen Poutsma
 * @author Brian Clozel
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see #getStatusCode()
 * @since 1.0
 */
public class ResponseEntity<T extends @Nullable Object> extends HttpEntity<T> {

  private final Object status;

  /**
   * Create a new {@code ResponseEntity} with the given status code, and no body nor headers.
   *
   * @param status the status code
   */
  public ResponseEntity(HttpStatusCode status) {
    this(null, null, status);
  }

  /**
   * Create a new {@code ResponseEntity} with the given body and status code, and no headers.
   *
   * @param body the entity body
   * @param status the status code
   */
  public ResponseEntity(@Nullable T body, HttpStatusCode status) {
    this(body, null, status);
  }

  /**
   * Create a new {@code HttpEntity} with the given headers and status code, and no body.
   *
   * @param headers the entity headers
   * @param status the status code
   */
  public ResponseEntity(@Nullable HttpHeaders headers, HttpStatusCode status) {
    this(null, headers, status);
  }

  /**
   * Create a new {@code HttpEntity} with the given body, headers, and status code.
   *
   * @param body the entity body
   * @param headers the entity headers
   * @param status the status code
   */
  public ResponseEntity(@Nullable T body, @Nullable HttpHeaders headers, HttpStatusCode status) {
    super(body, headers);
    Assert.notNull(status, "HttpStatusCode is required");
    this.status = status;
  }

  /**
   * Create a {@code ResponseEntity} with a body, headers, and a raw status code.
   *
   * @param body the entity body
   * @param headers the entity headers
   * @param rawStatus the status code value
   */
  public ResponseEntity(@Nullable T body, @Nullable HttpHeaders headers, int rawStatus) {
    this(body, headers, (Object) rawStatus);
  }

  /**
   * Create a new {@code HttpEntity} with the given body, headers, and status code.
   * Just used behind the nested builder API.
   *
   * @param body the entity body
   * @param headers the entity headers
   * @param status the status code (as {@code HttpStatusCode} or as {@code Integer} value)
   */
  private ResponseEntity(@Nullable T body, @Nullable HttpHeaders headers, Object status) {
    super(body, headers);
    Assert.notNull(status, "HttpStatusCode is required");
    this.status = status;
  }

  /**
   * Return the HTTP status code of the response.
   *
   * @return the HTTP status as an HttpStatusCode enum entry
   */
  public HttpStatusCode getStatusCode() {
    if (this.status instanceof HttpStatusCode) {
      return (HttpStatusCode) this.status;
    }
    else {
      return HttpStatusCode.valueOf((Integer) this.status);
    }
  }

  /**
   * Return the HTTP status code of the response.
   *
   * @return the HTTP status as an int value
   */
  public int getStatusCodeValue() {
    if (this.status instanceof HttpStatusCode) {
      return ((HttpStatusCode) this.status).value();
    }
    else {
      return (Integer) this.status;
    }
  }

  @Override
  public boolean equals(@Nullable Object other) {
    if (this == other) {
      return true;
    }
    if (!super.equals(other)) {
      return false;
    }
    ResponseEntity<?> otherEntity = (ResponseEntity<?>) other;
    return Objects.equals(this.status, otherEntity.status);
  }

  @Override
  public int hashCode() {
    return (29 * super.hashCode() + Objects.hashCode(this.status));
  }

  @Override
  public String toString() {
    StringBuilder builder = new StringBuilder("<");
    builder.append(status);
    if (status instanceof HttpStatus s) {
      builder.append(' ');
      builder.append(s.getReasonPhrase());
    }
    builder.append(',');
    T body = getBody();
    if (body != null) {
      builder.append(body);
      builder.append(',');
    }
    builder.append(toString(getHeaders()));
    builder.append('>');
    return builder.toString();
  }

  // Static builder methods

  /**
   * Create a builder with the given status.
   *
   * @param status the response status
   * @return the created builder
   */
  public static BodyBuilder status(HttpStatusCode status) {
    Assert.notNull(status, "HttpStatusCode is required");
    return new DefaultBuilder(status);
  }

  /**
   * Create a builder with the given status.
   *
   * @param status the response status
   * @return the created builder
   */
  public static BodyBuilder status(int status) {
    return new DefaultBuilder(status);
  }

  /**
   * Create a builder with the status set to {@linkplain HttpStatus#OK OK}.
   *
   * @return the created builder
   */
  public static BodyBuilder ok() {
    return status(HttpStatus.OK);
  }

  /**
   * A shortcut for creating a {@code ResponseEntity} with the given body and
   * the status set to {@linkplain HttpStatus#OK OK}.
   *
   * @return the created {@code ResponseEntity}
   */
  public static <T extends @Nullable Object> ResponseEntity<T> ok(T body) {
    return ok().body(body);
  }

  /**
   * A shortcut for creating a {@code ResponseEntity} with the given body
   * and the {@linkplain HttpStatus#OK OK} status, or an empty body and a
   * {@linkplain HttpStatus#NOT_FOUND NOT FOUND} status in case of an
   * {@linkplain Optional#empty()} parameter.
   *
   * @return the created {@code ResponseEntity}
   */
  public static <T extends @Nullable Object> ResponseEntity<T> of(Optional<T> body) {
    Assert.notNull(body, "Body is required");
    return body.map(ResponseEntity::ok)
            .orElseGet(() -> notFound().build());
  }

  /**
   * Create a new {@link HeadersBuilder} with its status set to
   * {@link ProblemDetail#getStatus()} and its body is set to
   * {@link ProblemDetail}.
   * <p><strong>Note:</strong> If there are no headers to add, there is usually
   * no need to create a {@link ResponseEntity} since {@code ProblemDetail}
   * is also supported as a return value from controller methods.
   *
   * @param body the problem detail to use
   * @return the created builder
   */
  public static HeadersBuilder<?> of(ProblemDetail body) {
    return new DefaultBuilder(body.getStatus()) {

      @SuppressWarnings("unchecked")
      @Override
      public <T> ResponseEntity<T> build() {
        return (ResponseEntity<T>) body(body);
      }
    };
  }

  /**
   * Create a new builder with a {@linkplain HttpStatus#CREATED CREATED} status
   * and a location header set to the given URI.
   *
   * @param location the location URI
   * @return the created builder
   */
  public static BodyBuilder created(URI location) {
    return status(HttpStatus.CREATED).location(location);
  }

  /**
   * Create a builder with an {@linkplain HttpStatus#ACCEPTED ACCEPTED} status.
   *
   * @return the created builder
   */
  public static BodyBuilder accepted() {
    return status(HttpStatus.ACCEPTED);
  }

  /**
   * Create a builder with a {@linkplain HttpStatus#NO_CONTENT NO_CONTENT} status.
   *
   * @return the created builder
   */
  public static HeadersBuilder<?> noContent() {
    return status(HttpStatus.NO_CONTENT);
  }

  /**
   * Create a builder with a {@linkplain HttpStatus#BAD_REQUEST BAD_REQUEST} status.
   *
   * @return the created builder
   */
  public static BodyBuilder badRequest() {
    return status(HttpStatus.BAD_REQUEST);
  }

  /**
   * Create a builder with a {@linkplain HttpStatus#NOT_FOUND NOT_FOUND} status.
   *
   * @return the created builder
   */
  public static BodyBuilder notFound() {
    return status(HttpStatus.NOT_FOUND);
  }

  /**
   * Create a builder with an
   * {@linkplain HttpStatus#UNPROCESSABLE_ENTITY UNPROCESSABLE_ENTITY} status.
   *
   * @return the created builder
   */
  public static BodyBuilder unprocessableEntity() {
    return status(HttpStatus.UNPROCESSABLE_ENTITY);
  }

  /**
   * Defines a builder that adds headers to the response entity.
   *
   * @param <B> the builder subclass
   */
  public interface HeadersBuilder<B extends HeadersBuilder<B>> {

    /**
     * Add the given, single header value under the given name.
     *
     * @param headerName the header name
     * @param headerValues the header value(s)
     * @return this builder
     * @see HttpHeaders#setOrRemove(String, String[])
     */
    B header(String headerName, String @Nullable ... headerValues);

    /**
     * Copy the given headers into the entity's headers map.
     *
     * @param headers the existing HttpHeaders to copy from
     * @return this builder
     * @see HttpHeaders#add(String, String)
     */
    B headers(@Nullable HttpHeaders headers);

    /**
     * Manipulate this entity's headers with the given consumer. The
     * headers provided to the consumer are "live", so that the consumer can be used to
     * {@linkplain HttpHeaders#setOrRemove(String, String) overwrite} existing header values,
     * {@linkplain HttpHeaders#remove(String) remove} values, or use any of the other
     * {@link HttpHeaders} methods.
     *
     * @param headersConsumer a function that consumes the {@code HttpHeaders}
     * @return this builder
     */
    B headers(Consumer<HttpHeaders> headersConsumer);

    /**
     * Set the set of allowed {@link HttpMethod HTTP methods}, as specified
     * by the {@code Allow} header.
     *
     * @param allowedMethods the allowed methods
     * @return this builder
     * @see HttpHeaders#setAllow(java.util.Collection)
     */
    B allow(HttpMethod... allowedMethods);

    /**
     * Set the entity tag of the body, as specified by the {@code ETag} header.
     *
     * @param etag the new entity tag
     * @return this builder
     * @see HttpHeaders#setETag(String)
     */
    B eTag(@Nullable String etag);

    /**
     * Set the time the resource was last changed, as specified by the
     * {@code Last-Modified} header.
     *
     * @param lastModified the last modified date
     * @return this builder
     * @see HttpHeaders#setLastModified(ZonedDateTime)
     */
    B lastModified(ZonedDateTime lastModified);

    /**
     * Set the time the resource was last changed, as specified by the
     * {@code Last-Modified} header.
     *
     * @param lastModified the last modified date
     * @return this builder
     * @see HttpHeaders#setLastModified(Instant)
     */
    B lastModified(Instant lastModified);

    /**
     * Set the time the resource was last changed, as specified by the
     * {@code Last-Modified} header.
     * <p>The date should be specified as the number of milliseconds since
     * January 1, 1970 GMT.
     *
     * @param lastModified the last modified date
     * @return this builder
     * @see HttpHeaders#setLastModified(long)
     */
    B lastModified(long lastModified);

    /**
     * Set the location of a resource, as specified by the {@code Location} header.
     *
     * @param location the location
     * @return this builder
     * @see HttpHeaders#setLocation(URI)
     */
    B location(URI location);

    /**
     * Set the caching directives for the resource, as specified by the HTTP 1.1
     * {@code Cache-Control} header.
     * <p>A {@code CacheControl} instance can be built like
     * {@code CacheControl.maxAge(3600).cachePublic().noTransform()}.
     *
     * @param cacheControl a builder for cache-related HTTP response headers
     * @return this builder
     * @see <a href="https://tools.ietf.org/html/rfc7234#section-5.2">RFC-7234 Section 5.2</a>
     */
    B cacheControl(CacheControl cacheControl);

    /**
     * Configure one or more request header names (e.g. "Accept-Language") to
     * add to the "Vary" response header to inform clients that the response is
     * subject to content negotiation and variances based on the value of the
     * given request headers. The configured request header names are added only
     * if not already present in the response "Vary" header.
     *
     * @param requestHeaders request header names
     */
    B varyBy(String... requestHeaders);

    /**
     * Build the response entity with no body.
     *
     * @return the response entity
     * @see BodyBuilder#body(Object)
     */
    <T> ResponseEntity<T> build();
  }

  /**
   * Defines a builder that adds a body to the response entity.
   */
  public interface BodyBuilder extends HeadersBuilder<BodyBuilder> {

    /**
     * Set the length of the body in bytes, as specified by the
     * {@code Content-Length} header.
     *
     * @param contentLength the content length
     * @return this builder
     * @see HttpHeaders#setContentLength(long)
     */
    BodyBuilder contentLength(long contentLength);

    /**
     * Set the length of the body in bytes, as specified by the
     * {@code Content-Length} header.
     *
     * @param contentLength the content length
     * @return this builder
     * @see HttpHeaders#setContentLength(long)
     */
    BodyBuilder contentLength(DataSize contentLength);

    /**
     * Set the {@linkplain MediaType media type} of the body, as specified by the
     * {@code Content-Type} header.
     *
     * @param contentType the content type
     * @return this builder
     * @see HttpHeaders#setContentType(MediaType)
     */
    BodyBuilder contentType(@Nullable MediaType contentType);

    /**
     * Set the {@linkplain MediaType media type} of the body, as specified by the
     * {@code Content-Type} header.
     *
     * @param contentType the content type
     * @return this builder
     * @see HttpHeaders#setContentType(MediaType)
     */
    BodyBuilder contentType(@Nullable String contentType);

    /**
     * Set the body of the response entity and returns it.
     *
     * @param <T> the type of the body
     * @param body the body of the response entity
     * @return the built response entity
     */
    <T> ResponseEntity<T> body(@Nullable T body);
  }

  private static class DefaultBuilder implements BodyBuilder {

    private final Object statusCode;

    @Nullable
    private HttpHeaders headers;

    public DefaultBuilder(Object statusCode) {
      this.statusCode = statusCode;
    }

    @Override
    public BodyBuilder header(String headerName, String @Nullable ... headerValues) {
      headers().setOrRemove(headerName, headerValues);
      return this;
    }

    @Override
    public BodyBuilder headers(@Nullable HttpHeaders headers) {
      if (HttpHeaders.isNotEmpty(headers)) {
        headers().setAll(headers);
      }
      return this;
    }

    @Override
    public BodyBuilder headers(Consumer<HttpHeaders> headersConsumer) {
      headersConsumer.accept(headers());
      return this;
    }

    @Override
    public BodyBuilder allow(HttpMethod... allowedMethods) {
      headers().setAllow(new LinkedHashSet<>(Arrays.asList(allowedMethods)));
      return this;
    }

    @Override
    public BodyBuilder contentLength(long contentLength) {
      headers().setContentLength(contentLength);
      return this;
    }

    @Override
    public BodyBuilder contentLength(DataSize contentLength) {
      headers().setContentLength(contentLength.toBytes());
      return this;
    }

    @Override
    public BodyBuilder contentType(@Nullable MediaType contentType) {
      headers().setContentType(contentType);
      return this;
    }

    @Override
    public BodyBuilder contentType(@Nullable String contentType) {
      headers().setContentType(contentType);
      return this;
    }

    @Override
    public BodyBuilder eTag(@Nullable String etag) {
      headers().setETag(etag);
      return this;
    }

    @Override
    public BodyBuilder lastModified(ZonedDateTime date) {
      headers().setLastModified(date);
      return this;
    }

    @Override
    public BodyBuilder lastModified(Instant date) {
      headers().setLastModified(date);
      return this;
    }

    @Override
    public BodyBuilder lastModified(long date) {
      headers().setLastModified(date);
      return this;
    }

    @Override
    public BodyBuilder location(URI location) {
      headers().setLocation(location);
      return this;
    }

    @Override
    public BodyBuilder cacheControl(CacheControl cacheControl) {
      headers().setCacheControl(cacheControl);
      return this;
    }

    @Override
    public BodyBuilder varyBy(String... requestHeaders) {
      headers().setVary(Arrays.asList(requestHeaders));
      return this;
    }

    private HttpHeaders headers() {
      HttpHeaders headers = this.headers;
      if (headers == null) {
        headers = HttpHeaders.forWritable();
        this.headers = headers;
      }
      return headers;
    }

    @Override
    public <T extends @Nullable Object> ResponseEntity<T> build() {
      return body(null);
    }

    @Override
    public <T extends @Nullable Object> ResponseEntity<T> body(T body) {
      return new ResponseEntity<>(body, this.headers, this.statusCode);
    }
  }

}

