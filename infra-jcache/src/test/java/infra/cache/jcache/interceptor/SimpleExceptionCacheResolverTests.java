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

package infra.cache.jcache.interceptor;

import org.junit.jupiter.api.Test;

import infra.cache.Cache;
import infra.cache.CacheManager;
import infra.cache.interceptor.BasicOperation;
import infra.cache.interceptor.CacheOperationInvocationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class SimpleExceptionCacheResolverTests {

  private final CacheManager manager = mock(CacheManager.class);

  private final SimpleExceptionCacheResolver resolver = new SimpleExceptionCacheResolver(manager);

  @Test
  void resolvesOnlyTheExceptionCache() {
    var operation = mock(CacheResultOperation.class);
    var cache = mock(Cache.class);
    given(operation.getExceptionCacheName()).willReturn("failures");
    given(manager.getCache("failures")).willReturn(cache);

    assertThat(resolver.resolveCaches(context(operation))).singleElement().isSameAs(cache);
  }

  @Test
  void skipsResolutionWhenNoExceptionCacheIsConfigured() {
    assertThat(resolver.resolveCaches(context(mock(CacheResultOperation.class)))).isEmpty();
    verifyNoInteractions(manager);
  }

  @Test
  void rejectsOperationsOtherThanCacheResult() {
    var context = context(mock(BasicOperation.class));

    assertThatIllegalStateException().isThrownBy(() -> resolver.resolveCaches(context))
            .withMessageContaining("Could not extract exception cache name");
    verifyNoInteractions(manager);
  }

  @SuppressWarnings("unchecked")
  private static CacheOperationInvocationContext<BasicOperation> context(BasicOperation operation) {
    CacheOperationInvocationContext<BasicOperation> context = mock(CacheOperationInvocationContext.class);
    given(context.getOperation()).willReturn(operation);
    return context;
  }

}
