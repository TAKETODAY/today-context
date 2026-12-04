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

package infra.test.mock.http;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.Charset;

import infra.core.DefaultAttributeAccessor;
import infra.http.HttpHeaders;
import infra.http.HttpOutputMessage;
import infra.lang.Constant;
import infra.util.StreamUtils;

/**
 * Mock implementation of {@link HttpOutputMessage}.
 *
 * @author Rossen Stoyanchev
 * @since 1.0
 */
public class MockHttpOutputMessage extends DefaultAttributeAccessor implements HttpOutputMessage {

  private final HttpHeaders headers = HttpHeaders.forWritable();

  private final ByteArrayOutputStream body = new ByteArrayOutputStream(1024);

  /**
   * Return the headers.
   */
  @Override
  public HttpHeaders getHeaders() {
    return this.headers;
  }

  /**
   * Return the body content.
   */
  @Override
  public OutputStream getBody() throws IOException {
    return this.body;
  }

  /**
   * Return body content as a byte array.
   */
  public byte[] getBodyAsBytes() {
    return this.body.toByteArray();
  }

  /**
   * Return the body content interpreted as a UTF-8 string.
   */
  public String getBodyAsString() {
    return getBodyAsString(Constant.DEFAULT_CHARSET);
  }

  /**
   * Return the body content as a string.
   *
   * @param charset the charset to use to turn the body content to a String
   */
  public String getBodyAsString(Charset charset) {
    return StreamUtils.copyToString(this.body, charset);
  }

}
