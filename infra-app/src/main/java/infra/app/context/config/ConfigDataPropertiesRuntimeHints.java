/*
 * Copyright 2012-present the original author or authors.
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

package infra.app.context.config;

import org.jspecify.annotations.Nullable;

import infra.aot.hint.ExecutableMode;
import infra.aot.hint.RuntimeHints;
import infra.aot.hint.RuntimeHintsRegistrar;
import infra.context.properties.bind.BindableRuntimeHintsRegistrar;
import infra.util.ReflectionUtils;

/**
 * {@link RuntimeHintsRegistrar} for {@link ConfigDataProperties}.
 *
 * @author Moritz Halbritter
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ConfigDataPropertiesRuntimeHints implements RuntimeHintsRegistrar {

  @Override
  @SuppressWarnings("NullAway")
  public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
    BindableRuntimeHintsRegistrar.forTypes(ConfigDataProperties.class).registerHints(hints);
    hints.reflection()
            .registerMethod(ReflectionUtils.findMethod(ConfigDataLocation.class, "valueOf", String.class),
                    ExecutableMode.INVOKE);
  }

}
