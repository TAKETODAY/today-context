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

package infra.jdbc.support;

import org.assertj.core.api.Assertions;
import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;

import javax.sql.DataSource;

import infra.dao.DataAccessResourceFailureException;
import infra.jdbc.support.incrementer.DataFieldMaxValueIncrementer;
import infra.jdbc.support.incrementer.HanaSequenceMaxValueIncrementer;
import infra.jdbc.support.incrementer.HsqlMaxValueIncrementer;
import infra.jdbc.support.incrementer.MySQLIdentityColumnMaxValueIncrementer;
import infra.jdbc.support.incrementer.MySQLMaxValueIncrementer;
import infra.jdbc.support.incrementer.OracleSequenceMaxValueIncrementer;
import infra.jdbc.support.incrementer.PostgresSequenceMaxValueIncrementer;
import infra.jdbc.support.incrementer.SqliteMaxValueIncrementer;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * Unit tests for {@link DataFieldMaxValueIncrementer} implementations.
 *
 * @author Juergen Hoeller
 * @author Sam Brannen
 */
class DataFieldMaxValueIncrementerTests {

  private final DataSource dataSource = mock(DataSource.class);

  private final Connection connection = mock(Connection.class);

  private final Statement statement = mock(Statement.class);

  private final ResultSet resultSet = mock(ResultSet.class);

  @Test
  void sqliteRemovesOldRowsAfterReadingNewKey() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select max(rowid) from myseq")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(17L);
    var incrementer = new SqliteMaxValueIncrementer(dataSource, "myseq", "seq");

    assertThat(incrementer.nextLongValue()).isEqualTo(17L);

