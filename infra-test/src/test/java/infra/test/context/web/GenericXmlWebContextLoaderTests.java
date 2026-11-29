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

package infra.test.context.web;

import org.junit.jupiter.api.Test;

import infra.test.context.MergedContextConfiguration;

import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Unit tests for {@link GenericXmlWebContextLoader}.
 *
 * @author Sam Brannen
 * @since 1.0
 */
class GenericXmlWebContextLoaderTests {

  private static final String[] EMPTY_STRING_ARRAY = new String[0];

  @Test
  void configMustNotContainAnnotatedClasses() throws Exception {
    GenericXmlWebContextLoader loader = new GenericXmlWebContextLoader();
    WebMergedContextConfiguration mergedConfig = new WebMergedContextConfiguration(new MergedContextConfiguration(getClass(), EMPTY_STRING_ARRAY,
            new Class<?>[] { getClass() }, null, EMPTY_STRING_ARRAY, EMPTY_STRING_ARRAY, EMPTY_STRING_ARRAY,
            loader, null, null));
    assertThatIllegalStateException()
            .isThrownBy(() -> loader.loadContext(mergedConfig))
            .withMessageContaining("does not support annotated classes");
  }

}
