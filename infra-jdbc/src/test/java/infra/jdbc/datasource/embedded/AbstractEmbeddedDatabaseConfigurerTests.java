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

package infra.jdbc.datasource.embedded;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.InOrder;

import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;

import javax.sql.DataSource;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;

class AbstractEmbeddedDatabaseConfigurerTests {

  private final DataSource dataSource = mock(DataSource.class);

  private final Connection connection = mock(Connection.class);

  private final Statement statement = mock(Statement.class);

  @Test
  void executesShutdownBeforeClosingStatementAndConnection() throws Exception {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);

    HsqlEmbeddedDatabaseConfigurer.getInstance().shutdown(dataSource, "test");

    verifyShutdownAndCloseOrder();
  }

  @Test
  void stillClosesStatementAndConnectionWhenShutdownFails() throws Exception {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.execute("SHUTDOWN")).willThrow(new SQLException("already shut down"));

    HsqlEmbeddedDatabaseConfigurer.getInstance().shutdown(dataSource, "test");

    verifyShutdownAndCloseOrder();
  }

  @ParameterizedTest
  @ValueSource(classes = { SQLException.class, IllegalStateException.class })
  void ignoresConnectionCloseFailures(Class<? extends Throwable> failure) throws Exception {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    willThrow(failure).given(connection).close();

    assertThatCode(() -> HsqlEmbeddedDatabaseConfigurer.getInstance().shutdown(dataSource, "test"))
            .doesNotThrowAnyException();

    verifyShutdownAndCloseOrder();
  }

  private void verifyShutdownAndCloseOrder() throws SQLException {
    InOrder order = inOrder(statement, connection);
    order.verify(statement).execute("SHUTDOWN");
    order.verify(statement).close();
    order.verify(connection).close();
  }

}
