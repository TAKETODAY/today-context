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

package infra.web.context;

import org.jspecify.annotations.Nullable;

import infra.context.ConfigurableWebEnvironment;
import infra.core.env.Environment;
import infra.core.env.PropertySources;
import infra.core.env.StandardEnvironment;

/**
 * Standard {@link Environment} for MVC and reactive Web applications.
 * New instances default to MVC mode.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class StandardWebEnvironment extends StandardEnvironment implements ConfigurableWebEnvironment {

  private @Nullable Boolean reactive;

  public StandardWebEnvironment() {
    super();
  }

  protected StandardWebEnvironment(PropertySources propertySources) {
    super(propertySources);
  }

  @Override
  public boolean isReactive() {
    return Boolean.TRUE.equals(this.reactive);
  }

  @Override
  public void setReactive(boolean reactive) {
    Boolean current = this.reactive;
    if (current != null && current != reactive) {
      throw new IllegalStateException("Web environment reactive mode has already been set to " + current);
    }
    this.reactive = reactive;
  }

}
