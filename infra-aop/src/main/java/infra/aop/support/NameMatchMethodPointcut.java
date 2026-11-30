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

package infra.aop.support;

import org.jspecify.annotations.Nullable;

import java.io.Serializable;
import java.lang.reflect.Method;
import java.util.ArrayList;

import infra.core.ArraySizeTrimmer;
import infra.util.CollectionUtils;
import infra.util.PatternMatchUtils;

/**
 * Pointcut bean for simple method name matches, as an alternative to regexp patterns.
 *
 * <p>Does not handle overloaded methods: all methods with a given name will be eligible.
 *
 * @author Juergen Hoeller
 * @author Rod Johnson
 * @author Rob Harrop
 * @author TODAY 2021/2/3 23:50
 * @see #isMatch
 * @since 1.0
 */
@SuppressWarnings("serial")
public class NameMatchMethodPointcut
        extends StaticMethodMatcherPointcut implements Serializable, ArraySizeTrimmer {

  private final ArrayList<String> mappedNames = new ArrayList<>();

  /**
   * Convenience method when we have only a single method name to match.
   * Use either this method or {@code setMappedNames}, not both.
   *
   * @see #setMappedNames
   */
  public void setMappedName(String mappedName) {
    setMappedNames(mappedName);
  }

  /**
   * Set the method names defining methods to match.
   * Matching will be the union of all these; if any match,
   * the pointcut matches.
   *
   * @see ArrayList#clear()
   */
  public void setMappedNames(String @Nullable ... mappedNames) {
    this.mappedNames.clear();
    CollectionUtils.addAll(this.mappedNames, mappedNames);
    trimToSize();
  }

  /**
   * Add another eligible method name, in addition to those already named.
   * Like the set methods, this method is for use when configuring proxies,
   * before a proxy is used.
   * <p><b>NB:</b> This method does not work after the proxy is in
   * use, as advice chains will be cached.
   *
   * @param name the name of the additional method that will match
   * @return this pointcut to allow for multiple additions in one line
   */
  public NameMatchMethodPointcut addMethodName(String name) {
    this.mappedNames.add(name);
    return this;
  }

  @Override
  public boolean matches(Method method, Class<?> targetClass) {
    final String methodName = method.getName();
    for (String mappedName : this.mappedNames) {
      if (mappedName.equals(methodName) || isMatch(methodName, mappedName)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Return if the given method name matches the mapped name.
   * <p>The default implementation checks for "xxx*", "*xxx" and "*xxx*" matches,
   * as well as direct equality. Can be overridden in subclasses.
   *
   * @param methodName the method name of the class
   * @param mappedName the name in the descriptor
   * @return if the names match
   * @see PatternMatchUtils#simpleMatch(String, String)
   */
  protected boolean isMatch(String methodName, String mappedName) {
    return PatternMatchUtils.simpleMatch(mappedName, methodName);
  }

  @Override
  public boolean equals(Object other) {
    return (this == other || (other instanceof NameMatchMethodPointcut &&
            this.mappedNames.equals(((NameMatchMethodPointcut) other).mappedNames)));
  }

  @Override
  public int hashCode() {
    return this.mappedNames.hashCode();
  }

  @Override
  public String toString() {
    return getClass().getName() + ": " + this.mappedNames;
  }

  @Override
  public void trimToSize() {
    mappedNames.trimToSize();
  }
}
