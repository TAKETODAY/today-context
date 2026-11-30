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

package infra.test.context.configuration.interfaces;

import java.util.List;

import infra.test.context.BootstrapWith;
import infra.test.context.ContextCustomizer;
import infra.test.context.ContextCustomizerFactory;
import infra.test.context.support.DefaultTestContextBootstrapper;

import static java.util.Collections.singletonList;

/**
 * @author Sam Brannen
 * @author Phillip Webb
 * @since 1.0
 */
@BootstrapWith(BootstrapWithTestInterface.CustomTestContextBootstrapper.class)
interface BootstrapWithTestInterface {

  static class CustomTestContextBootstrapper extends DefaultTestContextBootstrapper {

    @Override
    protected List<ContextCustomizerFactory> getContextCustomizerFactories() {
      return singletonList(
              (ContextCustomizerFactory) (testClass, configAttributes) -> (ContextCustomizer) (context,
                      mergedConfig) -> context.getBeanFactory().registerSingleton("foo", "foo"));
    }
  }

}
