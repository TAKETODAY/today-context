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

import java.net.URI;

import infra.http.HttpHeaders;
import infra.http.HttpMethod;

/**
 * Exceptions that contain actual HTTP request data.
 *
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class WebClientRequestException extends WebClientException {

  private final HttpMethod method;

  private final URI uri;

  private final HttpHeaders headers;

  /**
   * Constructor for throwable.
   */
  public WebClientRequestException(Throwable ex, HttpMethod method, URI uri, HttpHeaders headers) {
    super(ex.getMessage(), ex);

    this.method = method;
    this.uri = uri;
    this.headers = HttpHeaders.copyOf(headers);
  }

  /**
   * Return the HTTP request method.
   */
  public HttpMethod getMethod() {
    return this.method;
  }

  /**
   * Return the request URI.
   */
  public URI getUri() {
    return this.uri;
  }

  /**
   * Return the HTTP request headers.
   */
  public HttpHeaders getHeaders() {
    return this.headers;
  }

}
