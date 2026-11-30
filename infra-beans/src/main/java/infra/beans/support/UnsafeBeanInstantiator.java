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

import org.jspecify.annotations.Nullable;

import infra.beans.BeanInstantiationException;
import infra.util.Assert;

final class UnsafeBeanInstantiator extends BeanInstantiator {

  private final Class<?> type;

  public UnsafeBeanInstantiator(Class<?> type) {
    Assert.notNull(type, "type is required");
    this.type = type;
  }

  @Override
  protected Object doInstantiate(@Nullable Object @Nullable [] args) throws Exception {
    try {
      return UnsafeUtils.allocateInstance(this.type);
    }
    catch (InstantiationException e) {
      throw new BeanInstantiationException(type, "unsafe cannot allocate instance", e);
    }
  }

}
