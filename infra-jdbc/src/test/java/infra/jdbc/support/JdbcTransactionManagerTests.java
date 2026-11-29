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

import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.sql.SQLException;

import javax.sql.DataSource;

import infra.dao.ConcurrencyFailureException;
import infra.jdbc.datasource.DataSourceTransactionManagerTests;
import infra.transaction.TransactionStatus;
import infra.transaction.TransactionSystemException;
import infra.transaction.support.TransactionSynchronizationManager;
import infra.transaction.support.TransactionTemplate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * @author Juergen Hoeller
 * @see DataSourceTransactionManagerTests
 */
public class JdbcTransactionManagerTests extends DataSourceTransactionManagerTests {

  @Test
  void eagerlyInitializesTheDefaultTranslatorWhenRequested() {
    var source = mock(DataSource.class);
    var manager = new JdbcTransactionManager(source);
    assertThat(manager.isLazyInit()).isTrue();
    manager.setLazyInit(false);

    manager.afterPropertiesSet();

    assertThat(manager.isLazyInit()).isFalse();
    assertThat(manager.getExceptionTranslator()).isInstanceOf(SQLExceptionSubclassTranslator.class)
            .isSameAs(manager.getExceptionTranslator());
    verifyNoInteractions(source);
  }

  @Test
  void setsTheDefaultTranslatorUsingTheDatabaseNameWithoutOpeningAConnection() {
    var source = mock(DataSource.class);
    var manager = new JdbcTransactionManager(source);

    manager.setDatabaseProductName("H2");

    assertThat(manager.getExceptionTranslator()).isInstanceOf(SQLExceptionSubclassTranslator.class);
    verifyNoInteractions(source);
  }

  @Override
  protected JdbcTransactionManager createTransactionManager(DataSource ds) {
    return new JdbcTransactionManager(ds);
  }

  @Override
  @Test
  protected void transactionWithExceptionOnCommit() throws Exception {
    willThrow(new SQLException("Cannot commit")).given(con).commit();
    TransactionTemplate tt = new TransactionTemplate(tm);

    // plain TransactionSystemException
    assertThatExceptionOfType(TransactionSystemException.class).isThrownBy(() ->
            tt.executeWithoutResult(status -> {
              // something transactional
            }));

    assertThat(TransactionSynchronizationManager.hasResource(ds)).isFalse();
    verify(con).close();
  }

  @Test
  void transactionWithDataAccessExceptionOnCommit() throws Exception {
    willThrow(new SQLException("Cannot commit")).given(con).commit();
    ((JdbcTransactionManager) tm).setExceptionTranslator((task, sql, ex) -> new ConcurrencyFailureException(task));
    TransactionTemplate tt = new TransactionTemplate(tm);

    // specific ConcurrencyFailureException
    assertThatExceptionOfType(ConcurrencyFailureException.class).isThrownBy(() ->
            tt.executeWithoutResult(status -> {
              // something transactional
            }));

    assertThat(TransactionSynchronizationManager.hasResource(ds)).isFalse();
    verify(con).close();
  }

  @Test
  void transactionWithDataAccessExceptionOnCommitFromLazyExceptionTranslator() throws Exception {
    willThrow(new SQLException("Cannot commit", "40")).given(con).commit();
    TransactionTemplate tt = new TransactionTemplate(tm);

    // specific ConcurrencyFailureException
    assertThatExceptionOfType(ConcurrencyFailureException.class).isThrownBy(() ->
            tt.executeWithoutResult(status -> {
              // something transactional
            }));

    assertThat(TransactionSynchronizationManager.hasResource(ds)).isFalse();
    verify(con).close();
  }

