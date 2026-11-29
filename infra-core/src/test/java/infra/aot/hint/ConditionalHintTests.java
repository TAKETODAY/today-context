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

package infra.aot.hint;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
class ConditionalHintTests {

  @Test
  void conditionMatchesWithNoReachableType() {
    ConditionalHint hint = () -> null;
    assertThat(hint.conditionMatches(getClass().getClassLoader())).isTrue();
  }

  @Test
  void conditionMatchesWithExistingReachableType() {
    TypeReference typeReference = TypeReference.of("java.lang.String");
    ConditionalHint hint = () -> typeReference;
    assertThat(hint.conditionMatches(getClass().getClassLoader())).isTrue();
  }

  @Test
  void conditionMatchesWithNonExistentReachableType() {
    TypeReference typeReference = TypeReference.of("com.example.NonExistentClass");
    ConditionalHint hint = () -> typeReference;
    assertThat(hint.conditionMatches(getClass().getClassLoader())).isFalse();
  }

  @Test
  void conditionMatchesWithCustomClass() {
    TypeReference typeReference = TypeReference.of("infra.aot.hint.ConditionalHint");
    ConditionalHint hint = () -> typeReference;
    assertThat(hint.conditionMatches(getClass().getClassLoader())).isTrue();
  }

}