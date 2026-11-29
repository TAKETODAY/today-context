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

package infra.context.service.connection;

import org.jspecify.annotations.Nullable;

/**
 * {@link RuntimeException} thrown when a {@link ConnectionDetailsFactory} could not be
 * found.
 *
 * @author Moritz Halbritter
 * @author Andy Wilkinson
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public class ConnectionDetailsFactoryNotFoundException extends RuntimeException {

  <S> ConnectionDetailsFactoryNotFoundException(S source) {
    this("No ConnectionDetailsFactory found for source '%s'".formatted(source), null);
  }

  public ConnectionDetailsFactoryNotFoundException(String message, @Nullable Throwable cause) {
    super(message, cause);
  }

}
