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

package infra.core.test.tools;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class DynamicFileTests {

  @Test
  void preservesUtf8ContentAndComparesResourcesByPathAndContent() {
    DynamicFile file = ResourceFile.of("messages.txt", out -> out.append("你好"));
    DynamicFile copy = ResourceFile.of("messages.txt", "你好");
    assertThat(file.getPath()).isEqualTo("messages.txt");
    assertThat(file.getContent()).isEqualTo("你好");
    assertThat(file.getBytes()).containsExactly("你好".getBytes(StandardCharsets.UTF_8));
    assertThat(file.equals(file)).isTrue();
    assertThat(file).hasToString("messages.txt").isEqualTo(copy).hasSameHashCodeAs(copy)
            .isNotEqualTo(ResourceFile.of("messages.txt", "hello"))
            .isNotEqualTo(ResourceFile.of("other.txt", "你好"))
            .isNotEqualTo("messages.txt");
  }

  @Test
  void preservesTheCauseWhenContentCannotBeRead() {
    var failure = new IOException("content unavailable");

    assertThatIllegalStateException().isThrownBy(() -> ResourceFile.of("messages.txt", out -> {
      throw failure;
    })).withMessage("Unable to read content").withCause(failure);
  }

}
