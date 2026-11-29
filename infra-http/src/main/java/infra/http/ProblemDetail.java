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

import java.io.Serial;
import java.io.Serializable;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;

import infra.util.Assert;

/**
 * Representation for an RFC 9457 problem detail. Includes spec-defined
 * properties, and a {@link #getProperties() properties} map for additional,
 * non-standard properties.
 *
 * <p>For an extended response, an application can add to the
 * {@link #getProperties() properties} map. When using the Jackson library, the
 * {@code properties} map is expanded as top level JSON properties through the
 * {@link infra.http.support.ProblemDetailJacksonMixin}.
 *
 * <p>For an extended response, an application can also create a subclass with
 * additional properties. Subclasses can use the protected copy constructor to
 * re-create an existing {@code ProblemDetail} instance as the subclass, e.g.
 * from an {@code @ControllerAdvice} such as
 * {@link infra.web.handler.ResponseEntityExceptionHandler}.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see <a href="https://datatracker.ietf.org/doc/html/rfc9457">RFC 9457</a>
 * @see infra.web.ErrorResponse
 * @see infra.web.ErrorResponseException
 * @since 1.0
 */
public class ProblemDetail implements Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  private @Nullable URI type;

  private @Nullable String title;

  private int status;

  private @Nullable String detail;

  private @Nullable URI instance;

  private @Nullable Map<String, @Nullable Object> properties;

  /**
   * For deserialization.
   */
  protected ProblemDetail() {
  }

  /**
   * Protected constructor for subclasses.
   * <p>To create a {@link ProblemDetail} instance, use static factory methods,
   * {@link #forStatus(HttpStatusCode)} or {@link #forRawStatusCode(int)}.
   *
   * @param rawStatusCode the response status to use
   */
  protected ProblemDetail(int rawStatusCode) {
    this.status = rawStatusCode;
  }

  /**
   * Copy constructor that could be used from a subclass to re-create a
   * {@code ProblemDetail} in order to extend it with more fields.
   */
  protected ProblemDetail(ProblemDetail other) {
    this.type = other.type;
    this.title = other.title;
    this.status = other.status;
    this.detail = other.detail;
    this.instance = other.instance;
    this.properties = other.properties != null ? new LinkedHashMap<>(other.properties) : null;
  }

  /**
   * Variant of {@link #setType(URI)} for chained initialization.
   *
   * @param type the problem type
   * @return the same instance
   */
  public ProblemDetail withType(URI type) {
    setType(type);
    return this;
  }

  /**
   * Variant of {@link #setTitle(String)} for chained initialization.
   *
   * @param title the problem title
   * @return the same instance
   */
  public ProblemDetail withTitle(@Nullable String title) {
    setTitle(title);
    return this;
  }

  /**
   * Variant of {@link #setStatus(int)} for chained initialization.
   *
   * @param status the response status for the problem
   * @return the same instance
   */
  public ProblemDetail withStatus(HttpStatusCode status) {
    Assert.notNull(status, "HttpStatusCode is required");
    setStatus(status.value());
    return this;
  }

  /**
   * Variant of {@link #setStatus(int)} for chained initialization.
   *
   * @param status the response status value for the problem
   * @return the same instance
   */
  public ProblemDetail withRawStatusCode(int status) {
    setStatus(status);
    return this;
  }

  /**
   * Variant of {@link #setDetail(String)} for chained initialization.
   *
   * @param detail the problem detail
   * @return the same instance
   */
  public ProblemDetail withDetail(@Nullable String detail) {
    setDetail(detail);
    return this;
  }

  /**
   * Variant of {@link #setInstance(URI)} for chained initialization.
   *
   * @param instance the problem instance URI
   * @return the same instance
   */
  public ProblemDetail withInstance(@Nullable URI instance) {
    setInstance(instance);
    return this;
  }

  // Setters for deserialization

  /**
   * Setter for the {@link #getType() problem type}.
   * <p>By default, this is not set. According to the spec, when not present,
   * the type is assumed to be "about:blank"
   *
   * @param type the problem type
   */
  public void setType(@Nullable URI type) {
    this.type = type;
  }

  /**
   * Setter for the {@link #getTitle() problem title}.
   * <p>By default, if not explicitly set and the status is well-known, this
   * is sourced from the {@link HttpStatus#getReasonPhrase()}.
   *
   * @param title the problem title
   * @see #withTitle(String)
   */
  public void setTitle(@Nullable String title) {
    this.title = title;
  }

  /**
   * Setter for the {@link #getStatus() problem status}.
   *
   * @param status the problem status
   * @see #withStatus(HttpStatusCode)
   * @see #withRawStatusCode(int)
   */
  public void setStatus(int status) {
    this.status = status;
  }

  /**
   * Setter for the {@link #getStatus() problem status}.
   *
   * @param code the problem status
   */
  public void setStatus(HttpStatusCode code) {
    this.status = code.value();
  }

  /**
   * Setter for the {@link #getDetail() problem detail}.
   * <p>By default, this is not set.
   *
   * @param detail the problem detail
   * @see #withDetail(String)
   */
  public void setDetail(@Nullable String detail) {
    this.detail = detail;
  }

  /**
   * Setter for the {@link #getInstance() problem instance}.
   * <p>By default, when {@code ProblemDetail} is returned from an
   * {@code @ExceptionHandler} method, this is initialized to the request path.
   *
   * @param instance the problem instance
   * @see #withInstance(URI)
   */
  public void setInstance(@Nullable URI instance) {
    this.instance = instance;
  }

  /**
   * Set a "dynamic" property to be added to a generic {@link #getProperties()
   * properties map}.
   * <p>When Jackson JSON is present on the classpath, any properties set here
   * are rendered as top level key-value pairs in the output JSON. Otherwise,
   * they are rendered as a {@code "properties"} sub-map.
   *
   * @param name the property name
   * @param value the property value
   * @see infra.http.support.ProblemDetailJacksonMixin
   */
  public void setProperty(String name, @Nullable Object value) {
    if (properties == null) {
      this.properties = new LinkedHashMap<>();
    }
    properties.put(name, value);
  }

  /**
   * Return the value of the "dynamic" property with the given name.
   *
   * @param name the property name
   * @return the property value, or {@code null} if not present
   * @see #setProperty(String, Object)
   */
  public @Nullable Object getProperty(String name) {
    Assert.notNull(name, "Name is required");
    return this.properties != null ? this.properties.get(name) : null;
  }

  /**
   * Setter for the {@link #getProperties() properties map}.
   * <p>By default, this is not set.
   * <p>When Jackson JSON is present on the classpath, any properties set here
   * are rendered as top level key-value pairs in the output JSON. Otherwise,
   * they are rendered as a {@code "properties"} sub-map.
   *
   * @param properties the properties map
   */
  public void setProperties(@Nullable Map<String, @Nullable Object> properties) {
    this.properties = properties;
  }

  // Getters

  /**
   * Return the configured {@link #setType(URI) problem type}.
   */
  public @Nullable URI getType() {
    return this.type;
  }

  /**
   * Return the configured {@link #setTitle(String) problem title}.
   */
  public @Nullable String getTitle() {
    if (this.title == null) {
      HttpStatus httpStatus = HttpStatus.resolve(this.status);
      if (httpStatus != null) {
        return httpStatus.getReasonPhrase();
      }
    }
    return this.title;
  }

  /**
   * Return the status associated with the problem, provided either to the
   * constructor or configured via {@link #setStatus(int)}.
   */
  public int getStatus() {
    return this.status;
  }

  /**
   * Return the configured {@link #setDetail(String) problem detail}.
   */
  public @Nullable String getDetail() {
    return this.detail;
  }

  /**
   * Return the configured {@link #setInstance(URI) problem instance}.
   */
  public @Nullable URI getInstance() {
    return this.instance;
  }

  /**
   * Return a generic map of properties that are not known ahead of time,
   * possibly {@code null} if no properties have been added. To add a property,
   * use {@link #setProperty(String, Object)}.
   * <p>When Jackson JSON is present on the classpath, the content of this map
   * is unwrapped and rendered as top level key-value pairs in the output JSON.
   * Otherwise, they are rendered as a {@code "properties"} sub-map.
   *
   * @see infra.http.support.ProblemDetailJacksonMixin
   */
  public @Nullable Map<String, @Nullable Object> getProperties() {
    return this.properties;
  }

  @Override
  public boolean equals(@Nullable Object other) {
    if (this == other) {
      return true;
    }
    if (other instanceof ProblemDetail otherDetail) {
      return status == otherDetail.status
              && Objects.equals(type, otherDetail.type)
              && Objects.equals(getTitle(), otherDetail.getTitle())
              && Objects.equals(detail, otherDetail.detail)
              && Objects.equals(instance, otherDetail.instance)
              && Objects.equals(properties, otherDetail.properties);
    }
    return false;
  }

  @Override
  public int hashCode() {
    return Objects.hash(this.type, getTitle(), this.status, this.detail,
            this.instance, this.properties);
  }

  @Override
  public String toString() {
    return "%s[%s]".formatted(getClass().getSimpleName(), initToStringContent());
  }

  /**
   * Return a String representation of the {@code ProblemDetail} fields.
   * Subclasses can override this to append additional fields.
   */
  protected String initToStringContent() {
    return "type='%s', title='%s', status=%d, detail='%s', instance='%s', properties='%s'"
            .formatted(getType(), getTitle(), getStatus(), getDetail(), getInstance(), getProperties());
  }

  // Static factory methods

  /**
   * Create a {@code ProblemDetail} instance with the given status code.
   */
  public static ProblemDetail forStatus(HttpStatusCode status) {
    Assert.notNull(status, "HttpStatusCode is required");
    return forRawStatusCode(status.value());
  }

  /**
   * Create a {@code ProblemDetail} instance with the given status value.
   */
  public static ProblemDetail forRawStatusCode(int status) {
    return new ProblemDetail(status);
  }

  /**
   * Create a {@code ProblemDetail} instance with the given status and detail.
   */
  public static ProblemDetail forStatusAndDetail(HttpStatusCode status, @Nullable String detail) {
    return forStatus(status).withDetail(detail);
  }

}
