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

package infra.test.context.cache;

import org.junit.jupiter.api.Test;

import infra.logging.Logger;
import infra.logging.LoggerFactory;
import infra.test.context.MergedContextConfiguration;
import infra.test.context.cache.ContextCache.PauseMode;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

class ContextCacheDefaultsTests {

  @Test
  void defaultAccountingIsOptionalForCustomCaches() {
    var cache = mock(ContextCache.class, CALLS_REAL_METHODS);
    var key = mock(MergedContextConfiguration.class);

    cache.incrementFailureCount(key);
    cache.registerContextUsage(key, getClass());
    assertThat(cache.getFailureCount(key)).isZero();
    assertThat(cache.getContextUsageCount()).isZero();
    cache.unregisterContextUsage(key, getClass());
    assertThat(cache.getContextUsageCount()).isZero();
  }

  @Test
  void parsesPauseModesIgnoringCaseAndWhitespaceAndLogsUnknownModes() {
    assertThat(PauseMode.from("  on_context_switch ")).isEqualTo(PauseMode.ON_CONTEXT_SWITCH);
    assertThat(PauseMode.from("NeVeR")).isEqualTo(PauseMode.NEVER);
    assertThat(PauseMode.from(null)).isNull();

    var logger = mock(Logger.class);
    given(logger.isDebugEnabled()).willReturn(true);
    try (var factory = mockStatic(LoggerFactory.class)) {
      factory.when(() -> LoggerFactory.getLogger(PauseMode.class)).thenReturn(logger);
      assertThat(PauseMode.from("invalid")).isNull();
      then(logger).should().debug(eq("Failed to parse PauseMode from '{}': {}"), eq("invalid"), anyString());
    }
  }

}
