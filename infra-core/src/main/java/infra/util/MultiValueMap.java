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

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Enumeration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.IntFunction;

import infra.lang.Unmodifiable;

/**
 * Extension of the {@code Map} interface that stores multiple values.
 *
 * @param <K> the key type
 * @param <V> the value element type
 * @author Arjen Poutsma
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@SuppressWarnings({ "rawtypes" })
public interface MultiValueMap<K, V extends @Nullable Object> extends Map<K, List<V>> {

  /**
   * The default mapping function that creates a new ArrayList with an initial capacity of 1.
   */
  Function defaultMappingFunction = k -> new ArrayList<>(1);

  /**
   * The smart list mapping function that creates a new SmartList.
   */
  Function smartListMappingFunction = k -> new SmartList<>();

  /**
   * An empty, read-only MultiValueMap instance.
   */
  MultiValueMap EMPTY = forAdaptation(Collections.emptyMap());

  /**
   * Return the first value for the given key.
   *
   * @param key the key
   * @return the first value for the specified key, or {@code null} if none
   */
  @Nullable
  V getFirst(K key);

  /**
   * Check if the map contains the specified key-value pair.
   *
   * @param k the key to check
   * @param v the value to check
   * @return {@code true} if the map contains the specified key and the
   * associated list contains the specified value, {@code false} otherwise
   */
  default boolean contains(K k, V v) {
    List<V> values = get(k);
    if (values == null) {
      return false;
    }
    return values.contains(v);
  }

  /**
   * Add the given single value to the current list of values for the given key.
   * <p>If the key does not exist in the map, a new list will be created and added.
   *
   * @param key the key with which the specified value is to be associated
   * @param value the value to be added to the list associated with the key; can be {@code null}
   */
  void add(K key, @Nullable V value);

  /**
   * Add the given key-value pair to the current list of values for the key.
   * <p>This is a convenience method that delegates to {@link #add(Object, Object)}.
   *
   * @param pair the entry containing the key and value to be added; must not be {@code null}
   * @throws NullPointerException if the pair is {@code null}
   */
  default void add(Entry<K, V> pair) {
    add(pair.getKey(), pair.getValue());
  }

  /**
   * Add all the values of the given list to the current list of values for the
   * given key.
   *
   * @param key they key
   * @param values the values to be added
   * @see ObjectUtils#isNotEmpty(Object[])
   */
  default void addAll(K key, V @Nullable [] values) {
    if (ObjectUtils.isNotEmpty(values)) {
      for (V element : values) {
        add(key, element);
      }
    }
  }

  /**
   * Add all the values of the given list to the current list of values for the
   * given key.
   *
   * @param key they key
   * @param values the values to be added
   * @see CollectionUtils#isNotEmpty(Collection)
   */
  default void addAll(K key, @Nullable Collection<? extends V> values) {
    if (CollectionUtils.isNotEmpty(values)) {
      for (V element : values) {
        add(key, element);
      }
    }
  }

  /**
   * Add all the values of the given enumeration to the current enumeration of values for the
   * given key.
   *
   * @param key they key
   * @param values the values to be added
   */
  default void addAll(K key, @Nullable Enumeration<? extends V> values) {
    if (values != null) {
      while (values.hasMoreElements()) {
        V element = values.nextElement();
        add(key, element);
      }
    }
  }

  /**
   * Add all the values of the given {@code MultiValueMap} to the current values.
   *
   * @param values the values to be added
   */
  default void addAll(@Nullable Map<K, List<V>> values) {
    if (CollectionUtils.isNotEmpty(values)) {
      for (Entry<K, List<V>> entry : values.entrySet()) {
        addAll(entry.getKey(), entry.getValue());
      }
    }
  }

  /**
   * Add all the values of the given {@code MultiValueMap} to the current values.
   *
   * @param pair Entry
   */
  default void addAll(Entry<K, ? extends Collection<V>> pair) {
    addAll(pair.getKey(), pair.getValue());
  }

  /**
   * {@link #add(Object, Object) Add} the given value, only when the map does not
   * {@link #containsKey(Object) contain} the given key.
   *
   * @param key the key
   * @param value the value to be added
   */
  default void addIfAbsent(K key, @Nullable V value) {
    if (!containsKey(key)) {
      add(key, value);
    }
  }

  /**
   * Associates the specified value with the specified key in this map.
   * If the map previously contained a mapping for the key, the old
   * value is replaced.
   *
   * <p> remove the value if value is {@code null}.
   *
   * @param key the key
   * @param value the value, or {@code null} for none
   * @return the previous value associated with {@code key}, or
   * {@code null} if there was no mapping for {@code key}.
   * (A {@code null} return can also indicate that the map
   * previously associated {@code null} with {@code key}.)
   * @see #remove(Object)
   */
  @Nullable
  List<V> setOrRemove(K key, @Nullable V value);

  /**
   * Associates the specified value with the specified key in this map.
   * If the map previously contained a mapping for the key, the old
   * value is replaced.
   *
   * <p> remove the value if value is {@code null}.
   *
   * @param key they key
   * @param value the values
   * @see Map#put(Object, Object)
   * @see #remove(Object)
   */
  @Nullable
  List<V> setOrRemove(K key, V @Nullable [] value);

  /**
   * Associates the specified value with the specified key in this map.
   * If the map previously contained a mapping for the key, the old
   * value is replaced.
   *
   * <p> remove the value if value is {@code null}.
   *
   * @param key key with which the specified value is to be associated
   * @param value value to be associated with the specified key
   * @return the previous value associated with {@code key}, or
   * {@code null} if there was no mapping for {@code key}.
   * (A {@code null} return can also indicate that the map
   * previously associated {@code null} with {@code key}.)
   * @see Map#put(Object, Object)
   * @see #remove(Object)
   */
  @Nullable
  List<V> setOrRemove(K key, @Nullable Collection<V> value);

  /**
   * Set the given single value under the given key.
   *
   * @param key the key
   * @param value the value to set
   */
  @Nullable
  List<V> set(K key, @Nullable V value);

  /**
   * Copies all of the mappings from the specified map to this map.
   * These mappings will replace any mappings that this map had for any
   * of the keys currently in the specified map.
   * <p>This method performs a null check before delegating to {@link #putAll(Map)}.
   *
   * @param values the mappings to be stored in this map
   * @see #putAll(Map)
   */
  default void setAll(@Nullable Map<K, List<V>> values) {
    if (CollectionUtils.isNotEmpty(values)) {
      putAll(values);
    }
  }

  /**
   * Return this map as a {@code Map} with the first values contained in this
   * {@code MultiValueMap}.
   * <p>The difference between this method and {@link #toSingleValueMap()} is
   * that this method returns a view of the entries of this map, whereas
   * the latter returns a copy.
   *
   * @return a single value representation of this map
   */
  default Map<K, V> asSingleValueMap() {
    return new MultiToSingleValueMapAdapter<>(this);
  }

  /**
   * Return a {@code Map} with the first values contained in this
   * {@code MultiValueMap}.
   *
   * @return a single value representation of this map
   */
  default Map<K, V> toSingleValueMap() {
    LinkedHashMap<K, V> singleValueMap = CollectionUtils.newLinkedHashMap(size());
    for (Entry<K, List<V>> entry : entrySet()) {
      List<V> values = entry.getValue();
      if (CollectionUtils.isNotEmpty(values)) {
        singleValueMap.put(entry.getKey(), values.get(0));
      }
    }
    return singleValueMap;
  }

  /**
   * Return a {@code Map} where the values are arrays containing all values
   * from the corresponding list in this {@code MultiValueMap}.
   *
   * @param function a function which produces a new array of the desired
   * type and the provided length
   * @return a map with array values
   */
  default Map<K, V[]> toArrayMap(IntFunction<V[]> function) {
    LinkedHashMap<K, V[]> singleValueMap = CollectionUtils.newLinkedHashMap(size());
    copyToArrayMap(singleValueMap, function);
    return singleValueMap;
  }

  /**
   * Copy the contents of this {@code MultiValueMap} into the given map,
   * converting the list values to arrays.
   *
   * @param newMap the map to copy into
   * @param mappingFunction a function which produces a new array of the
   * desired type and the provided length
   */
  default void copyToArrayMap(Map<K, V[]> newMap, IntFunction<V[]> mappingFunction) {
    Assert.notNull(newMap, "newMap is required");
    Assert.notNull(mappingFunction, "mappingFunction is required");
    for (Entry<K, List<V>> entry : entrySet()) {
      List<V> values = entry.getValue();
      if (CollectionUtils.isNotEmpty(values)) {
        V[] toArray = values.toArray(mappingFunction.apply(values.size()));
        newMap.put(entry.getKey(), toArray);
      }
    }
  }

  /**
   * Apply a read-only {@code MultiValueMap} wrapper around this {@code MultiValueMap}, if necessary.
   *
   * @return a read-only variant of the MultiValueMap, or the original map as-is
   */
  default MultiValueMap<K, V> asReadOnly() {
    return new UnmodifiableMultiValueMap<>(this);
  }

  /**
   * Remove any read-only wrapper that may have been previously applied around
   * this map via {@link #asReadOnly()}.
   *
   * @return a writable variant of the MultiValueMap, or the original headers as-is
   */
  default MultiValueMap<K, V> asWritable() {
    return this;
  }

  // static

  @SuppressWarnings({ "unchecked" })
  @Unmodifiable
  static <K, V> MultiValueMap<K, V> empty() {
    return EMPTY;
  }

  /**
   * Adapt a {@code Map<K, List<V>>} to an {@code MultiValueMap<K, V>}.
   *
   * @param targetMap the original map
   * @return the adapted multi-value map (wrapping the original map)
   */
  static <K, V> MultiValueMapAdapter<K, V> forAdaptation(Map<K, List<V>> targetMap) {
    return new MultiValueMapAdapter<>(targetMap);
  }

  /**
   * Adapt a {@code HashMap<K, List<V>>} to an {@code MultiValueMap<K, V>} with a
   * list value mapping function.
   *
   * @param <K> key
   * @param <V> value type
   * @return MappingMultiValueMap
   */
  static <K, V> MappingMultiValueMap<K, V> forAdaptation(Function<K, List<V>> mappingFunction) {
    return new MappingMultiValueMap<>(mappingFunction);
  }

  /**
   * Adapt a {@code HashMap<K, List<V>>} to an {@code MultiValueMap<K, V>} with a
   * smart list value mapping function.
   *
   * @param <K> key
   * @param <V> value type
   * @return MappingMultiValueMap
   */
  @SuppressWarnings("unchecked")
  static <K, V> MappingMultiValueMap<K, V> forSmartListAdaptation(Map<K, List<V>> targetMap) {
    return new MappingMultiValueMap<>(targetMap, smartListMappingFunction);
  }

  /**
   * Adapt a {@code HashMap<K, List<V>>} to an {@code MultiValueMap<K, V>} with a
   * smart list value mapping function.
   *
   * @param <K> key
   * @param <V> value type
   * @return MappingMultiValueMap
   */
  @SuppressWarnings("unchecked")
  static <K, V> MappingMultiValueMap<K, V> forSmartListAdaptation() {
    return new MappingMultiValueMap<>(smartListMappingFunction);
  }

  /**
   * Adapt a {@code Map<K, List<V>>} to an {@code MultiValueMap<K, V>}.
   *
   * @param targetMap the original map
   * @param mappingFunction list mapping function
   * @return the adapted multi-value map (wrapping the original map)
   */
  static <K, V> MappingMultiValueMap<K, V> forAdaptation(Map<K, List<V>> targetMap, Function<K, List<V>> mappingFunction) {
    return new MappingMultiValueMap<>(targetMap, mappingFunction);
  }

  /**
   * Copy a {@code Map<K, List<V>>} to an {@code LinkedMultiValueMap<K, V>}.
   *
   * @param targetMap the original map
   * @return the copied LinkedMultiValueMap
   */
  static <K, V> LinkedMultiValueMap<K, V> copyOf(Map<K, List<V>> targetMap) {
    return new LinkedMultiValueMap<>(targetMap);
  }

  /**
   * Copy a {@code Map<K, List<V>>} to an {@code MultiValueMap<K, V>}.
   *
   * @param targetMap the original map
   * @return the copied multi-value map
   */
  static <K, V> MappingMultiValueMap<K, V> copyOf(Function<K, List<V>> mappingFunction, Map<K, List<V>> targetMap) {
    MappingMultiValueMap<K, V> map = forAdaptation(mappingFunction);
    map.addAll(targetMap);
    return map;
  }

  /**
   * Adapt a {@code Map<K, List<V>>} to an {@code MultiValueMap<K, V>}.
   *
   * @param targetMap the original map
   * @return the adapted multi-value map (wrapping the original map)
   */
  static <K, V> MappingMultiValueMap<K, V> copyOf(Map<K, List<V>> targetMap, Function<K, List<V>> mappingFunction, Map<K, List<V>> source) {
    MappingMultiValueMap<K, V> map = forAdaptation(targetMap, mappingFunction);
    map.addAll(source);
    return map;
  }

  /**
   * Adapt a {@code LinkedHashMap<K, List<V>>} to an {@code MultiValueMap<K, V>}.
   *
   */
  static <K, V> LinkedMultiValueMap<K, V> forLinkedHashMap() {
    return new LinkedMultiValueMap<>();
  }

  /**
   * Adapt a {@code LinkedHashMap<K, List<V>>} to an {@code MultiValueMap<K, V>}.
   *
   * @param expectedSize the expected number of elements (with a corresponding
   * capacity to be derived so that no resize/rehash operations are needed)
   */
  static <K, V> LinkedMultiValueMap<K, V> forLinkedHashMap(int expectedSize) {
    return new LinkedMultiValueMap<>(expectedSize);
  }

}
