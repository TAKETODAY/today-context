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

package infra.reflect;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Method;

/**
 * @author TODAY 2021/1/7 17:43
 * @since 1.0
 */
final class MethodAccessorSetterMethod implements SetterMethod {
  private final MethodInvoker accessor;

  MethodAccessorSetterMethod(MethodInvoker accessor) {
    this.accessor = accessor;
  }

  @Override
  public void set(Object obj, @Nullable Object value) {
    accessor.invoke(obj, new Object[] { value });
  }

  @Override
  public Method getWriteMethod() {
    return accessor.getMethod();
  }

}
