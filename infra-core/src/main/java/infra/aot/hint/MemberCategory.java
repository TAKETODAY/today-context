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

package infra.aot.hint;

import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.Member;
import java.lang.reflect.Method;

/**
 * Predefined {@link Member} categories.
 *
 * @author Andy Clement
 * @author Sebastien Deleuze
 * @author Stephane Nicoll
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public enum MemberCategory {

  /**
   * A category that represents reflective field access on public {@linkplain Field fields}..
   *
   * @see Field#get(Object)
   * @see Field#set(Object, Object)
   */
  ACCESS_PUBLIC_FIELDS,

  /**
   * A category that represents reflective field access on
   * {@linkplain Class#getDeclaredFields() declared fields}: all fields defined by the
   * class but not inherited fields.
   *
   * @see Class#getDeclaredFields()
   * @see Field#get(Object)
   * @see Field#set(Object, Object)
   */
  ACCESS_DECLARED_FIELDS,

  /**
   * A category that defines public {@linkplain Constructor constructors} can
   * be invoked.
   *
   * @see Class#getConstructors()
   * @see ExecutableMode#INVOKE
   */
  INVOKE_PUBLIC_CONSTRUCTORS,

  /**
   * A category that defines {@linkplain Class#getDeclaredConstructors() all
   * constructors} can be invoked.
   *
   * @see Class#getDeclaredConstructors()
   * @see ExecutableMode#INVOKE
   */
  INVOKE_DECLARED_CONSTRUCTORS,

  /**
   * A category that defines public {@linkplain Method methods}, including
   * inherited ones, can be invoked.
   *
   * @see Class#getMethods()
   * @see ExecutableMode#INVOKE
   */
  INVOKE_PUBLIC_METHODS,

  /**
   * A category that defines {@linkplain Class#getDeclaredMethods() all
   * methods}, excluding inherited ones, can be invoked.
   *
   * @see Class#getDeclaredMethods()
   * @see ExecutableMode#INVOKE
   */
  INVOKE_DECLARED_METHODS,

  /**
   * A category that represents the need for
   * {@link sun.misc.Unsafe#allocateInstance(Class) unsafe allocation}
   * for this type.
   *
   */
  UNSAFE_ALLOCATED

}
