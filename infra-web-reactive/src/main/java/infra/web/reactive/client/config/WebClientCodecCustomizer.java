/*
 * Copyright 2012-present the original author or authors.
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

package infra.web.reactive.client.config;

import java.util.List;

import infra.http.codec.CodecCustomizer;
import infra.web.reactive.client.WebClient;
import infra.web.reactive.client.WebClientCustomizer;

/**
 * {@link WebClientCustomizer} that configures codecs for the HTTP client.
 *
 * @author Brian Clozel
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class WebClientCodecCustomizer implements WebClientCustomizer {

  private final List<CodecCustomizer> codecCustomizers;

  public WebClientCodecCustomizer(List<CodecCustomizer> codecCustomizers) {
    this.codecCustomizers = codecCustomizers;
  }

  @Override
  public void customize(WebClient.Builder webClientBuilder) {
    webClientBuilder
            .codecs((codecs) -> this.codecCustomizers.forEach((customizer) -> customizer.customize(codecs)));
  }

}
