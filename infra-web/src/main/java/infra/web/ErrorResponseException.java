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

package infra.web;

import org.jspecify.annotations.Nullable;

import java.net.URI;

import infra.core.NestedRuntimeException;
import infra.http.HttpHeaders;
import infra.http.HttpStatusCode;
import infra.http.ProblemDetail;

/**
 * {@link RuntimeException} that implements {@link ErrorResponse} to expose
 * an HTTP status, response headers, and a body formatted as an RFC 9457
 * {@link ProblemDetail}.
 *
 * <p>The exception can be used as is, or it can be extended as a more specific
 * exception that populates the {@link ProblemDetail#setType(URI) type} or
 * {@link ProblemDetail#setDetail(String) detail} fields, or potentially adds
 * other non-standard properties.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class ErrorResponseException extends NestedRuntimeException implements ErrorResponse {

  private final HttpStatusCode status;

  private final HttpHeaders headers = HttpHeaders.forWritable();

  private final ProblemDetail body;

  private final String messageDetailCode;

  private final Object @Nullable [] messageDetailArguments;

  /**
   * Constructor with an {@link HttpStatusCode} and an optional cause.
   */
  public ErrorResponseException(HttpStatusCode status, @Nullable Throwable cause) {
    this(status, ProblemDetail.forStatus(status), cause);
  }

  /**
   * Constructor with a given {@link ProblemDetail} instance, possibly a
   * subclass of {@code ProblemDetail} with extended fields.
   */
  public ErrorResponseException(HttpStatusCode status, ProblemDetail body, @Nullable Throwable cause) {
    this(status, body, cause, null, null);
  }

  /**
   * Constructor with a given {@link ProblemDetail}, and a
   * {@link infra.context.MessageSource} code and arguments to
   * resolve the detail message with.
   *
   */
  public ErrorResponseException(HttpStatusCode status, ProblemDetail body, @Nullable Throwable cause,
          @Nullable String messageDetailCode, Object @Nullable [] messageDetailArguments) {
    super(null, cause);
    this.status = status;
    this.body = body;
    if (messageDetailCode == null) {
      messageDetailCode = ErrorResponse.getDefaultDetailMessageCode(getClass(), null);
    }
    this.messageDetailCode = messageDetailCode;
    this.messageDetailArguments = messageDetailArguments;
  }

  @Override
  public HttpStatusCode getStatusCode() {
    return this.status;
  }

  @Override
  public HttpHeaders getHeaders() {
    return this.headers;
  }

  /**
   * Set the {@link ProblemDetail#setType(URI) type} field of the response body.
   *
   * @param type the problem type
   */
  public void setType(URI type) {
    this.body.setType(type);
  }

  /**
   * Set the {@link ProblemDetail#setTitle(String) title} field of the response body.
   *
   * @param title the problem title
   */
  public void setTitle(@Nullable String title) {
    this.body.setTitle(title);
  }

  /**
   * Set the {@link ProblemDetail#setDetail(String) detail} field of the response body.
   *
   * @param detail the problem detail
   */
  public void setDetail(@Nullable String detail) {
    this.body.setDetail(detail);
  }

  /**
   * Set the {@link ProblemDetail#setInstance(URI) instance} field of the response body.
   *
   * @param instance the problem instance
   */
  public void setInstance(@Nullable URI instance) {
    this.body.setInstance(instance);
  }

  /**
   * Return the body for the response. To customize the body content, use:
   * <ul>
   * <li>{@link #setType(URI)}
   * <li>{@link #setTitle(String)}
   * <li>{@link #setDetail(String)}
   * <li>{@link #setInstance(URI)}
   * </ul>
   * <p>By default, the status field of {@link ProblemDetail} is initialized
   * from the status provided to the constructor, which in turn may also
   * initialize the title field from the status reason phrase, if the status
   * is well-known. The instance field, if not set, is initialized from the
   * request path when a {@code ProblemDetail} is returned from an
   * {@code @ExceptionHandler} method.
   */
  @Override
  public final ProblemDetail getBody() {
    return this.body;
  }

  @Override
  public String getDetailMessageCode() {
    return this.messageDetailCode;
  }

  @Override
  public Object @Nullable [] getDetailMessageArguments() {
    return this.messageDetailArguments;
  }

  @Override
  public String getMessage() {
    return this.status + (!this.headers.isEmpty() ? ", headers=" + this.headers : "") + ", " + this.body;
  }

}
