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

package infra.cache;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import infra.cache.support.NoOpCacheManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests for {@link NoOpCacheManager}.
 *
 * @author Costin Leau
 * @author Stephane Nicoll
 */
public class NoOpCacheManagerTests {

  private final CacheManager manager = new NoOpCacheManager();

  @Test
  void resetRemovesAllCacheNamesAndSubsequentLookupCreatesANewCache() {
    Cache first = this.manager.getCache("items");
    this.manager.getCache("users");

    this.manager.resetCaches();

    assertThat(this.manager.getCacheNames()).isEmpty();
    assertThat(this.manager.getCache("items")).isNotNull().isNotSameAs(first);
  }

  @Test
  void doesNotRetainValuesFromConditionalWritesOrAsynchronousLoads() {
    Cache cache = this.manager.getCache("items");
    var loaded = CompletableFuture.completedFuture("value");

    assertThat(cache.putIfAbsent("key", "stored")).isNull();
    assertThat(cache.retrieve("key")).isNull();
    assertThat(cache.retrieve("key", () -> loaded)).isSameAs(loaded);
    assertThat(cache.retrieve("key")).isNull();

    cache.evict("key");
    assertThat(cache.evictIfPresent("key")).isFalse();
    cache.clear();
    assertThat(cache.invalidate()).isFalse();
  }

  @Test
  public void testGetCache() throws Exception {
    Cache cache = this.manager.getCache("bucket");
    assertThat(cache).isNotNull();
    assertThat(this.manager.getCache("bucket")).isSameAs(cache);
  }

  @Test
  public void testNoOpCache() throws Exception {
    String name = createRandomKey();
    Cache cache = this.manager.getCache(name);
    assertThat(cache.getName()).isEqualTo(name);
    Object key = new Object();
    cache.put(key, new Object());
    assertThat(cache.get(key)).isNull();
    assertThat(cache.get(key, Object.class)).isNull();
    assertThat(cache.getNativeCache()).isSameAs(cache);
  }

  @Test
  public void testCacheName() throws Exception {
    String name = "bucket";
    assertThat(this.manager.getCacheNames().contains(name)).isFalse();
    this.manager.getCache(name);
    assertThat(this.manager.getCacheNames().contains(name)).isTrue();
  }

  @Test
  public void testCacheCallable() throws Exception {
    String name = createRandomKey();
    Cache cache = this.manager.getCache(name);
    Object returnValue = new Object();
    Object value = cache.get(new Object(), (k) -> returnValue);
    assertThat(value).isEqualTo(returnValue);
  }

  @Test
  public void testCacheGetCallableFail() {
    Cache cache = this.manager.getCache(createRandomKey());
    String key = createRandomKey();
    try {
      cache.get(key, (k) -> {
        throw new UnsupportedOperationException("Expected exception");
      });
    }
    catch (Cache.ValueRetrievalException ex) {
      assertThat(ex.getCause()).isNotNull();
      assertThat(ex.getCause().getClass()).isEqualTo(UnsupportedOperationException.class);
    }
  }

  private String createRandomKey() {
    return UUID.randomUUID().toString();
  }

}
