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

package infra.context.properties.source;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.List;

import infra.util.ObjectUtils;

/**
 * Default {@link PropertyMapper} implementation. Names are mapped by removing invalid
 * characters and converting to lower case. For example "{@code my.server_name.PORT}" is
 * mapped to "{@code my.servername.port}".
 *
 * @author Phillip Webb
 * @author Madhura Bhave
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see PropertyMapper
 * @see DefaultConfigurationPropertySource
 * @since 1.0
 */
final class DefaultPropertyMapper implements PropertyMapper {

  public static final PropertyMapper INSTANCE = new DefaultPropertyMapper();

  @Nullable
  private LastMapping<ConfigurationPropertyName, List<String>> lastMappedConfigurationPropertyName;

  @Nullable
  private LastMapping<String, ConfigurationPropertyName> lastMappedPropertyName;

  private DefaultPropertyMapper() {
  }

  @Override
  public List<String> map(ConfigurationPropertyName configurationPropertyName) {
    // Use a local copy in case another thread changes things
    LastMapping<ConfigurationPropertyName, List<String>> last = this.lastMappedConfigurationPropertyName;
    if (last != null && last.isFrom(configurationPropertyName)) {
      return last.mapping;
    }
    String convertedName = configurationPropertyName.toString();
    List<String> mapping = Collections.singletonList(convertedName);
    this.lastMappedConfigurationPropertyName = new LastMapping<>(configurationPropertyName, mapping);
    return mapping;
  }

  @Override
  public ConfigurationPropertyName map(String propertySourceName) {
    // Use a local copy in case another thread changes things
    LastMapping<String, ConfigurationPropertyName> last = this.lastMappedPropertyName;
    if (last != null && last.isFrom(propertySourceName)) {
      return last.mapping;
    }
    ConfigurationPropertyName mapping = tryMap(propertySourceName);
    this.lastMappedPropertyName = new LastMapping<>(propertySourceName, mapping);
    return mapping;
  }

  private ConfigurationPropertyName tryMap(String propertySourceName) {
    try {
      ConfigurationPropertyName convertedName = ConfigurationPropertyName.adapt(propertySourceName, '.');
      if (!convertedName.isEmpty()) {
        return convertedName;
      }
    }
    catch (Exception ignored) {
    }
    return ConfigurationPropertyName.EMPTY;
  }

  private static class LastMapping<T, M> {

    public final T from;

    public final M mapping;

    LastMapping(T from, M mapping) {
      this.from = from;
      this.mapping = mapping;
    }

    boolean isFrom(T from) {
      return ObjectUtils.nullSafeEquals(from, this.from);
    }

  }

}
