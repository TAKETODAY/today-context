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

package infra.util;

import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.function.Function;

import infra.core.Pair;
import infra.lang.NullValue;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class MapCacheTests {

  @Test
  void putNullCachesValueUntilRemoved() {
    MapCache<String, String, Object> cache = new MapCache<>(key -> "computed");

    assertThat(cache.put("key", null)).isNull();
    assertThat(cache.get("key")).isNull();
    assertThat(cache.get("key", key -> {
      throw new AssertionError("Cached null must not trigger computation");
    })).isNull();
    assertThat(cache.put("key", "value")).isNull();
    assertThat(cache.put("key", null)).isEqualTo("value");
    assertThat(cache.remove("key")).isNull();
    assertThat(cache.get("key")).isEqualTo("computed");
  }

  @Test
  void computedNullIsCached() {
    MapCache<String, String, Object> cache = new MapCache<>(key -> null);

    assertThat(cache.get("key")).isNull();
    assertThat(cache.get("key", key -> {
      throw new AssertionError("Cached null must not trigger computation");
    })).isNull();
    assertThat(cache.remove("key")).isNull();
  }

  @Test
  @SuppressWarnings({ "rawtypes", "unchecked" })
  void mappingFunction() {
    HashMap map = new HashMap<>();
    MapCache<String, String, Object> cache = new MapCache<>(map, Function.identity());
    assertThat(cache.get("1")).isEqualTo("1");
    assertThat(cache).extracting("mapping").isSameAs(map);
    assertThat(cache.get(null, null)).isNull();
    assertThat(cache.get(null)).isNull();

    assertThat(map).contains(Pair.of("1", "1"), Pair.of(null, NullValue.INSTANCE));

    cache.clear();
    assertThat(cache.get(null)).isNull();
    assertThat(map).contains(Pair.of(null, NullValue.INSTANCE));

    assertThat(cache.remove(null)).isSameAs(null);
    assertThat(map).isEmpty();
    assertThat(cache.put(null, null)).isSameAs(null);

    assertThat(map).isNotEmpty();
    assertThat(cache.get(null)).isNull();
  }

}
