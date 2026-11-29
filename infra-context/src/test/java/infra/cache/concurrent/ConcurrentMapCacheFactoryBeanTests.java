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

package infra.cache.concurrent;

import org.junit.jupiter.api.Test;

import java.util.concurrent.ConcurrentHashMap;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class ConcurrentMapCacheFactoryBeanTests {

  @Test
  void createsASingletonNamedAfterTheBeanAndCachesNullValuesByDefault() {
    var factory = new ConcurrentMapCacheFactoryBean();
    assertThat(factory.getObject()).isNull();
    assertThat(factory.getObjectType()).isEqualTo(ConcurrentMapCache.class);
    assertThat(factory.isSingleton()).isTrue();
    factory.setBeanName("items");
    factory.afterPropertiesSet();

    var cache = factory.getObject();
    assertThat(cache.getName()).isEqualTo("items");
    cache.put("missing", null);
    assertThat(cache.get("missing")).isNotNull().satisfies(value -> assertThat(value.get()).isNull());
    assertThat(factory.getObject()).isSameAs(cache);
  }

  @Test
  void retainsExplicitNameAndStoreAndRejectsNullValuesWhenConfigured() {
    var factory = new ConcurrentMapCacheFactoryBean();
    var store = new ConcurrentHashMap<Object, Object>();
    store.put("key", "existing");
    factory.setName("explicit");
    factory.setBeanName("ignored");
    factory.setStore(store);
    factory.setAllowNullValues(false);
    factory.afterPropertiesSet();

    var cache = factory.getObject();
    assertThat(cache.getName()).isEqualTo("explicit");
    assertThat(cache.getNativeCache()).isSameAs(store);
    assertThat(cache.get("key", String.class)).isEqualTo("existing");
    assertThatIllegalArgumentException().isThrownBy(() -> cache.put("missing", null));
    assertThat(store).doesNotContainKey("missing");
  }

}
