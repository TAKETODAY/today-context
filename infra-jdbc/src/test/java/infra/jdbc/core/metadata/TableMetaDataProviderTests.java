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

package infra.jdbc.core.metadata;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.util.stream.Stream;

import javax.sql.DataSource;

import infra.dao.DataAccessResourceFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class TableMetaDataProviderTests {

  @ParameterizedTest
  @MethodSource("databaseProducts")
  void selectsTheProviderFromTheDatabaseProduct(String product, Class<? extends TableMetaDataProvider> type) throws SQLException {
    var source = mock(DataSource.class);
    var connection = mock(Connection.class);
    var metadata = mock(DatabaseMetaData.class);
    given(source.getConnection()).willReturn(connection);
    given(connection.getMetaData()).willReturn(metadata);
    given(metadata.getDatabaseProductName()).willReturn(product);
    given(metadata.getIdentifierQuoteString()).willReturn("\"");
    var context = new TableMetaDataContext();
    context.setAccessTableColumnMetaData(false);

    var provider = TableMetaDataProvider.create(source, context);

    assertThat(provider).isExactlyInstanceOf(type);
    assertThat(provider.getIdentifierQuoteString()).isEqualTo("\"");
    then(connection).should().close();
  }

  static Stream<Arguments> databaseProducts() {
    return Stream.of(Arguments.of("Oracle", OracleTableMetaDataProvider.class),
            Arguments.of("PostgreSQL", PostgresTableMetaDataProvider.class),
            Arguments.of("HSQL Database Engine", HsqlTableMetaDataProvider.class),
            Arguments.of("MySQL", MySQLTableMetaDataProvider.class),
            Arguments.of("MariaDB", MySQLTableMetaDataProvider.class));
  }

  @Test
  void wrapsMetadataFailuresAndClosesTheConnection() throws SQLException {
    var source = mock(DataSource.class);
    var connection = mock(Connection.class);
    var failure = new SQLException("metadata unavailable");
    given(source.getConnection()).willReturn(connection);
    given(connection.getMetaData()).willThrow(failure);

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(() -> TableMetaDataProvider.create(source, new TableMetaDataContext()))
            .satisfies(exception -> assertThat(exception).getRootCause().isSameAs(failure));
    then(connection).should().close();
  }

}
