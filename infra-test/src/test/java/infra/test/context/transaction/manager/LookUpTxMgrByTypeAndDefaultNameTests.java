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

package infra.test.context.transaction.manager;

import org.junit.jupiter.api.Test;

import infra.beans.factory.annotation.Autowired;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.test.context.junit.jupiter.JUnitConfig;
import infra.test.context.transaction.AfterTransaction;
import infra.transaction.PlatformTransactionManager;
import infra.transaction.annotation.Transactional;
import infra.transaction.testfixture.CallCountingTransactionManager;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests that verify the behavior requested in
 *
 *
 * @author Sam Brannen
 * @since 1.0
 */
@JUnitConfig
@Transactional
class LookUpTxMgrByTypeAndDefaultNameTests {

  @Autowired
  CallCountingTransactionManager transactionManager;

  @Autowired
  CallCountingTransactionManager txManager2;

  @Test
  void transactionalTest() {
    assertThat(transactionManager.begun).isEqualTo(1);
    assertThat(transactionManager.inflight).isEqualTo(1);
    assertThat(transactionManager.commits).isEqualTo(0);
    assertThat(transactionManager.rollbacks).isEqualTo(0);

    assertThat(txManager2.begun).isEqualTo(0);
    assertThat(txManager2.inflight).isEqualTo(0);
    assertThat(txManager2.commits).isEqualTo(0);
    assertThat(txManager2.rollbacks).isEqualTo(0);
  }

  @AfterTransaction
  void afterTransaction() {
    assertThat(transactionManager.begun).isEqualTo(1);
    assertThat(transactionManager.inflight).isEqualTo(0);
    assertThat(transactionManager.commits).isEqualTo(0);
    assertThat(transactionManager.rollbacks).isEqualTo(1);

    assertThat(txManager2.begun).isEqualTo(0);
    assertThat(txManager2.inflight).isEqualTo(0);
    assertThat(txManager2.commits).isEqualTo(0);
    assertThat(txManager2.rollbacks).isEqualTo(0);
  }

  @Configuration
  static class Config {

    @Bean
    PlatformTransactionManager transactionManager() {
      return new CallCountingTransactionManager();
    }

    @Bean
    PlatformTransactionManager txManager2() {
      return new CallCountingTransactionManager();
    }

  }

}
