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

package infra.http.client;

import java.io.IOException;
import java.io.InputStream;

import infra.http.DelegatingHttpMessage;
import infra.http.HttpStatusCode;
import infra.util.Assert;

/**
 * A {@link ClientHttpResponse} implementation that delegates all calls to an
 * underlying {@link ClientHttpResponse} instance.
 *
 * <p>Subclasses can override individual methods to customize response behavior.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class DelegatingClientHttpResponse extends DelegatingHttpMessage implements ClientHttpResponse {

  protected final ClientHttpResponse delegate;

  public DelegatingClientHttpResponse(ClientHttpResponse delegate) {
    super(delegate);
    Assert.notNull(delegate, "ClientHttpResponse delegate is required");
    this.delegate = delegate;
  }

  @Override
  public InputStream getBody() throws IOException {
    return delegate.getBody();
  }

  @Override
  public HttpStatusCode getStatusCode() {
    return delegate.getStatusCode();
  }

  @Override
  public int getRawStatusCode() {
    return delegate.getRawStatusCode();
  }

  @Override
  public String getStatusText() {
    return delegate.getStatusText();
  }

  @Override
  public void close() {
    delegate.close();
  }

  @Override
  public ClientHttpResponse delegate() {
    return delegate;
  }

}
