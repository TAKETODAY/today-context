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

package infra.test.context.runner;

import java.util.function.Supplier;

import infra.context.ConfigurableApplicationContext;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.test.context.assertj.AssertableApplicationContext;

/**
 * An {@link AbstractApplicationContextRunner ApplicationContext runner} for a standard,
 * non-web environment {@link ConfigurableApplicationContext}.
 * <p>
 * See {@link AbstractApplicationContextRunner} for details.
 *
 * @author Stephane Nicoll
 * @author Andy Wilkinson
 * @author Phillip Webb
 * @since 1.0
 */
public class ApplicationContextRunner extends AbstractApplicationContextRunner<ApplicationContextRunner,
        ConfigurableApplicationContext, AssertableApplicationContext> {

  /**
   * Create a new {@link ApplicationContextRunner} instance using an
   * {@link AnnotationConfigApplicationContext} as the underlying source.
   */
  public ApplicationContextRunner() {
    this(AnnotationConfigApplicationContext::new);
  }

  /**
   * Create a new {@link ApplicationContextRunner} instance using the specified
   * {@code contextFactory} as the underlying source.
   *
   * @param contextFactory a supplier that returns a new instance on each call
   */
  public ApplicationContextRunner(Supplier<ConfigurableApplicationContext> contextFactory) {
    super(contextFactory, ApplicationContextRunner::new);
  }

  private ApplicationContextRunner(RunnerConfiguration<ConfigurableApplicationContext> runnerConfiguration) {
    super(runnerConfiguration, ApplicationContextRunner::new);
  }

  public static ApplicationContextRunner forDefault() {
    return new ApplicationContextRunner();
  }

  public static ApplicationContextRunner forProvider(Supplier<ConfigurableApplicationContext> contextFactory) {
    return new ApplicationContextRunner(contextFactory);
  }

}
