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

package infra.test.context.aot;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import infra.aot.AotDetector;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mockStatic;

class DefaultAotTestAttributesTests {

  @Test
  void permitsRemovingAnAttributeButRejectsOverwritingIt() {
    var attributes = new DefaultAotTestAttributes(new HashMap<>());
    assertThat(attributes.getString("mode")).isNull();

    attributes.setAttribute("mode", "initial");
    assertThatIllegalArgumentException().isThrownBy(() -> attributes.setAttribute("mode", "replacement"))
            .withMessageContaining("Name 'mode' is already in use");
    assertThat(attributes.getString("mode")).isEqualTo("initial");

    attributes.removeAttribute("mode");
    assertThat(attributes.getString("mode")).isNull();
    attributes.setAttribute("mode", "replacement");
    assertThat(attributes.getString("mode")).isEqualTo("replacement");
  }

  @Test
  void keepsGeneratedAttributesReadOnlyAtRuntime() {
    var attributes = new DefaultAotTestAttributes(Map.of("mode", "generated"));
    try (var detector = mockStatic(AotDetector.class)) {
      detector.when(AotDetector::useGeneratedArtifacts).thenReturn(true);

      assertThatThrownBy(() -> attributes.setAttribute("other", "value"))
              .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("AOT run-time execution");
      assertThatThrownBy(() -> attributes.removeAttribute("mode"))
              .isInstanceOf(UnsupportedOperationException.class).hasMessageContaining("AOT run-time execution");
      assertThat(attributes.getString("mode")).isEqualTo("generated");
    }
  }

}
