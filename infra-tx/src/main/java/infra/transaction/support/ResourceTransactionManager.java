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

package infra.transaction.support;

import infra.transaction.PlatformTransactionManager;

/**
 * Extension of the {@link PlatformTransactionManager}
 * interface, indicating a native resource transaction manager, operating on a single
 * target resource. Such transaction managers differ from JTA transaction managers in
 * that they do not use XA transaction enlistment for an open number of resources but
 * rather focus on leveraging the native power and simplicity of a single target resource.
 *
 * <p>This interface is mainly used for abstract introspection of a transaction manager,
 * giving clients a hint on what kind of transaction manager they have been given
 * and on what concrete resource the transaction manager is operating on.
 *
 * @author Juergen Hoeller
 * @see TransactionSynchronizationManager
 * @since 1.0
 */
public interface ResourceTransactionManager extends PlatformTransactionManager {

  /**
   * Return the resource factory that this transaction manager operates on,
   * e.g. a JDBC DataSource or a JMS ConnectionFactory.
   * <p>This target resource factory is usually used as resource key for
   * {@link TransactionSynchronizationManager}'s resource bindings per thread.
   *
   * @return the target resource factory (never {@code null})
   * @see TransactionSynchronizationManager#bindResource
   * @see TransactionSynchronizationManager#getResource
   */
  Object getResourceFactory();

}
