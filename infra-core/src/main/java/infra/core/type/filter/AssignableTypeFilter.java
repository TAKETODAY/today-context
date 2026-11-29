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

package infra.core.type.filter;

import org.jspecify.annotations.Nullable;

import infra.util.ClassUtils;

/**
 * A simple filter which matches classes that are assignable to a given type.
 *
 * @author Rod Johnson
 * @author Mark Fisher
 * @author Ramnivas Laddad
 * @author TODAY
 * @since 1.0
 */
public class AssignableTypeFilter extends AbstractTypeHierarchyTraversingFilter {

  private final Class<?> targetType;

  /**
   * Create a new AssignableTypeFilter for the given type.
   *
   * @param targetType the type to match
   */
  public AssignableTypeFilter(Class<?> targetType) {
    super(true, true);
    this.targetType = targetType;
  }

  /**
   * Return the {@code type} that this instance is using to filter candidates.
   */
  public final Class<?> getTargetType() {
    return this.targetType;
  }

  @Override
  protected boolean matchClassName(String className) {
    return this.targetType.getName().equals(className);
  }

  @Override
  protected @Nullable Boolean matchSuperClass(String superClassName) {
    return matchTargetType(superClassName);
  }

  @Override
  protected @Nullable Boolean matchInterface(String interfaceName) {
    return matchTargetType(interfaceName);
  }

  protected @Nullable Boolean matchTargetType(String typeName) {
    if (this.targetType.getName().equals(typeName)) {
      return true;
    }
    else if (Object.class.getName().equals(typeName)) {
      return false;
    }
    else if (typeName.startsWith("java")) {
      try {
        Class<?> clazz = ClassUtils.forName(typeName, getClass().getClassLoader());
        return this.targetType.isAssignableFrom(clazz);
      }
      catch (Throwable ex) {
        // Class not regularly loadable - can't determine a match that way.
      }
    }
    return null;
  }

}
