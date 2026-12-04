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

package infra.webmvc.test.config.mockmvc;

import org.junit.jupiter.api.Test;

import java.util.Locale;

import infra.webmvc.test.config.WebMvcTest;
import infra.beans.factory.annotation.Autowired;
import infra.context.ApplicationContext;
import infra.context.MessageSource;
import infra.test.context.TestPropertySource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link WebMvcTest @WebMvcTest} and {@link MessageSource}
 * auto-configuration.
 *
 * @author Andy Wilkinson
 */
@WebMvcTest
@TestPropertySource(properties = "messages.basename=web-test-messages")
class WebMvcTestMessageSourceIntegrationTests {

  @Autowired
  private ApplicationContext context;

  @Test
  void messageSourceHasBeenAutoConfigured() {
    assertThat(this.context.getMessage("a", null, Locale.ENGLISH)).isEqualTo("alpha");
  }

}
