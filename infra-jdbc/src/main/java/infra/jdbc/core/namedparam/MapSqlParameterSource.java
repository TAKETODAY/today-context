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

package infra.jdbc.core.namedparam;

import java.sql.SQLType;

import org.jspecify.annotations.Nullable;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

import infra.jdbc.core.SqlParameterValue;
import infra.util.Assert;
import infra.util.StringUtils;

/**
 * {@link SqlParameterSource} implementation that holds a given Map of parameters.
 *
 * <p>This class is intended for passing in a simple Map of parameter values
 * to the methods of the {@link NamedParameterJdbcTemplate} class.
 *
 * <p>The {@code addValue} methods on this class will make adding several values
 * easier. The methods return a reference to the {@link MapSqlParameterSource}
 * itself, so you can chain several method calls together within a single statement.
 *
 * @author Thomas Risberg
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see #addValue(String, Object)
 * @see #addValue(String, Object, int)
 * @see #registerSqlType
 * @see NamedParameterJdbcTemplate
 * @since 1.0
 */
public class MapSqlParameterSource extends AbstractSqlParameterSource {

  private final LinkedHashMap<String, @Nullable Object> values = new LinkedHashMap<>();

  /**
   * Create an empty MapSqlParameterSource,
   * with values to be added via {@code addValue}.
   *
   * @see #addValue(String, Object)
   */
  public MapSqlParameterSource() { }

  /**
   * Create a new MapSqlParameterSource, with one value
   * comprised of the supplied arguments.
   *
   * @param paramName the name of the parameter
   * @param value the value of the parameter
   * @see #addValue(String, Object)
   */
  public MapSqlParameterSource(String paramName, @Nullable Object value) {
    addValue(paramName, value);
  }

  /**
   * Create a new MapSqlParameterSource based on a Map.
   *
   * @param values a Map holding existing parameter values (can be {@code null})
   */
  public MapSqlParameterSource(@Nullable Map<String, ?> values) {
    addValues(values);
  }

  /**
   * Add a parameter to this parameter source.
   *
   * @param paramName the name of the parameter
   * @param value the value of the parameter
   * @return a reference to this parameter source,
   * so it's possible to chain several calls together
   */
  public MapSqlParameterSource addValue(String paramName, @Nullable Object value) {
    Assert.notNull(paramName, "Parameter name is required");
    this.values.put(paramName, value);
    if (value instanceof SqlParameterValue sqlParameterValue) {
      registerSqlType(paramName, sqlParameterValue.getSqlType());
      registerTypeName(paramName, sqlParameterValue.getTypeName());
    }
    return this;
  }

  /**
   * Add a parameter to this parameter source.
   *
   * @param paramName the name of the parameter
   * @param value the value of the parameter
   * @param sqlType the SQL type of the parameter
   * @return a reference to this parameter source,
   * so it's possible to chain several calls together
   */
  public MapSqlParameterSource addValue(String paramName, @Nullable Object value, int sqlType) {
    Assert.notNull(paramName, "Parameter name is required");
    this.values.put(paramName, value);
    registerSqlType(paramName, sqlType);
    return this;
  }

  /**
   * Add a parameter to this parameter source.
   *
   * @param paramName the name of the parameter
   * @param value the value of the parameter
   * @param sqlType the SQL type from an enum such as {@link java.sql.JDBCType}
   * @return a reference to this parameter source, so calls can be chained
   * @since 1.0
   */
  public MapSqlParameterSource addValue(String paramName, @Nullable Object value, SQLType sqlType) {
    Assert.notNull(paramName, "Parameter name is required");
    this.values.put(paramName, value);
    registerSqlType(paramName, sqlType);
    return this;
  }

  /**
   * Add a parameter to this parameter source.
   *
   * @param paramName the name of the parameter
   * @param value the value of the parameter
   * @param sqlType the SQL type of the parameter
   * @param typeName the type name of the parameter
   * @return a reference to this parameter source,
   * so it's possible to chain several calls together
   */
  public MapSqlParameterSource addValue(String paramName, @Nullable Object value, int sqlType, String typeName) {
    Assert.notNull(paramName, "Parameter name is required");
    this.values.put(paramName, value);
    registerSqlType(paramName, sqlType);
    registerTypeName(paramName, typeName);
    return this;
  }

  /**
   * Add a Map of parameters to this parameter source.
   *
   * @param values a Map holding existing parameter values (can be {@code null})
   * @return a reference to this parameter source,
   * so it's possible to chain several calls together
   */
  public MapSqlParameterSource addValues(@Nullable Map<String, ?> values) {
    if (values != null) {
      for (Map.Entry<String, ?> entry : values.entrySet()) {
        String key = entry.getKey();
        Object value = entry.getValue();
        this.values.put(key, value);
        if (value instanceof SqlParameterValue sqlParameterValue) {
          registerSqlType(key, sqlParameterValue.getSqlType());
          registerTypeName(key, sqlParameterValue.getTypeName());
        }
      }
    }
    return this;
  }

  /**
   * Return whether this parameter source has been configured with any values.
   */
  public boolean hasValues() {
    return !this.values.isEmpty();
  }

  /**
   * Expose the current parameter values as read-only Map.
   */
  public Map<String, @Nullable Object> getValues() {
    return Collections.unmodifiableMap(this.values);
  }

  @Override
  public boolean hasValue(String paramName) {
    return this.values.containsKey(paramName);
  }

  @Override
  @Nullable
  public Object getValue(String paramName) {
    if (!hasValue(paramName)) {
      throw new IllegalArgumentException("No value registered for key '" + paramName + "'");
    }
    return this.values.get(paramName);
  }

  @Override
  public String @Nullable [] getParameterNames() {
    return StringUtils.toStringArray(this.values.keySet());
  }

}
