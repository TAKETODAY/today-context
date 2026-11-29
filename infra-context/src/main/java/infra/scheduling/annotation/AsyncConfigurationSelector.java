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

package infra.scheduling.annotation;

import org.jspecify.annotations.Nullable;

import infra.context.annotation.AdviceMode;
import infra.context.annotation.AdviceModeImportSelector;

/**
 * Selects which implementation of {@link AbstractAsyncConfiguration} should
 * be used based on the value of {@link EnableAsync#mode} on the importing
 * {@code @Configuration} class.
 *
 * @author Chris Beams
 * @author Juergen Hoeller
 * @see EnableAsync
 * @see ProxyAsyncConfiguration
 * @since 1.0
 */
public class AsyncConfigurationSelector extends AdviceModeImportSelector<EnableAsync> {

  private static final String ASYNC_EXECUTION_ASPECT_CONFIGURATION_CLASS_NAME =
          "infra.scheduling.aspectj.AspectJAsyncConfiguration";

  /**
   * Returns {@link ProxyAsyncConfiguration} or {@code AspectJAsyncConfiguration}
   * for {@code PROXY} and {@code ASPECTJ} values of {@link EnableAsync#mode()},
   * respectively.
   */
  @Override
  public String @Nullable [] selectImports(AdviceMode adviceMode) {
    return switch (adviceMode) {
      case PROXY -> new String[] { ProxyAsyncConfiguration.class.getName() };
      case ASPECTJ -> new String[] { ASYNC_EXECUTION_ASPECT_CONFIGURATION_CLASS_NAME };
    };
  }

}
