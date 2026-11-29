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

package infra.web.mock.api;

import org.jspecify.annotations.Nullable;

import java.io.Serial;

/**
 * Checked failure raised while processing a mock request.
 * The underlying failure is available through the standard Java cause chain.
 */
public class MockException extends Exception {

  @Serial
  private static final long serialVersionUID = 4221302886851315160L;

  /** Create a failure with no detail message. */
  public MockException() { }

  /** Create a failure with a diagnostic message. */
  public MockException(@Nullable String message) {
    super(message);
  }

  /** Create a failure that wraps another exception or error. */
  public MockException(@Nullable Throwable cause) {
    super(cause);
  }

  /** Create a failure with a diagnostic message and an underlying cause. */
  public MockException(@Nullable String message, @Nullable Throwable cause) {
    super(message, cause);
  }

  /** Return the direct cause, equivalent to {@link #getCause()}. */
  public @Nullable Throwable getRootCause() {
    return getCause();
  }

}
