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

package infra.transaction.event;

import org.junit.jupiter.api.Test;

import infra.context.event.EventListener;

import static org.assertj.core.api.Assertions.assertThat;

class TransactionalEventListenerFactoryTests {

  private final TransactionalEventListenerFactory factory = new TransactionalEventListenerFactory();

  @Test
  void detectsTransactionalListenersAndPreservesTheirPhase() throws Exception {
    var transactional = Listeners.class.getDeclaredMethod("onRollback", String.class);
    var ordinary = Listeners.class.getDeclaredMethod("onEvent", String.class);

    assertThat(factory.supportsMethod(transactional)).isTrue();
    assertThat(factory.supportsMethod(ordinary)).isFalse();
    assertThat(factory.createApplicationListener("listeners", Listeners.class, transactional))
            .isInstanceOfSatisfying(TransactionalApplicationListenerMethodAdapter.class,
                    listener -> assertThat(listener.getTransactionPhase()).isEqualTo(TransactionPhase.AFTER_ROLLBACK));
  }

  @Test
  void supportsAnExplicitFactoryOrder() {
    assertThat(factory.getOrder()).isEqualTo(50);

    factory.setOrder(-10);

    assertThat(factory.getOrder()).isEqualTo(-10);
  }

  static class Listeners {

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    void onRollback(String event) {
    }

    @EventListener
    void onEvent(String event) {
    }

  }

}
