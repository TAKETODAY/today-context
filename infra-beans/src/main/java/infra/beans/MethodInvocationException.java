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

package infra.beans;

import org.jspecify.annotations.Nullable;

import java.beans.PropertyChangeEvent;

/**
 * Thrown when a bean property getter or setter method throws an exception,
 * analogous to an InvocationTargetException.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @author Rod Johnson
 * @since 1.0
 */
public class MethodInvocationException extends PropertyAccessException {

  /**
   * Error code that a method invocation error will be registered with.
   */
  public static final String ERROR_CODE = "methodInvocation";

  /**
   * Create a new MethodInvocationException.
   *
   * @param propertyChangeEvent the PropertyChangeEvent that resulted in an exception
   * @param cause the Throwable raised by the invoked method
   */
  public MethodInvocationException(PropertyChangeEvent propertyChangeEvent, @Nullable Throwable cause) {
    super(propertyChangeEvent, "Property '%s' threw exception".formatted(propertyChangeEvent.getPropertyName()), cause);
  }

  @Override
  public String getErrorCode() {
    return ERROR_CODE;
  }

}
