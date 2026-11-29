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

package infra.test.context.support;

import org.junit.jupiter.api.Test;

import infra.test.context.MergedContextConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Unit tests for {@link GenericPropertiesContextLoader}.
 *
 * @author Sam Brannen
 * @since 4.0
 */
@SuppressWarnings("deprecation")
class GenericPropertiesContextLoaderTests {

  private static final String[] EMPTY_STRING_ARRAY = new String[0];

  @Test
  void detectsAndLoadsTheDefaultPropertiesResource() throws Exception {
    var loader = new GenericPropertiesContextLoader();
    String[] locations = loader.processLocations(getClass());
    assertThat(locations).singleElement().asString().endsWith("GenericPropertiesContextLoaderTests-context.properties");
    var config = new MergedContextConfiguration(getClass(), locations, new Class<?>[0], EMPTY_STRING_ARRAY, loader);

    try (var context = (infra.context.ConfigurableApplicationContext) loader.loadContext(config)) {
      assertThat(context.getBean("example", StringBuilder.class)).isEmpty();
    }
  }

  @Test
  void configMustNotContainAnnotatedClasses() throws Exception {
    GenericPropertiesContextLoader loader = new GenericPropertiesContextLoader();
    MergedContextConfiguration mergedConfig = new MergedContextConfiguration(getClass(), EMPTY_STRING_ARRAY,
            new Class<?>[] { getClass() }, EMPTY_STRING_ARRAY, loader);
    assertThatIllegalStateException()
            .isThrownBy(() -> loader.loadContext(mergedConfig))
            .withMessageContaining("does not support annotated classes");
  }

}