    var order = inOrder(statement, resultSet, connection);
    order.verify(statement).executeUpdate("insert into myseq values(null)");
    order.verify(statement).executeQuery("select max(rowid) from myseq");
    order.verify(resultSet).getLong(1);
    order.verify(statement).executeUpdate("delete from myseq where seq < 17");
    order.verify(statement).close();
    order.verify(connection).close();
  }

  @Test
  void sqliteReportsMissingRowAndDriverFailure() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    var failure = new SQLException("query failed");
    given(statement.executeQuery("select max(rowid) from myseq")).willReturn(resultSet).willThrow(failure);
    var incrementer = new SqliteMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class).isThrownBy(incrementer::nextLongValue)
            .withMessageContaining("rowid query failed");
    assertThatExceptionOfType(DataAccessResourceFailureException.class).isThrownBy(incrementer::nextLongValue)
            .withCause(failure);

    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

  @Test
  void hanaSequenceMaxValueIncrementer() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select myseq.nextval from dummy")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(10L, 12L);

    HanaSequenceMaxValueIncrementer incrementer = new HanaSequenceMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setPaddingLength(2);
    incrementer.afterPropertiesSet();

    assertThat(incrementer.nextLongValue()).isEqualTo(10);
    assertThat(incrementer.nextStringValue()).isEqualTo("12");

    verify(resultSet, times(2)).close();
    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

  @Test
  void hsqlMaxValueIncrementer() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select max(identity()) from myseq")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(0L, 1L, 2L, 3L, 4L, 5L);

    HsqlMaxValueIncrementer incrementer = new HsqlMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(3);
    incrementer.setPaddingLength(3);
    incrementer.afterPropertiesSet();

    assertThat(incrementer.nextIntValue()).isEqualTo(0);
    assertThat(incrementer.nextLongValue()).isEqualTo(1);
    assertThat(incrementer.nextStringValue()).isEqualTo("002");
    assertThat(incrementer.nextIntValue()).isEqualTo(3);
    assertThat(incrementer.nextLongValue()).isEqualTo(4);

    verify(statement, times(6)).executeUpdate("insert into myseq values(null)");
    verify(statement).executeUpdate("delete from myseq where seq < 2");
    verify(statement).executeUpdate("delete from myseq where seq < 5");
    verify(resultSet, times(6)).close();
    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

  @Test
  void hsqlMaxValueIncrementerWithIncrementFailure() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    willThrow(new SQLException("Cannot insert")).willReturn(1)
            .given(statement).executeUpdate("insert into myseq values(null)");
    given(statement.executeQuery("select max(identity()) from myseq")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(1L, 2L);

    HsqlMaxValueIncrementer incrementer = new HsqlMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(2);
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(incrementer::nextLongValue);
    assertThat(incrementer.nextLongValue()).isEqualTo(1);
    assertThat(incrementer.nextLongValue()).isEqualTo(2);

    verify(statement, times(3)).executeUpdate("insert into myseq values(null)");
    verify(statement).executeUpdate("delete from myseq where seq < 2");
    verify(connection, times(2)).close();
  }

  @Test
  void hsqlMaxValueIncrementerWithDeleteFailure() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    willThrow(new SQLException("Cannot delete")).willReturn(1)
            .given(statement).executeUpdate("delete from myseq where seq < 2");
    given(statement.executeQuery("select max(identity()) from myseq")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(1L, 2L, 3L, 4L);

    HsqlMaxValueIncrementer incrementer = new HsqlMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(2);
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(incrementer::nextLongValue);
    assertThat(incrementer.nextLongValue()).isEqualTo(3);
    assertThat(incrementer.nextLongValue()).isEqualTo(4);

    verify(statement, times(4)).executeUpdate("insert into myseq values(null)");
    verify(statement).executeUpdate("delete from myseq where seq < 4");
    verify(connection, times(2)).close();
  }

  @Test
  void hsqlMaxValueIncrementerWithEmptyIdentityResult() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select max(identity()) from myseq")).willReturn(resultSet);
    given(resultSet.next()).willReturn(false).willReturn(true);
    given(resultSet.getLong(1)).willReturn(1L, 2L);

    HsqlMaxValueIncrementer incrementer = new HsqlMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(2);
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(incrementer::nextLongValue)
            .withMessage("Identity statement failed after inserting")
            .withNoCause();
    assertThat(incrementer.nextLongValue()).isEqualTo(1);
    assertThat(incrementer.nextLongValue()).isEqualTo(2);

    verify(statement, times(3)).executeUpdate("insert into myseq values(null)");
    verify(statement).executeUpdate("delete from myseq where seq < 2");
    verify(connection, times(2)).close();
  }

  @Test
  void hsqlMaxValueIncrementerWithPartialIncrementFailure() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    org.mockito.BDDMockito.willReturn(1).willThrow(new SQLException("Cannot insert")).willReturn(1)
            .given(statement).executeUpdate("insert into myseq values(null)");
    given(statement.executeQuery("select max(identity()) from myseq")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(1L, 2L, 3L);

    HsqlMaxValueIncrementer incrementer = new HsqlMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(2);
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(incrementer::nextLongValue);
    // Values obtained before the partial failure must not be served.
    assertThat(incrementer.nextLongValue()).isEqualTo(2);
    assertThat(incrementer.nextLongValue()).isEqualTo(3);

    verify(statement, times(4)).executeUpdate("insert into myseq values(null)");
    verify(statement).executeUpdate("delete from myseq where seq < 3");
    verify(connection, times(2)).close();
  }

  @Test
  void hsqlMaxValueIncrementerWithDeleteSpecificValues() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select max(identity()) from myseq")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(0L, 1L, 2L, 3L, 4L, 5L);

    HsqlMaxValueIncrementer incrementer = new HsqlMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(3);
    incrementer.setPaddingLength(3);
    incrementer.setDeleteSpecificValues(true);
    incrementer.afterPropertiesSet();

    assertThat(incrementer.nextIntValue()).isEqualTo(0);
    assertThat(incrementer.nextLongValue()).isEqualTo(1);
    assertThat(incrementer.nextStringValue()).isEqualTo("002");
    assertThat(incrementer.nextIntValue()).isEqualTo(3);
    assertThat(incrementer.nextLongValue()).isEqualTo(4);

    verify(statement, times(6)).executeUpdate("insert into myseq values(null)");
    verify(statement).executeUpdate("delete from myseq where seq in (-1, 0, 1)");
    verify(statement).executeUpdate("delete from myseq where seq in (2, 3, 4)");
    verify(resultSet, times(6)).close();
    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

  @Test
  void mySQLIdentityColumnMaxValueIncrementer() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select last_insert_id()")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(1L, 2L, 3L, 4L);

    MySQLIdentityColumnMaxValueIncrementer incrementer = new MySQLIdentityColumnMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(2);
    incrementer.setPaddingLength(1);
    incrementer.afterPropertiesSet();

    Assertions.assertThat(incrementer.nextIntValue()).isEqualTo(1);
    Assertions.assertThat(incrementer.nextLongValue()).isEqualTo(2);
    Assertions.assertThat(incrementer.nextStringValue()).isEqualTo("3");
    Assertions.assertThat(incrementer.nextLongValue()).isEqualTo(4);

    verify(statement, times(4)).executeUpdate("insert into myseq () values ()");
    verify(resultSet, times(4)).close();
    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

  @Test
  void mySQLMaxValueIncrementer() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select last_insert_id()")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(2L, 4L);

    MySQLMaxValueIncrementer incrementer = new MySQLMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(2);
    incrementer.setPaddingLength(1);
    incrementer.afterPropertiesSet();

    assertThat(incrementer.nextIntValue()).isEqualTo(1);
    assertThat(incrementer.nextLongValue()).isEqualTo(2);
    assertThat(incrementer.nextStringValue()).isEqualTo("3");
    assertThat(incrementer.nextLongValue()).isEqualTo(4);

    verify(statement, times(2)).executeUpdate("update myseq set seq = last_insert_id(seq + 2) limit 1");
    verify(resultSet, times(2)).close();
    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

  @Test
  void mysqlCanAllocateFromANonTransactionalSequenceWithoutCommittingTheConnection() throws SQLException {
    var source = mock(DataSource.class);
    var connection = mock(Connection.class);
    var statement = mock(Statement.class);
    var result = mock(ResultSet.class);
    given(source.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select last_insert_id()")).willReturn(result);
    given(result.next()).willReturn(true);
    given(result.getLong(1)).willReturn(42L);
    var incrementer = new MySQLMaxValueIncrementer(source, "sequence_table", "value");
    incrementer.setUseNewConnection(false);
    incrementer.setCacheSize(2);

    assertThat(incrementer.nextLongValue()).isEqualTo(41L);
    assertThat(incrementer.nextLongValue()).isEqualTo(42L);
    verify(statement).executeUpdate("update sequence_table set value = last_insert_id(value + 2) limit 1");
    verify(connection, never()).commit();
    verify(connection).close();
  }

  @Test
  void mysqlDistinguishesUpdateFailureFromMissingSequenceResult() throws SQLException {
    var source = mock(DataSource.class);
    var connection = mock(Connection.class);
    var statement = mock(Statement.class);
    var result = mock(ResultSet.class);
    given(source.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select last_insert_id()")).willReturn(result);
    var incrementer = new MySQLMaxValueIncrementer(source, "sequence_table", "value");
    incrementer.setUseNewConnection(false);

    assertThatExceptionOfType(DataAccessResourceFailureException.class).isThrownBy(incrementer::nextLongValue)
            .withMessageContaining("last_insert_id() failed");
    var failure = new SQLException("update failed");
    given(statement.executeUpdate("update sequence_table set value = last_insert_id(value + 1) limit 1")).willThrow(failure);
    assertThatExceptionOfType(DataAccessResourceFailureException.class).isThrownBy(incrementer::nextLongValue)
            .withMessageContaining("Could not increment value for sequence_table").withCause(failure);
    verify(result).close();
    verify(connection, times(2)).close();
  }

  @Test
  void mySQLMaxValueIncrementerClosesConnectionOnCommitFailure() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select last_insert_id()")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(1L);
    SQLException commitFailure = new SQLException("commit failed");
    willThrow(commitFailure).given(connection).commit();

    MySQLMaxValueIncrementer incrementer = new MySQLMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(incrementer::nextLongValue)
            .withCause(commitFailure);

    verify(connection).commit();
    verify(connection).close();
  }

  @Test
  void mySQLMaxValueIncrementerClosesConnectionOnAutoCommitRestoreFailure() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.getAutoCommit()).willReturn(true);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select last_insert_id()")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(1L);
    SQLException autoCommitFailure = new SQLException("autoCommit restore failed");
    willThrow(autoCommitFailure).given(connection).setAutoCommit(true);

    MySQLMaxValueIncrementer incrementer = new MySQLMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(incrementer::nextLongValue)
            .withCause(autoCommitFailure);

    verify(connection).commit();
    verify(connection).setAutoCommit(true);
    verify(connection).close();
  }

  @Test
  void mySQLMaxValueIncrementerWithCommitFailure() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select last_insert_id()")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(2L, 2L, 4L);
    willThrow(new SQLException("Cannot commit")).willDoNothing().given(connection).commit();

    MySQLMaxValueIncrementer incrementer = new MySQLMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setColumnName("seq");
    incrementer.setCacheSize(2);
    incrementer.afterPropertiesSet();

    assertThatExceptionOfType(DataAccessResourceFailureException.class)
            .isThrownBy(incrementer::nextLongValue);
    assertThat(incrementer.nextLongValue()).isEqualTo(1);
    assertThat(incrementer.nextLongValue()).isEqualTo(2);
    assertThat(incrementer.nextLongValue()).isEqualTo(3);
    assertThat(incrementer.nextLongValue()).isEqualTo(4);

    verify(dataSource, times(3)).getConnection();
    verify(statement, times(3)).executeUpdate("update myseq set seq = last_insert_id(seq + 2) limit 1");
    verify(connection, times(3)).commit();
  }

  @Test
  void oracleSequenceMaxValueIncrementer() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select myseq.nextval from dual")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(10L, 12L);

    OracleSequenceMaxValueIncrementer incrementer = new OracleSequenceMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setPaddingLength(2);
    incrementer.afterPropertiesSet();

    assertThat(incrementer.nextLongValue()).isEqualTo(10);
    assertThat(incrementer.nextStringValue()).isEqualTo("12");

    verify(resultSet, times(2)).close();
    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

  @Test
  void postgresSequenceMaxValueIncrementer() throws SQLException {
    given(dataSource.getConnection()).willReturn(connection);
    given(connection.createStatement()).willReturn(statement);
    given(statement.executeQuery("select nextval('myseq')")).willReturn(resultSet);
    given(resultSet.next()).willReturn(true);
    given(resultSet.getLong(1)).willReturn(10L, 12L);

    PostgresSequenceMaxValueIncrementer incrementer = new PostgresSequenceMaxValueIncrementer();
    incrementer.setDataSource(dataSource);
    incrementer.setIncrementerName("myseq");
    incrementer.setPaddingLength(5);
    incrementer.afterPropertiesSet();

    assertThat(incrementer.nextStringValue()).isEqualTo("00010");
    assertThat(incrementer.nextIntValue()).isEqualTo(12);

    verify(resultSet, times(2)).close();
    verify(statement, times(2)).close();
    verify(connection, times(2)).close();
  }

}
