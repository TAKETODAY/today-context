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

package infra.test.context.cache;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import infra.util.InfraStrategies;

import static infra.test.context.cache.ContextCache.DEFAULT_MAX_CONTEXT_CACHE_SIZE;
import static infra.test.context.cache.ContextCache.MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME;
import static infra.test.context.cache.ContextCacheUtils.retrieveMaxCacheSize;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.Mockito.mockStatic;

/**
 * Unit tests for {@link ContextCacheUtils}.
 *
 * @author Sam Brannen
 * @since 1.0
 */
class ContextCacheUtilsTests {

  @BeforeEach
  @AfterEach
  void clearProperties() {
    System.clearProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME);
    InfraStrategies.setProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME, null);
  }

  @Test
  void retrieveMaxCacheSizeFromDefault() {
    assertDefaultValue();
  }

  @Test
  void retrieveMaxCacheSizeFromBogusSystemProperty() {
    System.setProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME, "bogus");
    assertDefaultValue();
  }

  @Test
  void retrieveMaxCacheSizeFromBogusInfraProperty() {
    InfraStrategies.setProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME, "bogus");
    assertDefaultValue();
  }

  @Test
  void retrieveMaxCacheSizeFromDecimalInfraProperty() {
    InfraStrategies.setProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME, "3.14");
    assertDefaultValue();
  }

  @Test
  void retrieveMaxCacheSizeFromSystemProperty() {
    System.setProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME, "42");
    assertThat(retrieveMaxCacheSize()).isEqualTo(42);
  }

  @Test
  void retrieveMaxCacheSizeFromSystemPropertyContainingWhitespace() {
    System.setProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME, "42\t");
    assertThat(retrieveMaxCacheSize()).isEqualTo(42);
  }

  @Test
  void retrieveMaxCacheSizeFromInfraProperty() {
    InfraStrategies.setProperty(MAX_CONTEXT_CACHE_SIZE_PROPERTY_NAME, "99");
    assertThat(retrieveMaxCacheSize()).isEqualTo(99);
  }

  private static void assertDefaultValue() {
    assertThat(retrieveMaxCacheSize()).isEqualTo(DEFAULT_MAX_CONTEXT_CACHE_SIZE);
  }

  @Test
  void pauseModesAcceptNamesIgnoringCaseAndWhitespace() {
    try (var strategies = mockStatic(InfraStrategies.class)) {
      String key = ContextCache.CONTEXT_CACHE_PAUSE_PROPERTY_NAME;
      assertThat(ContextCacheUtils.retrievePauseMode()).isEqualTo(ContextCache.PauseMode.ON_CONTEXT_SWITCH);
      strategies.when(() -> InfraStrategies.getProperty(key)).thenReturn("  ");
      assertThat(ContextCacheUtils.retrievePauseMode()).isEqualTo(ContextCache.PauseMode.ON_CONTEXT_SWITCH);
      for (ContextCache.PauseMode mode : ContextCache.PauseMode.values()) {
        strategies.when(() -> InfraStrategies.getProperty(key))
                .thenReturn(" " + mode.name().toLowerCase(java.util.Locale.ROOT) + " ");
        assertThat(ContextCacheUtils.retrievePauseMode()).isEqualTo(mode);
      }
      strategies.when(() -> InfraStrategies.getProperty(key)).thenReturn("invalid-mode");
      assertThatIllegalArgumentException().isThrownBy(ContextCacheUtils::retrievePauseMode)
              .withMessageContaining("invalid-mode").withMessageContaining(key);
      assertThat(ContextCache.PauseMode.from(null)).isNull();
      assertThat(ContextCache.PauseMode.from("invalid-mode")).isNull();
    }
  }

}
