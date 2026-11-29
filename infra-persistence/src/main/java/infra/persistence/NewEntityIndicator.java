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

package infra.persistence;

import infra.persistence.annotation.Transient;

/**
 * Indicates whether an entity is new (not yet persisted).
 * <p>
 * Implementations of this interface provide a mechanism to determine if an entity
 * has been saved to the database. This is typically used by persistence frameworks
 * to decide whether to perform an INSERT or UPDATE operation.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public interface NewEntityIndicator {

  /**
   * Returns {@code true} if the entity is new and has not been persisted yet,
   * {@code false} otherwise.
   *
   * @return {@code true} if the entity is new, {@code false} if it already exists in the database
   */
  @Transient
  boolean isNew();

}
