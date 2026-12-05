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

package infra.http.codec.support;

import org.jspecify.annotations.Nullable;

import java.util.function.UnaryOperator;

import infra.http.codec.HttpMessageWriter;
import infra.http.codec.ServerCodecConfigurer;

/**
 * Default implementation of {@link ServerCodecConfigurer}.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class DefaultServerCodecConfigurer extends BaseCodecConfigurer implements ServerCodecConfigurer {

  public DefaultServerCodecConfigurer() {
    this((UnaryOperator<HttpMessageWriter<?>>) null);
  }

  /**
   * Create a configurer with substitutions for the built-in typed writers.
   * The operator is applied to the selected defaults before codec configuration
   * whenever the defaults are initialized.
   *
   * @param defaultTypedWriterMapper returns the given writer or a new writer to use in its place
   */
  public DefaultServerCodecConfigurer(@Nullable UnaryOperator<HttpMessageWriter<?>> defaultTypedWriterMapper) {
    super(new ServerDefaultCodecsImpl(defaultTypedWriterMapper));
  }

  private DefaultServerCodecConfigurer(BaseCodecConfigurer other) {
    super(other);
  }

  @Override
  public ServerDefaultCodecs defaultCodecs() {
    return (ServerDefaultCodecs) super.defaultCodecs();
  }

  @Override
  public DefaultServerCodecConfigurer clone() {
    return new DefaultServerCodecConfigurer(this);
  }

  @Override
  protected BaseDefaultCodecs cloneDefaultCodecs() {
    return new ServerDefaultCodecsImpl((ServerDefaultCodecsImpl) defaultCodecs());
  }
}
