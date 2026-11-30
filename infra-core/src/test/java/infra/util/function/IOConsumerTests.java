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

package infra.util.function;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class IOConsumerTests {

  @Test
  void acceptsInputAsAStandardConsumer() {
    var received = new ArrayList<String>();
    IOConsumer<String> consumer = received::add;

    List.of("first", "second").forEach(consumer);

    assertThat(received).containsExactly("first", "second");
  }

  @Test
  void wrapsCheckedFailuresWhenUsedAsAStandardConsumer() {
    var failure = new IOException("read failed");
    IOConsumer<String> consumer = value -> {
      throw failure;
    };

    assertThatExceptionOfType(UncheckedIOException.class).isThrownBy(() -> consumer.accept("data"))
            .withCause(failure);
  }

}
