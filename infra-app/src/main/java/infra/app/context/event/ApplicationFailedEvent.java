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

package infra.app.context.event;

import org.jspecify.annotations.Nullable;

import infra.app.Application;
import infra.app.ApplicationArguments;
import infra.context.ConfigurableApplicationContext;

/**
 * Event published by a {@link Application} when it fails to start.
 *
 * @author Dave Syer
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see ApplicationReadyEvent
 * @since 1.0
 */
@SuppressWarnings("serial")
public class ApplicationFailedEvent extends ApplicationStartupEvent {

  private final Throwable exception;

  private final @Nullable ConfigurableApplicationContext context;

  /**
   * Create a new {@link ApplicationFailedEvent} instance.
   *
   * @param application the current application
   * @param args the arguments the application was running with
   * @param context the context that was being created (maybe null)
   * @param exception the exception that caused the error
   */
  public ApplicationFailedEvent(Application application, ApplicationArguments args,
          @Nullable ConfigurableApplicationContext context, Throwable exception) {
    super(application, args);
    this.context = context;
    this.exception = exception;
  }

  /**
   * Return the application context.
   *
   * @return the context or {@code null}
   */
  public @Nullable ConfigurableApplicationContext getApplicationContext() {
    return this.context;
  }

  /**
   * Return the exception that caused the failure.
   *
   * @return the exception
   */
  public Throwable getException() {
    return this.exception;
  }

}