  @Override
  @Test
  protected void transactionWithExceptionOnCommitAndRollbackOnCommitFailure() throws Exception {
    willThrow(new SQLException("Cannot commit")).given(con).commit();

    tm.setRollbackOnCommitFailure(true);
    TransactionTemplate tt = new TransactionTemplate(tm);

    // plain TransactionSystemException
    assertThatExceptionOfType(TransactionSystemException.class).isThrownBy(() ->
            tt.executeWithoutResult(status -> {
              // something transactional
            }));

    assertThat(TransactionSynchronizationManager.hasResource(ds)).isFalse();
    verify(con).rollback();
    verify(con).close();
  }

  @Override
  @Test
  protected void transactionWithExceptionOnRollback() throws Exception {
    given(con.getAutoCommit()).willReturn(true);
    willThrow(new SQLException("Cannot rollback")).given(con).rollback();
    TransactionTemplate tt = new TransactionTemplate(tm);

    // plain TransactionSystemException
    assertThatExceptionOfType(TransactionSystemException.class).isThrownBy(() ->
            tt.executeWithoutResult(status -> {
              assertThat(status.getTransactionName()).isEmpty();
              assertThat(status.hasTransaction()).isTrue();
              assertThat(status.isNewTransaction()).isTrue();
              assertThat(status.isNested()).isFalse();
              assertThat(status.hasSavepoint()).isFalse();
              assertThat(status.isReadOnly()).isFalse();
              assertThat(status.isRollbackOnly()).isFalse();
              status.setRollbackOnly();
              assertThat(status.isRollbackOnly()).isTrue();
              assertThat(status.isCompleted()).isFalse();
            }));

    assertThat(TransactionSynchronizationManager.hasResource(ds)).isFalse();
    InOrder ordered = inOrder(con);
    ordered.verify(con).setAutoCommit(false);
    ordered.verify(con).rollback();
    ordered.verify(con).setAutoCommit(true);
    verify(con).close();
  }

  @Test
  void transactionWithDataAccessExceptionOnRollback() throws Exception {
    given(con.getAutoCommit()).willReturn(true);
    willThrow(new SQLException("Cannot rollback")).given(con).rollback();
    ((JdbcTransactionManager) tm).setExceptionTranslator((task, sql, ex) -> new ConcurrencyFailureException(task));
    TransactionTemplate tt = new TransactionTemplate(tm);

    // specific ConcurrencyFailureException
    assertThatExceptionOfType(ConcurrencyFailureException.class).isThrownBy(() ->
            tt.executeWithoutResult(TransactionStatus::setRollbackOnly));

    assertThat(TransactionSynchronizationManager.hasResource(ds)).isFalse();
    InOrder ordered = inOrder(con);
    ordered.verify(con).setAutoCommit(false);
    ordered.verify(con).rollback();
    ordered.verify(con).setAutoCommit(true);
    verify(con).close();
  }

  @Test
  void transactionWithDataAccessExceptionOnRollbackFromLazyExceptionTranslator() throws Exception {
    given(con.getAutoCommit()).willReturn(true);
    willThrow(new SQLException("Cannot rollback", "40")).given(con).rollback();
    TransactionTemplate tt = new TransactionTemplate(tm);

    // specific ConcurrencyFailureException
    assertThatExceptionOfType(ConcurrencyFailureException.class).isThrownBy(() ->
            tt.executeWithoutResult(status -> {
              assertThat(status.getTransactionName()).isEmpty();
              assertThat(status.hasTransaction()).isTrue();
              assertThat(status.isNewTransaction()).isTrue();
              assertThat(status.isNested()).isFalse();
              assertThat(status.hasSavepoint()).isFalse();
              assertThat(status.isReadOnly()).isFalse();
              assertThat(status.isRollbackOnly()).isFalse();
              status.setRollbackOnly();
              assertThat(status.isRollbackOnly()).isTrue();
              assertThat(status.isCompleted()).isFalse();
            }));

    assertThat(TransactionSynchronizationManager.hasResource(ds)).isFalse();
    InOrder ordered = inOrder(con);
    ordered.verify(con).setAutoCommit(false);
    ordered.verify(con).rollback();
    ordered.verify(con).setAutoCommit(true);
    verify(con).close();
  }

}
