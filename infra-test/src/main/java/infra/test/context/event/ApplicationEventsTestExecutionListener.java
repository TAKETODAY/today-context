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

import java.io.Serializable;
import java.util.function.Supplier;

import infra.beans.factory.annotation.Autowired;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.context.ApplicationContext;
import infra.context.support.AbstractApplicationContext;
import infra.core.Conventions;
import infra.util.Assert;
import infra.test.context.TestContext;
import infra.test.context.TestContextAnnotationUtils;
import infra.test.context.support.AbstractTestExecutionListener;

/**
 * {@code TestExecutionListener} which provides support for {@link ApplicationEvents}.
 *
 * <p>This listener manages the registration of {@code ApplicationEvents} for the
 * current thread at various points within the test execution lifecycle and makes
 * the current instance of {@code ApplicationEvents} available to tests via an
 * {@link Autowired @Autowired}
 * field in the test class.
 *
 * <p>If the test class is not annotated or meta-annotated with
 * {@link RecordApplicationEvents @RecordApplicationEvents}, this listener
 * effectively does nothing.
 *
 * @author Sam Brannen
 * @see ApplicationEvents
 * @see ApplicationEventsHolder
 * @since 1.0
 */
public class ApplicationEventsTestExecutionListener extends AbstractTestExecutionListener {

  /**
   * The {@link #getOrder() order} value for this listener: {@value}.
   */
  public static final int ORDER = 1800;

  /**
   * Attribute name for a {@link TestContext} attribute which indicates
   * whether the test class for the given test context is annotated with
   * {@link RecordApplicationEvents @RecordApplicationEvents}.
   * <p>Permissible values include {@link Boolean#TRUE} and {@link Boolean#FALSE}.
   */
  private static final String RECORD_APPLICATION_EVENTS = Conventions.getQualifiedAttributeName(
          ApplicationEventsTestExecutionListener.class, "recordApplicationEvents");

  private static final Object applicationEventsMonitor = new Object();

  /**
   * Returns {@value #ORDER}, which ensures that the {@code ApplicationEventsTestExecutionListener}
   * is ordered after the
   * {@link infra.test.context.support.DirtiesContextBeforeModesTestExecutionListener
   * DirtiesContextBeforeModesTestExecutionListener} and before the
   * {@link infra.test.context.bean.override.BeanOverrideTestExecutionListener
   * BeanOverrideTestExecutionListener} and the
   * {@link infra.test.context.support.DependencyInjectionTestExecutionListener
   * DependencyInjectionTestExecutionListener}.
   */
  @Override
  public final int getOrder() {
    return ORDER;
  }

  @Override
  public void prepareTestInstance(TestContext testContext) throws Exception {
    if (recordApplicationEvents(testContext)) {
      registerListenerAndResolvableDependencyIfNecessary(testContext.getApplicationContext());
      ApplicationEventsHolder.registerApplicationEvents();
    }
  }

  @Override
  public void beforeTestMethod(TestContext testContext) throws Exception {
    if (recordApplicationEvents(testContext)) {
      // Register a new ApplicationEvents instance for the current thread
      // in case the test instance is shared -- for example, in TestNG or
      // JUnit Jupiter with @TestInstance(PER_CLASS) semantics.
      ApplicationEventsHolder.registerApplicationEventsIfNecessary();
    }
  }

  @Override
  public void afterTestMethod(TestContext testContext) throws Exception {
    if (recordApplicationEvents(testContext)) {
      ApplicationEventsHolder.unregisterApplicationEvents();
    }
  }

  private boolean recordApplicationEvents(TestContext testContext) {
    return testContext.computeAttribute(RECORD_APPLICATION_EVENTS, name ->
            TestContextAnnotationUtils.hasAnnotation(testContext.getTestClass(), RecordApplicationEvents.class));
  }

  private void registerListenerAndResolvableDependencyIfNecessary(ApplicationContext applicationContext) {
    Assert.isInstanceOf(AbstractApplicationContext.class, applicationContext,
            "The ApplicationContext for the test must be an AbstractApplicationContext");
    AbstractApplicationContext aac = (AbstractApplicationContext) applicationContext;
    // Synchronize to avoid race condition in parallel test execution
    synchronized(applicationEventsMonitor) {
      boolean notAlreadyRegistered = aac.getApplicationListeners().stream()
              .map(Object::getClass)
              .noneMatch(ApplicationEventsApplicationListener.class::equals);
      if (notAlreadyRegistered) {
        // Register a new ApplicationEventsApplicationListener.
        aac.addApplicationListener(new ApplicationEventsApplicationListener());

        // Register ApplicationEvents as a resolvable dependency for @Autowired support in test classes.
        ConfigurableBeanFactory beanFactory = aac.getBeanFactory();
        beanFactory.registerResolvableDependency(ApplicationEvents.class, new ApplicationEventsObjectFactory());
      }
    }
  }

  /**
   * Factory that exposes the current {@link ApplicationEvents} object on demand.
   */
  @SuppressWarnings("serial")
  private static final class ApplicationEventsObjectFactory implements Supplier<ApplicationEvents>, Serializable {

    @Override
    public ApplicationEvents get() {
      return ApplicationEventsHolder.getRequiredApplicationEvents();
    }

    @Override
    public String toString() {
      return "Current ApplicationEvents";
    }
  }

}
