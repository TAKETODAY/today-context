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

package infra.util;

import org.jspecify.annotations.Nullable;

import java.io.Serial;
import java.io.Serializable;
import java.util.AbstractMap;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;

/**
 * Adapts a given {@link Map} to the {@link MultiValueMap} contract.
 *
 * @param <K> the key type
 * @param <V> the value element type
 * @author Arjen Poutsma
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see LinkedMultiValueMap
 * @since 1.0
 */
public class MultiValueMapAdapter<K, V> extends AbstractMap<K, List<V>> implements MultiValueMap<K, V>, Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  protected final Map<K, List<V>> targetMap;

  /**
   * Wrap the given target {@link Map} as a {@link MultiValueMap} adapter.
   *
   * @param targetMap the plain target {@code Map}
   */
  public MultiValueMapAdapter(Map<K, List<V>> targetMap) {
    Assert.notNull(targetMap, "targetMap is required");
    this.targetMap = targetMap;
  }

  // MultiValueMap implementation

  @Override
  public @Nullable V getFirst(K key) {
    List<V> values = this.targetMap.get(key);
    return values != null && !values.isEmpty() ? values.get(0) : null;
  }

  @Override
  @SuppressWarnings({ "unchecked" })
  public void add(K key, @Nullable V value) {
    targetMap.computeIfAbsent(key, defaultMappingFunction)
            .add(value);
  }

  @Override
  public void addAll(K key, @Nullable Collection<? extends V> values) {
    if (CollectionUtils.isNotEmpty(values)) {
      targetMap.computeIfAbsent(key, k -> new ArrayList<>(values.size()))
              .addAll(values);
    }
  }

  @Override
  public @Nullable List<V> setOrRemove(K key, @Nullable V value) {
    if (value != null) {
      ArrayList<V> values = new ArrayList<>(1);
      values.add(value);
      return targetMap.put(key, values);
    }
    else {
      return targetMap.remove(key);
    }
  }

  @Override
  public @Nullable List<V> setOrRemove(K key, V @Nullable [] value) {
    if (value != null) {
      return targetMap.put(key, CollectionUtils.newArrayList(value));
    }
    return targetMap.remove(key);
  }

  @Override
  public @Nullable List<V> setOrRemove(K key, @Nullable Collection<V> value) {
    if (value != null) {
      return targetMap.put(key, new ArrayList<>(value));
    }
    return targetMap.remove(key);
  }

  @Override
  public @Nullable List<V> set(K key, @Nullable V value) {
    ArrayList<V> values = new ArrayList<>(1);
    values.add(value);
    return this.targetMap.put(key, values);
  }

  // Map implementation

  @Override
  public int size() {
    return this.targetMap.size();
  }

  @Override
  public boolean isEmpty() {
    return this.targetMap.isEmpty();
  }

  @Override
  public boolean containsKey(Object key) {
    return this.targetMap.containsKey(key);
  }

  @Override
  public boolean containsValue(Object value) {
    return this.targetMap.containsValue(value);
  }

  @Override
  public @Nullable List<V> get(Object key) {
    return this.targetMap.get(key);
  }

  @Override
  public @Nullable List<V> put(K key, List<V> value) {
    return this.targetMap.put(key, value);
  }

  @Override
  public @Nullable List<V> putIfAbsent(K key, List<V> value) {
    return this.targetMap.putIfAbsent(key, value);
  }

  @Override
  public @Nullable List<V> remove(Object key) {
    return this.targetMap.remove(key);
  }

  @Override
  public void putAll(Map<? extends K, ? extends List<V>> map) {
    this.targetMap.putAll(map);
  }

  @Override
  public void clear() {
    this.targetMap.clear();
  }

  @Override
  public Set<K> keySet() {
    return this.targetMap.keySet();
  }

  @Override
  public Collection<List<V>> values() {
    return this.targetMap.values();
  }

  @Override
  public Set<Entry<K, List<V>>> entrySet() {
    return this.targetMap.entrySet();
  }

  @Override
  public void forEach(BiConsumer<? super K, ? super List<V>> action) {
    this.targetMap.forEach(action);
  }

  @Override
  public String toString() {
    return this.targetMap.toString();
  }

}
