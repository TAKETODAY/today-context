/*
 * Copyright 2012-present the original author or authors.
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

package infra.transaction.config;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.List;

import infra.transaction.PlatformTransactionManager;
import infra.util.LambdaSafe;

/**
 * A collection of {@link TransactionManagerCustomizer}.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class TransactionManagerCustomizers {

  private final List<TransactionManagerCustomizer<?>> customizers;

  public TransactionManagerCustomizers(@Nullable Collection<? extends TransactionManagerCustomizer<?>> customizers) {
    this.customizers = customizers != null ? new ArrayList<>(customizers) : Collections.emptyList();
  }

  @SuppressWarnings("unchecked")
  public void customize(PlatformTransactionManager transactionManager) {
    LambdaSafe.callbacks(TransactionManagerCustomizer.class, customizers, transactionManager)
            .withLogger(TransactionManagerCustomizers.class)
            .invoke((customizer) -> customizer.customize(transactionManager));
  }

}
