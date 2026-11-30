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

package infra.core.conversion;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.time.Instant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ConverterTests {

  private final Converter<Integer, Integer> moduloTwo = number -> number % 2;

  private final Converter<Integer, Integer> addOne = number -> number + 1;

  @Test
  void andThenWhenGivenANullConverterThenThrowsException() {
    assertThatIllegalArgumentException().isThrownBy(() -> this.moduloTwo.andThen(null));
  }

  @Test
  void andThenWhenGivenConverterThenComposesInOrder() {
    assertThat(this.moduloTwo.andThen(this.addOne).convert(13)).isEqualTo(2);
    assertThat(this.addOne.andThen(this.moduloTwo).convert(13)).isEqualTo(0);
  }

  @Test
  void andThenCanConvertfromDifferentSourceType() {
    Converter<String, Integer> length = String::length;
    assertThat(length.andThen(this.moduloTwo).convert("example")).isEqualTo(1);
    assertThat(length.andThen(this.addOne).convert("example")).isEqualTo(8);
    assertThat(length.<@Nullable Instant>andThen(source -> null).convert("example")).isNull();
    assertThat(length.andThen(source -> null).convert("example")).isNull();
  }

  @Test
  void andThenCanConvertToDifferentTargetType() {
    Converter<String, Integer> length = String::length;
    Converter<Integer, String> toString = Object::toString;
    assertThat(length.andThen(toString).convert("example")).isEqualTo("7");
    assertThat(toString.andThen(length).convert(1_000)).isEqualTo(4);
  }

}