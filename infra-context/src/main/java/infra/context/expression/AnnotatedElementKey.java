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

package infra.context.expression;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.AnnotatedElement;

import infra.util.Assert;
import infra.util.ObjectUtils;

/**
 * Represent an {@link AnnotatedElement} on a particular {@link Class}
 * and is suitable as a key.
 *
 * @author Costin Leau
 * @author Stephane Nicoll
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see CachedExpressionEvaluator
 * @since 1.0
 */
public final class AnnotatedElementKey implements Comparable<AnnotatedElementKey> {

  private final AnnotatedElement element;

  @Nullable
  private final Class<?> targetClass;

  /**
   * Create a new instance with the specified {@link AnnotatedElement} and
   * optional target {@link Class}.
   */
  public AnnotatedElementKey(AnnotatedElement element, @Nullable Class<?> targetClass) {
    Assert.notNull(element, "AnnotatedElement is required");
    this.element = element;
    this.targetClass = targetClass;
  }

  @Override
  public boolean equals(@Nullable Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof AnnotatedElementKey otherKey)) {
      return false;
    }
    return (this.element.equals(otherKey.element) &&
            ObjectUtils.nullSafeEquals(this.targetClass, otherKey.targetClass));
  }

  @Override
  public int hashCode() {
    return this.element.hashCode() + (this.targetClass != null ? this.targetClass.hashCode() * 29 : 0);
  }

  @Override
  public String toString() {
    return this.element + (this.targetClass != null ? " on " + this.targetClass : "");
  }

  @Override
  public int compareTo(AnnotatedElementKey other) {
    int result = this.element.toString().compareTo(other.element.toString());
    if (result == 0 && this.targetClass != null) {
      if (other.targetClass == null) {
        return 1;
      }
      result = this.targetClass.getName().compareTo(other.targetClass.getName());
    }
    return result;
  }

}
