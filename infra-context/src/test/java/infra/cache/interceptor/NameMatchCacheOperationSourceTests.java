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

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class NameMatchCacheOperationSourceTests {

  @Test
  void prefersExactThenMostSpecificWildcardMatches() throws Exception {
    var source = new NameMatchCacheOperationSource();
    var broad = operation("broad");
    var specific = operation("specific");
    var exact = operation("exact");
    var method = String.class.getMethod("substring", int.class);
    source.setNameMap(Map.of("sub*", List.of(broad), "substr*", List.of(specific)));

    assertThat(source.getCacheOperations(method, String.class)).containsExactly(specific);
    assertThat(source.getCacheOperations(String.class.getMethod("length"), String.class)).isNull();

    source.addCacheMethod("substring", List.of(exact));
    assertThat(source.getCacheOperations(method, String.class)).containsExactly(exact);
  }

  @Test
  void comparesMappingsAndIncludesThemInItsDescription() {
    var first = new NameMatchCacheOperationSource();
    var second = new NameMatchCacheOperationSource();
    first.addCacheMethod("find*", List.of(operation("items")));
    assertThat(first).isEqualTo(first).isNotEqualTo(second).isNotEqualTo("find*");

    second.setNameMap(Map.of("find*", List.of(operation("items"))));
    assertThat(first).isEqualTo(second).hasSameHashCodeAs(second);
    assertThat(first.toString()).contains("find*", "items");
  }

  private static CacheOperation operation(String cache) {
    var builder = new CacheableOperation.Builder();
    builder.setCacheName(cache);
    return builder.build();
  }

}
