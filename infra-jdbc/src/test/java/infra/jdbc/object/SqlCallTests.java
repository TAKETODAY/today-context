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

package infra.jdbc.object;

import org.junit.jupiter.api.Test;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.Types;
import java.util.Map;

import javax.sql.DataSource;

import infra.jdbc.core.ParameterMapper;
import infra.jdbc.core.SqlOutParameter;
import infra.jdbc.core.SqlParameter;
import infra.jdbc.core.SqlReturnResultSet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class SqlCallTests {

  private final DataSource dataSource = mock(DataSource.class);

  @Test
  void buildsFunctionSyntaxAndExcludesResultSetDeclarations() {
    SqlCall call = new SqlCall(dataSource, "calculate") { };
    call.setFunction(true);
    call.declareParameter(new SqlOutParameter("return", Types.INTEGER));
    call.declareParameter(new SqlParameter("quantity", Types.INTEGER));
    call.declareParameter(new SqlParameter("price", Types.DECIMAL));
    call.declareParameter(new SqlReturnResultSet("details", (row, number) -> row.getString(1)));

    call.compile();

    assertThat(call.getCallString()).isEqualTo("{? = call calculate(?, ?)}");
  }

  @Test
  void usesPreformattedSqlAndBindsConnectionSpecificParameters() throws Exception {
    String sql = "{call lookup(?)}";
    SqlCall call = new SqlCall(dataSource, sql) { };
    call.setSqlReadyForUse(true);
    call.declareParameter(new SqlParameter("product", Types.VARCHAR));
    var connection = mock(Connection.class);
    var statement = mock(CallableStatement.class);
    given(connection.prepareCall(sql)).willReturn(statement);
    ParameterMapper parameters = candidate -> {
      assertThat(candidate).isSameAs(connection);
      return Map.of("product", "sample");
    };

    assertThatIllegalStateException().isThrownBy(() -> call.newCallableStatementCreator(parameters))
            .withMessage("No CallableStatementFactory available");
    call.compile();

    assertThat(call.getCallString()).isEqualTo(sql);
    assertThat(call.newCallableStatementCreator(parameters).createCallableStatement(connection)).isSameAs(statement);
    then(statement).should().setString(1, "sample");
  }

}
