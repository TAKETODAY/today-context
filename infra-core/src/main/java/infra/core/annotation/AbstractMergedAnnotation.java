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

package infra.core.annotation;

import org.jspecify.annotations.Nullable;

import java.lang.annotation.Annotation;
import java.util.NoSuchElementException;
import java.util.function.Predicate;

import infra.util.ClassUtils;
import infra.util.Assert;

/**
 * Abstract base class for {@link MergedAnnotation} implementations.
 *
 * @param <A> the annotation type
 * @author Phillip Webb
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
abstract class AbstractMergedAnnotation<A extends Annotation> implements MergedAnnotation<A> {

  @Nullable
  private volatile A synthesizedAnnotation;

  @Override
  public boolean isDirectlyPresent() {
    return isPresent() && getDistance() == 0;
  }

  @Override
  public boolean isMetaPresent() {
    return isPresent() && getDistance() > 0;
  }

  @Override
  public boolean hasNonDefaultValue(String attributeName) {
    return !hasDefaultValue(attributeName);
  }

  @Override
  public byte getByte(String attributeName) {
    return getRequiredAttributeValue(attributeName, Byte.class);
  }

  @Override
  public byte[] getByteArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, byte[].class);
  }

  @Override
  public boolean getBoolean(String attributeName) {
    return getRequiredAttributeValue(attributeName, Boolean.class);
  }

  @Override
  public boolean[] getBooleanArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, boolean[].class);
  }

  @Override
  public char getChar(String attributeName) {
    return getRequiredAttributeValue(attributeName, Character.class);
  }

  @Override
  public char[] getCharArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, char[].class);
  }

  @Override
  public short getShort(String attributeName) {
    return getRequiredAttributeValue(attributeName, Short.class);
  }

  @Override
  public short[] getShortArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, short[].class);
  }

  @Override
  public int getInt(String attributeName) {
    return getRequiredAttributeValue(attributeName, Integer.class);
  }

  @Override
  public int[] getIntArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, int[].class);
  }

  @Override
  public long getLong(String attributeName) {
    return getRequiredAttributeValue(attributeName, Long.class);
  }

  @Override
  public long[] getLongArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, long[].class);
  }

  @Override
  public double getDouble(String attributeName) {
    return getRequiredAttributeValue(attributeName, Double.class);
  }

  @Override
  public double[] getDoubleArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, double[].class);
  }

  @Override
  public float getFloat(String attributeName) {
    return getRequiredAttributeValue(attributeName, Float.class);
  }

  @Override
  public float[] getFloatArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, float[].class);
  }

  @Override
  public String getString(String attributeName) {
    return getRequiredAttributeValue(attributeName, String.class);
  }

  @Override
  public String[] getStringArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, String[].class);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T> Class<T> getClass(String attributeName) {
    return getRequiredAttributeValue(attributeName, Class.class);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T> Class<T>[] getClassArray(String attributeName) {
    return getRequiredAttributeValue(attributeName, Class[].class);
  }

  @Override
  public <E extends Enum<E>> E getEnum(String attributeName, Class<E> type) {
    Assert.notNull(type, "Type is required");
    return getRequiredAttributeValue(attributeName, type);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <E extends Enum<E>> E[] getEnumArray(String attributeName, Class<E> type) {
    Assert.notNull(type, "Type is required");
    return (E[]) getRequiredAttributeValue(attributeName, type.arrayType());
  }

  @Override
  @Nullable
  public Object getValue(String attributeName) {
    return getValue(attributeName, Object.class);
  }

  @Override
  @Nullable
  public <T> T getValue(String attributeName, Class<T> type) {
    return getAttributeValue(attributeName, type);
  }

  @Override
  @Nullable
  public Object getDefaultValue(String attributeName) {
    return getDefaultValue(attributeName, Object.class);
  }

  @Override
  public MergedAnnotation<A> filterDefaultValues() {
    return filterAttributes(this::hasNonDefaultValue);
  }

  @Override
  public AnnotationAttributes asAnnotationAttributes(Adapt... adaptations) {
    return asMap(mergedAnnotation -> new AnnotationAttributes(mergedAnnotation.getType()), adaptations);
  }

  @Nullable
  @Override
  public A synthesize(Predicate<? super MergedAnnotation<A>> condition) throws NoSuchElementException {
    return condition.test(this) ? synthesize() : null;
  }

  @Override
  public A synthesize() {
    if (!isPresent()) {
      throw new NoSuchElementException("Unable to synthesize missing annotation");
    }
    A synthesized = this.synthesizedAnnotation;
    if (synthesized == null) {
      synchronized(this) {
        synthesized = this.synthesizedAnnotation;
        if (synthesized == null) {
          synthesized = createSynthesizedAnnotation();
          this.synthesizedAnnotation = synthesized;
        }
      }
    }
    return synthesized;
  }

  private <T> T getRequiredAttributeValue(String attributeName, Class<T> type) {
    T value = getAttributeValue(attributeName, type);
    if (value == null) {
      throw new NoSuchElementException("No attribute named '%s' present in merged annotation %s"
              .formatted(attributeName, ClassUtils.getCanonicalName(getType())));
    }
    return value;
  }

  /**
   * Get the underlying attribute value.
   *
   * @param attributeName the attribute name
   * @param type the type to return (see {@link MergedAnnotation} class
   * documentation for details)
   * @return the attribute value or {@code null} if the value is not found and
   * is not required
   * @throws IllegalArgumentException if the source type is not compatible
   * @throws NoSuchElementException if the value is required but not found
   */
  @Nullable
  protected abstract <T> T getAttributeValue(String attributeName, Class<T> type);

  /**
   * Factory method used to create the synthesized annotation.
   * <p>If the source is an annotation that is not <em>synthesizable</em>, it
   * will be returned unmodified.
   * <p>Consult the documentation for {@link MergedAnnotation#synthesize()}
   * for an explanation of what is considered synthesizable.
   */
  protected abstract A createSynthesizedAnnotation();

}
