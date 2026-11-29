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

package infra.format.support;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import infra.core.conversion.Converter;
import infra.core.conversion.ConverterFactory;
import infra.util.MultiValueMap;

/**
 * Abstract base class for converting from a type to an {@link Enum}.
 *
 * @param <T> the source type
 * @author Phillip Webb
 * @author Madhura Bhave
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0
 */
@SuppressWarnings("rawtypes")
abstract class LenientObjectToEnumConverterFactory<T> implements ConverterFactory<T, Enum<?>> {

  private static final Map<String, List<String>> ALIASES;

  static {
    MultiValueMap<String, String> aliases = MultiValueMap.forLinkedHashMap();
    aliases.add("true", "on");
    aliases.add("false", "off");
    ALIASES = Collections.unmodifiableMap(aliases);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <E extends Enum<?>> Converter<T, ? extends @Nullable E> getConverter(Class<E> targetType) {
    Class<?> enumType = targetType;
    while (enumType != null && !enumType.isEnum()) {
      enumType = enumType.getSuperclass();
    }
    if (enumType == null) {
      throw new IllegalArgumentException(
              "The target type " + targetType.getName() + " does not refer to an enum");

    }
    return new LenientToEnumConverter<>((Class<E>) enumType);
  }

  @SuppressWarnings("unchecked")
  private class LenientToEnumConverter<E extends Enum> implements Converter<T, E> {

    private final Class<E> enumType;

    LenientToEnumConverter(Class<E> enumType) {
      this.enumType = enumType;
    }

    @Nullable
    @Override
    public E convert(T source) {
      String value = source.toString().trim();
      if (value.isEmpty()) {
        return null;
      }
      try {
        return (E) Enum.valueOf(this.enumType, value);
      }
      catch (Exception ex) {
        return findEnum(value);
      }
    }

    private E findEnum(String value) {
      String name = getCanonicalName(value);
      List<String> aliases = ALIASES.getOrDefault(name, Collections.emptyList());
      for (E candidate : (Set<E>) EnumSet.allOf(this.enumType)) {
        String candidateName = getCanonicalName(candidate.name());
        if (name.equals(candidateName) || aliases.contains(candidateName)) {
          return candidate;
        }
      }
      throw new IllegalArgumentException("No enum constant " + this.enumType.getCanonicalName() + "." + value);
    }

    private String getCanonicalName(String name) {
      StringBuilder canonicalName = new StringBuilder(name.length());
      name.chars()
              .filter(Character::isLetterOrDigit)
              .map(Character::toLowerCase)
              .forEach((c) -> canonicalName.append((char) c));
      return canonicalName.toString();
    }

  }

}
