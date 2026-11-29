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

package infra.beans.factory;

/**
 * Exception thrown in case of a bean being requested despite
 * bean creation currently not being allowed (for example, during
 * the shutdown phase of a bean factory).
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class BeanCreationNotAllowedException extends BeanCreationException {
  private final String beanName;

  /**
   * Create a new BeanCreationNotAllowedException.
   *
   * @param beanName the name of the bean requested
   * @param msg the detail message
   */
  public BeanCreationNotAllowedException(String beanName, String msg) {
    super("Error creating bean with name '%s': %s".formatted(beanName, msg));
    this.beanName = beanName;
  }

  public String getBeanName() {
    return beanName;
  }
}
