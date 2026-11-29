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

package infra.jdbc.support;

import org.junit.jupiter.api.Test;

import java.sql.SQLException;
import java.sql.SQLWarning;
import java.sql.Statement;

import javax.sql.DataSource;

import infra.dao.DataAccessResourceFailureException;
import infra.jdbc.UncategorizedSQLException;
import infra.jdbc.format.SqlStatementLogger;
import infra.logging.Logger;
import infra.logging.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class JdbcAccessorTests {

  private final DataSource dataSource = mock(DataSource.class);

  private final JdbcAccessor accessor = new JdbcAccessor(this.dataSource) { };

  @Test
  void copiesConfigurationIndependentlyOfTheOriginal() {
    var replacementDataSource = mock(DataSource.class);
    var logger = new SqlStatementLogger(false, false, false, 0);
    var translator = mock(SQLExceptionTranslator.class);
    this.accessor.setIgnoreWarnings(false);
    this.accessor.setStatementLogger(logger);
    this.accessor.setExceptionTranslator(translator);

    var copy = new JdbcAccessor(this.accessor, replacementDataSource) { };
    this.accessor.setIgnoreWarnings(true);
    this.accessor.setStatementLogger(SqlStatementLogger.sharedInstance);
    this.accessor.setExceptionTranslator(mock(SQLExceptionTranslator.class));

    assertThat(copy.getDataSource()).isSameAs(replacementDataSource);
    assertThat(copy.isIgnoreWarnings()).isFalse();
    assertThat(copy.stmtLogger).isSameAs(logger);
    assertThat(copy.getExceptionTranslator()).isSameAs(translator);
    verifyNoInteractions(this.dataSource, replacementDataSource);
  }

  @Test
  void reconfiguresExceptionTranslationWithoutOpeningAConnection() {
    var previous = this.accessor.getExceptionTranslator();
    this.accessor.setDatabaseProductName("H2");

    var configured = this.accessor.getExceptionTranslator();
    assertThat(configured).isNotSameAs(previous);
    assertThat(this.accessor.getExceptionTranslator()).isSameAs(configured);
    verifyNoInteractions(this.dataSource);
  }

  @Test
  void fallsBackToAnUncategorizedExceptionWhenTheTranslatorDeclines() {
    var error = new SQLException("failed");
    var translator = mock(SQLExceptionTranslator.class);
    var translated = new DataAccessResourceFailureException("connection lost", error);
    this.accessor.setExceptionTranslator(translator);
    given(translator.translate("update", "update items", error)).willReturn(translated);

    assertThat(this.accessor.translateException("update", "update items", error)).isSameAs(translated);
    assertThat(this.accessor.translateException("update", null, error))
            .isInstanceOf(UncategorizedSQLException.class).hasCause(error);
  }

  @Test
  void appendsTheWarningChainToTheOriginalFailure() throws SQLException {
    var statement = mock(Statement.class);
    var first = new SQLWarning("first");
    var second = new SQLWarning("second");
    first.setNextWarning(second);
    given(statement.getWarnings()).willReturn(first);
    this.accessor.setIgnoreWarnings(false);
    var primary = new SQLException("update failed");

    this.accessor.handleWarnings(statement, primary);

    assertThat((Throwable) primary.getNextException()).isSameAs(first);
    assertThat((Throwable) first.getNextWarning()).isSameAs(second);
  }

  @Test
  void preservesTheOriginalFailureIfWarningRetrievalFails() throws SQLException {
    var statement = mock(Statement.class);
    given(statement.getWarnings()).willThrow(new SQLException("driver failed"), new IllegalStateException("closed"));
    this.accessor.setIgnoreWarnings(false);
    var primary = new SQLException("update failed");

    this.accessor.handleWarnings(statement, primary);
    this.accessor.handleWarnings(statement, primary);

    assertThat((Throwable) primary.getNextException()).isNull();
    assertThat(primary.getSuppressed()).isEmpty();
  }

  @Test
  void logsEveryIgnoredWarningWhenDebugIsEnabled() throws SQLException {
    var logger = mock(Logger.class);
    given(logger.isDebugEnabled()).willReturn(true);
    var statement = mock(Statement.class);
    var first = new SQLWarning("first", "01001", 1);
    first.setNextWarning(new SQLWarning("second", "01002", 2));
    given(statement.getWarnings()).willReturn(first);

    try (var factory = mockStatic(LoggerFactory.class)) {
      factory.when(() -> LoggerFactory.getLogger(LoggingAccessor.class)).thenReturn(logger);
      new LoggingAccessor(this.dataSource).handleWarnings(statement);
    }

    String message = "SQLWarning ignored: SQL state '{}', error code '{}', message [{}]";
    verify(logger).debug(message, "01001", 1, "first");
    verify(logger).debug(message, "01002", 2, "second");
  }

  @Test
  void allowsAStatementWithNoWarningsUnderTheStrictPolicy() throws SQLException {
    var statement = mock(Statement.class);
    this.accessor.setIgnoreWarnings(false);

    this.accessor.handleWarnings(statement);

    verify(statement).getWarnings();
  }

  private static class LoggingAccessor extends JdbcAccessor {

    LoggingAccessor(DataSource dataSource) {
      super(dataSource);
    }
  }

}
