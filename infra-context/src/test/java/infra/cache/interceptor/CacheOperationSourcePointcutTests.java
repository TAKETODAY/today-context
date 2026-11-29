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

import infra.cache.CacheManager;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class CacheOperationSourcePointcutTests {

  @Test
  void filtersClassesAndMethodsUsingTheOperationSource() throws Exception {
    var pointcut = new CacheOperationSourcePointcut();
    var method = Runnable.class.getMethod("run");
    var filter = pointcut.getClassFilter();
    assertThat(filter.matches(Runnable.class)).isTrue();
    assertThat(pointcut.matches(method, Runnable.class)).isTrue();

    var source = mock(CacheOperationSource.class);
    pointcut.setCacheOperationSource(source);
    assertThat(filter.matches(CacheManager.class)).isFalse();
    then(source).shouldHaveNoInteractions();

    given(source.isCandidateClass(Runnable.class)).willReturn(true);
    given(source.hasCacheOperations(method, Runnable.class)).willReturn(true);
    assertThat(filter.matches(Runnable.class)).isTrue();
    assertThat(filter.matches(String.class)).isFalse();
    assertThat(pointcut.matches(method, Runnable.class)).isTrue();
    assertThat(pointcut.matches(method, Thread.class)).isFalse();
  }

  @Test
  void pointcutsAndClassFiltersCompareTheirOperationSources() {
    var source = mock(CacheOperationSource.class, "operation source");
    var first = new CacheOperationSourcePointcut();
    var second = new CacheOperationSourcePointcut();
    first.setCacheOperationSource(source);
    assertThat(first).isNotEqualTo(second);
    assertThat(first.getClassFilter()).isNotEqualTo(second.getClassFilter());

    second.setCacheOperationSource(source);
    assertThat(first).isEqualTo(second).hasSameHashCodeAs(second).hasToString(first.getClass().getName() + ": " + source);
    assertThat(first.getClassFilter()).isEqualTo(second.getClassFilter()).hasSameHashCodeAs(second.getClassFilter())
            .hasToString(first.getClassFilter().getClass().getName() + ": " + source);
  }

}
