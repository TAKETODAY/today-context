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

package infra.test.context.customizers;

import org.junit.jupiter.api.Test;

import infra.beans.factory.annotation.Autowired;
import infra.beans.factory.annotation.Qualifier;
import infra.test.context.ContextCustomizerFactories;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Sam Brannen
 * @since 1.0
 */
@ContextCustomizerFactories(factories = { BarContextCustomizerFactory.class, EnigmaContextCustomizerFactory.class },
        inheritFactories = false)
class OverriddenContextCustomizerRegistrationTests extends LocalContextCustomizerRegistrationTests {

  @Autowired
  @Qualifier("bar")
  String bar;

  @Autowired
  Integer enigma;

  @Override
  @Test
  void injectedBean() {
    // globally registered via infra.strategies
    assertThat(fruit).isEqualTo("apple, banana, cherry");

    // Overridden by this subclass (inheritFactories = false)
    assertThat(foo).isNull();

    // Local to this subclass
    assertThat(bar).isEqualTo("baz");
    assertThat(enigma).isEqualTo(42);
  }

}
