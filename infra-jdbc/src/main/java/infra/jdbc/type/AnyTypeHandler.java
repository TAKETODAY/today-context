/*
 * Copyright 2017 - 2026 the TODAY authors.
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

package infra.jdbc.type;

import org.jspecify.annotations.Nullable;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import infra.util.Assert;

/**
 * A {@link TypeHandler} that maps any type to JDBC {@code setObject} and {@code getObject} methods.
 * <p>This handler is suitable for generic types where specific conversion logic is not required,
 * relying on the JDBC driver's default object mapping capabilities.
 *
 * @param <T> the type of the value to handle
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public final class AnyTypeHandler<T> implements TypeHandler<T> {

  private final Class<T> type;

  public AnyTypeHandler(Class<T> type) {
    Assert.notNull(type, "type is required");
    this.type = type;
  }

  @Override
  public void setParameter(PreparedStatement ps, int parameterIndex, @Nullable T arg) throws SQLException {
    ps.setObject(parameterIndex, arg);
  }

  @Override
  public @Nullable T getResult(ResultSet rs, String columnName) throws SQLException {
    return rs.getObject(columnName, type);
  }

  @Override
  public @Nullable T getResult(ResultSet rs, int columnIndex) throws SQLException {
    return rs.getObject(columnIndex, type);
  }

  @Override
  public @Nullable T getResult(CallableStatement cs, int columnIndex) throws SQLException {
    return cs.getObject(columnIndex, type);
  }

}
