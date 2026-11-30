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

package infra.test.context.event;

import org.jspecify.annotations.Nullable;

import infra.beans.factory.annotation.Autowired;
import infra.util.Assert;
import infra.test.context.junit.jupiter.InfraExtension;

/**
 * Holder class to expose the application events published during the execution
 * of a test in the form of a thread-bound {@link ApplicationEvents} object.
 *
 * <p>{@code ApplicationEvents} are registered in this holder and managed by
 * the {@link ApplicationEventsTestExecutionListener}.
 *
 * <p>Although this class is {@code public}, it is only intended for use within
 * the <em>TestContext Framework</em> or in the implementation of
 * third-party extensions. Test authors should therefore allow the current
 * instance of {@code ApplicationEvents} to be
 * {@link Autowired @Autowired}
 * into a field in the test class or injected via a parameter in test and
 * lifecycle methods when using JUnit Jupiter and the {@link
 * InfraExtension ApplicationExtension}.
 *
 * @author Sam Brannen
 * @author Oliver Drotbohm
 * @see ApplicationEvents
 * @see RecordApplicationEvents
 * @see ApplicationEventsTestExecutionListener
 * @since 1.0
 */
public abstract class ApplicationEventsHolder {

  private static final ThreadLocal<@Nullable DefaultApplicationEvents> applicationEvents = new InheritableThreadLocal<>();

  private ApplicationEventsHolder() {
    // no-op to prevent instantiation of this holder class
  }

  /**
   * Get the {@link ApplicationEvents} for the current thread.
   *
   * @return the current {@code ApplicationEvents}, or {@code null} if not registered
   */
  public static @Nullable ApplicationEvents getApplicationEvents() {
    return applicationEvents.get();
  }

  /**
   * Get the {@link ApplicationEvents} for the current thread.
   *
   * @return the current {@code ApplicationEvents}
   * @throws IllegalStateException if an instance of {@code ApplicationEvents}
   * has not been registered for the current thread
   */
  public static ApplicationEvents getRequiredApplicationEvents() {
    ApplicationEvents events = applicationEvents.get();
    Assert.state(events != null, "Failed to retrieve ApplicationEvents for the current thread. " +
            "Ensure that your test class is annotated with @RecordApplicationEvents " +
            "and that the ApplicationEventsTestExecutionListener is registered.");
    return events;
  }

  /**
   * Register a new {@link DefaultApplicationEvents} instance to be used for the
   * current thread, if necessary.
   * <p>If {@link #registerApplicationEvents()} has already been called for the
   * current thread, this method does not do anything.
   */
  static void registerApplicationEventsIfNecessary() {
    if (getApplicationEvents() == null) {
      registerApplicationEvents();
    }
  }

  /**
   * Register a new {@link DefaultApplicationEvents} instance to be used for the
   * current thread.
   */
  static void registerApplicationEvents() {
    applicationEvents.set(new DefaultApplicationEvents());
  }

  /**
   * Remove the registration of the {@link ApplicationEvents} for the current thread.
   */
  static void unregisterApplicationEvents() {
    applicationEvents.remove();
  }

}
