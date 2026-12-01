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

package infra.context;

import infra.core.env.ConfigurableEnvironment;

/**
 * Specialization of {@link ConfigurableEnvironment} for web application contexts.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface ConfigurableWebEnvironment extends WebEnvironment, ConfigurableEnvironment {

  /**
   * Set the Web mode before registering conditional configuration.
   * <p>The first explicit value fixes the mode. Repeating the same value is
   * idempotent; changing an already configured mode is not allowed.
   *
   * @param reactive whether to use reactive Web mode
   * @throws IllegalStateException if a different mode was already configured
   */
  void setReactive(boolean reactive);

}
