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

package infra.beans.support;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Field;

import infra.beans.BeanInstantiationException;

abstract class UnsafeUtils {

  private static final MethodHandle ALLOCATE_INSTANCE = createAllocateInstance();

  private static MethodHandle createAllocateInstance() {
    try {
      Class<?> unsafeClass = Class.forName("sun.misc.Unsafe");
      Field f = unsafeClass.getDeclaredField("theUnsafe");
      f.setAccessible(true);
      Object unsafe = f.get(null);
      return MethodHandles.lookup()
              .findVirtual(unsafeClass, "allocateInstance", MethodType.methodType(Object.class, Class.class))
              .bindTo(unsafe);
    }
    catch (ReflectiveOperationException ex) {
      throw new BeanInstantiationException(null, ex);
    }
  }

  /**
   * Allocate an instance of the given type without invoking its constructor.
   *
   * @param type the type to allocate
   * @return the allocated instance
   * @throws InstantiationException if the type cannot be instantiated
   */
  public static Object allocateInstance(Class<?> type) throws InstantiationException {
    try {
      return ALLOCATE_INSTANCE.invokeExact(type);
    }
    catch (InstantiationException ex) {
      throw ex;
    }
    catch (Throwable ex) {
      throw new BeanInstantiationException(type, "unsafe cannot allocate instance", ex);
    }
  }

}
