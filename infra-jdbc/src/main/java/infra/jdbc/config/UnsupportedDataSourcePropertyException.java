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

package infra.jdbc.config;

import java.io.Serial;
import java.util.function.Supplier;

/**
 * {@link RuntimeException} thrown from {@link DataSourceBuilder} when an unsupported
 * property is used.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class UnsupportedDataSourcePropertyException extends RuntimeException {

  @Serial
  private static final long serialVersionUID = 1L;

  UnsupportedDataSourcePropertyException(String message) {
    super(message);
  }

  static void throwIf(boolean test, Supplier<String> message) {
    if (test) {
      throw new UnsupportedDataSourcePropertyException(message.get());
    }
  }

}
