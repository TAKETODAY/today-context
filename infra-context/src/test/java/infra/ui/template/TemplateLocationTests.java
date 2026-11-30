/*
 * Copyright 2017 - 2026 the TODAY authors.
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

package infra.ui.template;

import org.junit.jupiter.api.Test;

import infra.core.io.DefaultResourceLoader;
import infra.core.io.PatternResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class TemplateLocationTests {

  private final PatternResourceLoader resourceLoader = PatternResourceLoader.fromResourceLoader(new DefaultResourceLoader());

  @Test
  void illegalArgument() {
    assertThatThrownBy(() -> new TemplateLocation(null)).isInstanceOf(IllegalArgumentException.class)
            .hasMessage("Path is required");
  }

  @Test
  void exists() {
    assertThat(new TemplateLocation("classpath:not-found").exists(resourceLoader)).isFalse();
    assertThat(new TemplateLocation("classpath:do_not_delete_me.txt").exists(resourceLoader)).isTrue();

    assertThat(new TemplateLocation("classpath*:not-found").exists(resourceLoader)).isFalse();
    assertThat(new TemplateLocation("classpath*:infra/lang/Version**").exists(resourceLoader)).isTrue();
  }

  @Test
  void toString_() {
    assertThat(new TemplateLocation("classpath:not-found").toString()).isEqualTo("classpath:not-found");
  }

}