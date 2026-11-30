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

package infra.jdbc.core;

import org.junit.jupiter.api.Test;

import java.sql.CallableStatement;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Types;
import java.util.Map;

import infra.dao.InvalidDataAccessApiUsageException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class CallableStatementCreatorFactoryTests {

  @Test
  void registersNamedTypesAndBindsInputOutputValuesWithUpdatableResults() throws Exception {
    String sql = "{call update_item(?, ?)}";
    var factory = new CallableStatementCreatorFactory(sql);
    factory.addParameter(new SqlOutParameter("details", Types.STRUCT, "ITEM_DETAILS"));
    factory.addParameter(new SqlInOutParameter("quantity", Types.INTEGER));
    factory.setResultSetType(ResultSet.TYPE_SCROLL_INSENSITIVE);
    factory.setUpdatableResults(true);
    var connection = mock(Connection.class);
    var statement = mock(CallableStatement.class);
    given(connection.prepareCall(sql, ResultSet.TYPE_SCROLL_INSENSITIVE, ResultSet.CONCUR_UPDATABLE))
            .willReturn(statement);

    var creator = factory.newCallableStatementCreator(Map.of("quantity", 12));

    assertThat(factory.getCallString()).isEqualTo(sql);
    assertThat(creator.createCallableStatement(connection)).isSameAs(statement);
    then(statement).should().registerOutParameter(1, Types.STRUCT, "ITEM_DETAILS");
    then(statement).should().registerOutParameter(2, Types.INTEGER);
    then(statement).should().setObject(2, 12, Types.INTEGER);
    assertThat(creator.toString()).contains(sql, "quantity=12");
  }

  @Test
  void namesTheMissingInputParameter() throws Exception {
    String sql = "{call update_item(?)}";
    var factory = new CallableStatementCreatorFactory(sql);
    factory.addParameter(new SqlParameter("quantity", Types.INTEGER));
    var connection = mock(Connection.class);
    given(connection.prepareCall(sql)).willReturn(mock(CallableStatement.class));

    var creator = factory.newCallableStatementCreator(Map.of());

    assertThatExceptionOfType(InvalidDataAccessApiUsageException.class)
            .isThrownBy(() -> creator.createCallableStatement(connection))
            .withMessage("Required input parameter 'quantity' is missing");
  }

}
