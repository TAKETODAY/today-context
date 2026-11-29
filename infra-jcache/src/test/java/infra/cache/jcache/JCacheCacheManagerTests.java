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

package infra.cache.jcache;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import javax.cache.Cache;
import javax.cache.CacheManager;
import javax.cache.Caching;
import javax.cache.spi.CachingProvider;

import infra.cache.jcache.transaction.AbstractTransactionSupportingCacheManagerTests;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;

/**
 * @author Stephane Nicoll
 */
public class JCacheCacheManagerTests extends AbstractTransactionSupportingCacheManagerTests<JCacheCacheManager> {

  @Test
  void initializesFromTheDefaultProviderWhenNoManagerIsConfigured() {
    var provider = mock(CachingProvider.class);
    var nativeManager = cacheManagerMock.getCacheManager();
    given(provider.getCacheManager()).willReturn(nativeManager);
    var manager = new JCacheCacheManager();
    manager.setAllowNullValues(false);

    try (var caching = mockStatic(Caching.class)) {
      caching.when(Caching::getCachingProvider).thenReturn(provider);
      manager.afterPropertiesSet();
    }

    assertThat(manager.getCacheManager()).isSameAs(nativeManager);
    assertThat(manager.isAllowNullValues()).isFalse();
    assertThat(manager.getCacheNames()).containsExactly(CACHE_NAME);
  }

  @Test
  void resetsOnlyOpenCachesAndLeavesAClosedManagerAlone() {
    var nativeManager = cacheManagerMock.getCacheManager();
    var active = nativeManager.getCache(CACHE_NAME);
    cacheManagerMock.addCache("closed");
    var closed = nativeManager.getCache("closed");
    given(closed.isClosed()).willReturn(true);
    given(nativeManager.getCacheNames()).willReturn(List.of(CACHE_NAME, "missing", "closed"));

    cacheManager.resetCaches();
    given(nativeManager.isClosed()).willReturn(true);
    cacheManager.resetCaches();

    then(active).should().clear();
    then(closed).should(never()).clear();
  }

  private CacheManagerMock cacheManagerMock;

  private JCacheCacheManager cacheManager;

  private JCacheCacheManager transactionalCacheManager;

  @BeforeEach
  public void setupOnce() {
    cacheManagerMock = new CacheManagerMock();
    cacheManagerMock.addCache(AbstractTransactionSupportingCacheManagerTests.CACHE_NAME);

    cacheManager = new JCacheCacheManager(cacheManagerMock.getCacheManager());
    cacheManager.setTransactionAware(false);
    cacheManager.afterPropertiesSet();

    transactionalCacheManager = new JCacheCacheManager(cacheManagerMock.getCacheManager());
    transactionalCacheManager.setTransactionAware(true);
    transactionalCacheManager.afterPropertiesSet();
  }

  @Override
  protected JCacheCacheManager getCacheManager(boolean transactionAware) {
    if (transactionAware) {
      return transactionalCacheManager;
    }
    else {
      return cacheManager;
    }
  }

  @Override
  protected Class<? extends infra.cache.Cache> getCacheType() {
    return JCacheCache.class;
  }

  @Override
  protected void addNativeCache(String cacheName) {
    cacheManagerMock.addCache(cacheName);
  }

  @Override
  protected void removeNativeCache(String cacheName) {
    cacheManagerMock.removeCache(cacheName);
  }

  private static class CacheManagerMock {

    private final List<String> cacheNames;

    private final CacheManager cacheManager;

    private CacheManagerMock() {
      this.cacheNames = new ArrayList<>();
      this.cacheManager = mock(CacheManager.class);
      given(cacheManager.getCacheNames()).willReturn(cacheNames);
    }

    private CacheManager getCacheManager() {
      return cacheManager;
    }

    @SuppressWarnings({ "unchecked", "rawtypes" })
    public void addCache(String name) {
      cacheNames.add(name);
      Cache cache = mock(Cache.class);
      given(cache.getName()).willReturn(name);
      given(cacheManager.getCache(name)).willReturn(cache);
    }

    public void removeCache(String name) {
      cacheNames.remove(name);
      given(cacheManager.getCache(name)).willReturn(null);
    }
  }

}
