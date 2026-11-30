/*
 * Copyright 2012-present the original author or authors.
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

package infra.context.properties;

import org.jspecify.annotations.Nullable;

import java.lang.annotation.Annotation;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.util.Collections;
import java.util.Set;

import infra.core.TypeDescriptor;
import infra.core.conversion.ConditionalGenericConverter;
import infra.core.conversion.ConversionService;
import infra.format.support.ApplicationConversionService;
import infra.util.ObjectUtils;

/**
 * Copy of package-private {@code infra.format.support.CharSequenceToObjectConverter},
 * renamed for differentiation.
 *
 * @author Phillip Webb
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
final class ConfigurationPropertiesCharSequenceToObjectConverter implements ConditionalGenericConverter {

  private static final TypeDescriptor STRING = TypeDescriptor.valueOf(String.class);

  private static final TypeDescriptor BYTE_ARRAY = TypeDescriptor.valueOf(byte[].class);

  private static final Set<ConvertiblePair> TYPES;

  static {
    TYPES = Collections.singleton(new ConvertiblePair(CharSequence.class, Object.class));
  }

  private final ConversionService conversionService;

  ConfigurationPropertiesCharSequenceToObjectConverter(ConversionService conversionService) {
    this.conversionService = conversionService;
  }

  @Override
  public Set<ConvertiblePair> getConvertibleTypes() {
    return TYPES;
  }

  @Override
  public boolean matches(TypeDescriptor sourceType, TypeDescriptor targetType) {
    if (sourceType.getType() == String.class || sourceType instanceof ProtectedTypeDescriptor) {
      return false;
    }
    sourceType = new ProtectedTypeDescriptor(sourceType);
    boolean canDirectlyConvertCharSequence = this.conversionService.canConvert(sourceType, targetType);
    if (canDirectlyConvertCharSequence && !isStringConversionBetter(sourceType, targetType)) {
      return false;
    }
    return this.conversionService.canConvert(STRING, targetType);
  }

  /**
   * Return if String based conversion is better based on the target type. This is
   * required when ObjectTo... conversion produces incorrect results.
   *
   * @param sourceType the source type to test
   * @param targetType the target type to test
   * @return if string conversion is better
   */
  private boolean isStringConversionBetter(TypeDescriptor sourceType, TypeDescriptor targetType) {
    if (this.conversionService instanceof ApplicationConversionService applicationConversionService) {
      if (applicationConversionService.isConvertViaObjectSourceType(sourceType, targetType)) {
        // If an ObjectTo... converter is being used then there might be a
        // better StringTo... version
        return true;
      }
    }
    // StringToArrayConverter / StringToCollectionConverter are better than
    // ObjectToArrayConverter / ObjectToCollectionConverter
    return (targetType.isArray() || targetType.isCollection()) && !targetType.equals(BYTE_ARRAY);
  }

  @Nullable
  @Override
  public Object convert(@Nullable Object source, TypeDescriptor sourceType, TypeDescriptor targetType) {
    if (source == null) {
      return null;
    }
    return this.conversionService.convert(source.toString(), STRING, targetType);
  }

  /**
   * Wrapper for {@link TypeDescriptor} used to protect against infinite recursion and
   * cache pollution.
   */
  @CacheProtected
  static class ProtectedTypeDescriptor extends TypeDescriptor {

    ProtectedTypeDescriptor(TypeDescriptor typeDescriptor) {
      super(typeDescriptor.getResolvableType(), null, withCacheDisabled(typeDescriptor.getAnnotations()));
    }

    private static Annotation[] withCacheDisabled(Annotation[] annotations) {
      Annotation[] disabledAnnotations = ProtectedTypeDescriptor.class.getDeclaredAnnotations();
      return annotations.length == 0 ? disabledAnnotations
              : ObjectUtils.addObjectToArray(annotations, disabledAnnotations[0]);
    }

  }

  /**
   * Annotation added to {@link ProtectedTypeDescriptor} to ensure a different cache key
   * is used.
   */
  @Retention(RetentionPolicy.RUNTIME)
  @interface CacheProtected {

  }

}
