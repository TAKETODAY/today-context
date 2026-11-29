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

import java.util.HashMap;
import java.util.StringJoiner;

import infra.jdbc.core.SqlParameterValue;
import infra.jdbc.support.JdbcUtils;
import infra.util.Assert;

/**
 * Abstract base class for {@link SqlParameterSource} implementations.
 * Provides registration of SQL types per parameter and a friendly
 * {@link #toString() toString} representation enumerating all parameters for
 * a {@code SqlParameterSource} implementing {@link #getParameterNames()}.
 * Concrete subclasses must implement {@link #hasValue} and {@link #getValue}.
 *
 * @author Juergen Hoeller
 * @author Jens Schauder
 * @see #hasValue(String)
 * @see #getValue(String)
 * @see #getParameterNames()
 * @since 4.0
 */
public abstract class AbstractSqlParameterSource implements SqlParameterSource {

  private final HashMap<String, Integer> sqlTypes = new HashMap<>();
  private final HashMap<String, String> typeNames = new HashMap<>();

  /**
   * Register an SQL type for the given parameter.
   *
   * @param paramName the name of the parameter
   * @param sqlType the SQL type of the parameter
   */
  public void registerSqlType(String paramName, int sqlType) {
    Assert.notNull(paramName, "Parameter name is required");
    if (sqlType != TYPE_UNKNOWN) {
      this.sqlTypes.put(paramName, sqlType);
    }
    else {
      this.sqlTypes.remove(paramName);
    }
  }

  /**
   * Register an SQL type for the given parameter.
   *
   * @param paramName the name of the parameter
   * @param sqlType the SQL type from an enum such as {@link java.sql.JDBCType}
   * @since 1.0
   */
  public void registerSqlType(String paramName, SQLType sqlType) {
    Assert.notNull(paramName, "Parameter name is required");
    this.sqlTypes.put(paramName, sqlType.getVendorTypeNumber());
  }

  /**
   * Register an SQL type for the given parameter.
   *
   * @param paramName the name of the parameter
   * @param typeName the type name of the parameter
   */
  public void registerTypeName(String paramName, @Nullable String typeName) {
    Assert.notNull(paramName, "Parameter name is required");
    if (typeName != null) {
      this.typeNames.put(paramName, typeName);
    }
    else {
      this.typeNames.remove(paramName);
    }
  }

  /**
   * Return the SQL type for the given parameter, if registered.
   *
   * @param paramName the name of the parameter
   * @return the SQL type of the parameter,
   * or {@code TYPE_UNKNOWN} if not registered
   */
  @Override
  public int getSqlType(String paramName) {
    Assert.notNull(paramName, "Parameter name is required");
    return this.sqlTypes.getOrDefault(paramName, TYPE_UNKNOWN);
  }

  /**
   * Return the type name for the given parameter, if registered.
   *
   * @param paramName the name of the parameter
   * @return the type name of the parameter,
   * or {@code null} if not registered
   */
  @Override
  @Nullable
  public String getTypeName(String paramName) {
    Assert.notNull(paramName, "Parameter name is required");
    return this.typeNames.get(paramName);
  }

  /**
   * Enumerate the parameter names and values with their corresponding SQL type if available,
   * or just return the simple {@code SqlParameterSource} implementation class name otherwise.
   *
   * @see #getParameterNames()
   */
  @Override
  @SuppressWarnings({ "NullAway" })
  public String toString() {
    String[] parameterNames = getParameterNames();
    if (parameterNames != null) {
      StringJoiner result = new StringJoiner(", ", getClass().getSimpleName() + " {", "}");
      for (String parameterName : parameterNames) {
        Object value = getValue(parameterName);
        if (value instanceof SqlParameterValue) {
          value = ((SqlParameterValue) value).getValue();
        }
        String typeName = getTypeName(parameterName);
        if (typeName == null) {
          int sqlType = getSqlType(parameterName);
          if (sqlType != TYPE_UNKNOWN) {
            typeName = JdbcUtils.resolveTypeName(sqlType);
            if (typeName == null) {
              typeName = String.valueOf(sqlType);
            }
          }
        }
        StringBuilder entry = new StringBuilder();
        entry.append(parameterName).append('=').append(value);
        if (typeName != null) {
          entry.append(" (type:").append(typeName).append(')');
        }
        result.add(entry);
      }
      return result.toString();
    }
    else {
      return getClass().getSimpleName();
    }
  }

}
