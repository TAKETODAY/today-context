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

package infra.webmvc.test.config;

import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import infra.beans.factory.annotation.Autowired;
import infra.core.env.Environment;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for the {@link WebMvcTest#properties properties} attribute of
 * {@link WebMvcTest @WebMvcTest}.
 *
 * @author Artsiom Yudovin
 */
@WebMvcTest(properties = "infra.profiles.active=test")
class WebMvcTestPropertiesIntegrationTests {

  @Autowired
  private Environment environment;

  @Test
  void environmentWithNewProfile() {
    assertThat(this.environment.getActiveProfiles()).containsExactly("test");
  }

  @Nested
  class NestedTests {

    @Autowired
    private Environment innerEnvironment;

    @Test
    void propertiesFromEnclosingClassAffectNestedTests() {
      assertThat(WebMvcTestPropertiesIntegrationTests.this.environment.getActiveProfiles())
              .containsExactly("test");
      assertThat(this.innerEnvironment.getActiveProfiles()).containsExactly("test");
    }

  }

}
