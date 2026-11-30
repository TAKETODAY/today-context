/*
 *    Copyright 2009-2021 the original author or authors.
 *
 *    Licensed under the Apache License, Version 2.0 (the "License");
 *    you may not use this file except in compliance with the License.
 *    You may obtain a copy of the License at
 *
 *       http://www.apache.org/licenses/LICENSE-2.0
 *
 *    Unless required by applicable law or agreed to in writing, software
 *    distributed under the License is distributed on an "AS IS" BASIS,
 *    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *    See the License for the specific language governing permissions and
 *    limitations under the License.
 */

// Modifications Copyright 2017 - 2026 the TODAY authors.

package infra.jdbc.type;

import org.jspecify.annotations.Nullable;

import java.sql.CallableStatement;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Year;

/**
 * @author Björn Raupach
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class YearTypeHandler extends BasicTypeHandler<Year> {

  @Override
  public void setNonNullParameter(PreparedStatement ps, int i, Year arg) throws SQLException {
    ps.setInt(i, arg.getValue());
  }

  @Nullable
  @Override
  public Year getResult(ResultSet rs, String columnName) throws SQLException {
    int year = rs.getInt(columnName);
    return year == 0 && rs.wasNull() ? null : Year.of(year);
  }

  @Nullable
  @Override
  public Year getResult(ResultSet rs, int columnIndex) throws SQLException {
    int year = rs.getInt(columnIndex);
    return year == 0 && rs.wasNull() ? null : Year.of(year);
  }

  @Nullable
  @Override
  public Year getResult(CallableStatement cs, int columnIndex) throws SQLException {
    int year = cs.getInt(columnIndex);
    return year == 0 && cs.wasNull() ? null : Year.of(year);
  }

}
