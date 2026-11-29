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

package infra.cache.interceptor;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class CompositeCacheOperationSourceTests {

  private final CacheOperationSource first = mock(CacheOperationSource.class);

  private final CacheOperationSource second = mock(CacheOperationSource.class);

  private final CacheOperationSource third = mock(CacheOperationSource.class);

  private final CompositeCacheOperationSource composite = new CompositeCacheOperationSource(first, second, third);

  @Test
  void retainsSourceOrderAndRequiresAtLeastOneSource() {
    assertThat(composite.getCacheOperationSources()).containsExactly(first, second, third);
    assertThatIllegalArgumentException().isThrownBy(CompositeCacheOperationSource::new)
            .withMessage("CacheOperationSource array must not be empty");
  }

  @Test
  void candidateCheckStopsAtFirstMatch() {
    given(second.isCandidateClass(String.class)).willReturn(true);

    assertThat(composite.isCandidateClass(String.class)).isTrue();
    verifyNoInteractions(third);
    assertThat(composite.isCandidateClass(Integer.class)).isFalse();
  }

  @Test
  void presenceCheckStopsAtFirstMatch() throws Exception {
    Method method = String.class.getMethod("length");
    given(second.hasCacheOperations(method, String.class)).willReturn(true);

    assertThat(composite.hasCacheOperations(method, String.class)).isTrue();
    verifyNoInteractions(third);
    assertThat(composite.hasCacheOperations(method, null)).isFalse();
  }

  @Test
  void combinesOperationsInSourceOrderAndIgnoresAbsentResults() throws Exception {
    Method method = String.class.getMethod("length");
    CacheOperation cacheable = new CacheableOperation.Builder().build();
    CacheOperation eviction = new CacheEvictOperation.Builder().build();
    given(first.getCacheOperations(method, String.class)).willReturn(List.of(cacheable));
    given(second.getCacheOperations(method, String.class)).willReturn(null);
    given(third.getCacheOperations(method, String.class)).willReturn(List.of(eviction));
    given(first.getCacheOperations(method, null)).willReturn(null);
    given(second.getCacheOperations(method, null)).willReturn(null);
    given(third.getCacheOperations(method, null)).willReturn(null);

    assertThat(composite.getCacheOperations(method, String.class)).containsExactly(cacheable, eviction);
    assertThat(composite.getCacheOperations(method, null)).isNull();
  }

}
