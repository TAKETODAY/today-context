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

package infra.core;

import org.jspecify.annotations.Nullable;

import java.util.Arrays;
import java.util.Map;
import java.util.function.Function;

import infra.util.Assert;

/**
 * Interface defining a generic contract for attaching and accessing metadata
 * to/from arbitrary objects.
 *
 * @author Rob Harrop
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface AttributeAccessor {

  /**
   * Set the attribute defined by {@code name} to the supplied {@code value}. If
   * {@code value} is {@code null}, the attribute is {@link #removeAttribute
   * removed}.
   * <p>
   * In general, users should take care to prevent overlaps with other metadata
   * attributes by using fully-qualified names, perhaps using class or package
   * names as prefix.
   *
   * @param name the unique attribute key
   * @param value the attribute value to be attached
   */
  void setAttribute(String name, @Nullable Object value);

  /**
   * Set the attributes from the supplied {@code Map}.
   * <p>
   * If the supplied map is {@code null}, this method does nothing.
   * Existing attributes with the same names will be overwritten.
   *
   * @param attributes the attributes to set, or {@code null} to do nothing
   * @see Map#putAll(Map)
   */
  void setAttributes(@Nullable Map<String, Object> attributes);

  /**
   * Get the value of the attribute identified by {@code name}. Return
   * {@code null} if the attribute doesn't exist.
   *
   * @param name the unique attribute key
   * @return the current value of the attribute, if any
   */
  @Nullable
  Object getAttribute(String name);

  /**
   * Remove the attribute identified by {@code name} and return its value. Return
   * {@code null} if no attribute under {@code name} is found.
   *
   * @param name the unique attribute key
   * @return the last value of the attribute, if any
   */
  @Nullable
  Object removeAttribute(String name);

  /**
   * Return {@code true} if the attribute identified by {@code name} exists.
   * Otherwise return {@code false}.
   *
   * @param name the unique attribute key
   * @return {@code true} if the attribute exists, {@code false} otherwise
   */
  boolean hasAttribute(String name);

  /**
   * Return the names of all attributes.
   *
   * @return an array of attribute names, or an empty array if no attributes exist
   */
  String[] getAttributeNames();

  /**
   * Return an {@link Iterable} of the names of all attributes.
   *
   * @return an iterable over the attribute names
   */
  default Iterable<String> attributeNames() {
    return Arrays.asList(getAttributeNames());
  }

  /**
   * Return {@code true} if this accessor has any attributes.
   *
   * @return {@code true} if at least one attribute exists, {@code false} otherwise
   */
  boolean hasAttributes();

  /**
   * Return the underlying attributes map.
   * <p>
   * Modifications to the returned map will directly affect the attributes
   * held by this accessor. Use with caution to avoid unintended side effects.
   *
   * @return the mutable map of attributes
   */
  Map<String, @Nullable Object> getAttributes();

  /**
   * Compute a new value for the attribute identified by {@code name} if
   * necessary and {@linkplain #setAttribute set} the new value in this
   * {@code AttributeAccessor}.
   * <p>If a value for the attribute identified by {@code name} already exists
   * in this {@code AttributeAccessor}, the existing value will be returned
   * without applying the supplied compute function.
   * <p>The default implementation of this method is not thread safe but can
   * overridden by concrete implementations of this interface.
   *
   * @param <T> the type of the attribute value
   * @param name the unique attribute key
   * @param computeFunction a function that computes a new value for the attribute
   * name; the function must not return a {@code null} value
   * @return the existing value or newly computed value for the named attribute
   * @throws IllegalStateException If computeFunction returns {@code null}
   * @see #getAttribute(String)
   * @see #setAttribute(String, Object)
   */
  @SuppressWarnings("unchecked")
  default <T> T computeAttribute(String name, Function<String, @Nullable T> computeFunction) {
    Assert.notNull(name, "Name is required");
    Assert.notNull(computeFunction, "Compute function is required");
    Object value = getAttribute(name);
    if (value == null) {
      value = computeFunction.apply(name);
      if (value == null) {
        throw new IllegalStateException("Compute function must not return null for attribute named '%s'".formatted(name));
      }
      setAttribute(name, value);
    }
    return (T) value;
  }

  /**
   * Copy all attributes from the supplied {@link AttributeAccessor} into this
   * accessor.
   * <p>
   * This operation will overwrite any existing attributes with the same names
   * in this accessor.
   *
   * @param source the source accessor to copy attributes from
   */
  void copyAttributeFrom(AttributeAccessor source);

  /**
   * Remove all attributes from this accessor.
   * <p>
   * After this call, {@link #hasAttributes()} will return {@code false}
   * and {@link #getAttributeNames()} will return an empty array.
   *
   * @see Map#clear()
   */
  void clearAttributes();

}
