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

package infra.app;

import org.awaitility.Awaitility;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;

import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.CountDownLatch;

import infra.beans.factory.BeanCreationException;
import infra.beans.factory.InitializingBean;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.beans.factory.support.StandardBeanFactory;
import infra.context.BootstrapContext;
import infra.context.ConfigurableApplicationContext;
import infra.context.event.ContextClosedEvent;
import infra.context.support.AbstractApplicationContext;
import infra.context.support.GenericApplicationContext;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ApplicationShutdownHookTests {

  @Test
  void shutdownHookIsNotAddedUntilContextIsRegistered() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    shutdownHook.enableShutdownHookAddition();
    assertThat(shutdownHook.isRuntimeShutdownHookAdded()).isFalse();
    ConfigurableApplicationContext context = new GenericApplicationContext();
    shutdownHook.registerApplicationContext(context);
    assertThat(shutdownHook.isRuntimeShutdownHookAdded()).isTrue();
  }

  @Test
  void shutdownHookIsNotAddedUntilHandlerIsRegistered() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    shutdownHook.enableShutdownHookAddition();
    assertThat(shutdownHook.isRuntimeShutdownHookAdded()).isFalse();
    shutdownHook.handlers.add(() -> {
    });
    assertThat(shutdownHook.isRuntimeShutdownHookAdded()).isTrue();
  }

  @Test
  void shutdownHookIsNotAddedUntilAdditionIsEnabled() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    shutdownHook.handlers.add(() -> {
    });
    assertThat(shutdownHook.isRuntimeShutdownHookAdded()).isFalse();
    shutdownHook.enableShutdownHookAddition();
    shutdownHook.handlers.add(() -> {
    });
    assertThat(shutdownHook.isRuntimeShutdownHookAdded()).isTrue();
  }

  @Test
  void runClosesContextsBeforeRunningHandlerActions() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    List<Object> finished = new CopyOnWriteArrayList<>();
    ConfigurableApplicationContext context = new TestApplicationContext(finished);
    shutdownHook.registerApplicationContext(context);
    context.refresh();
    Runnable handlerAction = new TestHandlerAction(finished);
    shutdownHook.handlers.add(handlerAction);
    shutdownHook.run();
    assertThat(finished).containsExactly(context, handlerAction);
  }

  @Test
  @Disabled
  void runWhenContextIsBeingClosedInAnotherThreadWaitsUntilContextIsInactive() throws InterruptedException {
    // This situation occurs in the Infra Tools IDE. It triggers a context close via
    // JMX and then stops the JVM. The two actions happen almost simultaneously
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    List<Object> finished = new CopyOnWriteArrayList<>();
    CountDownLatch closing = new CountDownLatch(1);
    CountDownLatch proceedWithClose = new CountDownLatch(1);
    ConfigurableApplicationContext context = new TestApplicationContext(finished, closing, proceedWithClose);
    shutdownHook.registerApplicationContext(context);
    context.refresh();
    Runnable handlerAction = new TestHandlerAction(finished);
    shutdownHook.handlers.add(handlerAction);
    Thread contextThread = new Thread(context::close);
    contextThread.start();
    // Wait for context thread to begin closing the context
    closing.await();
    Thread shutdownThread = new Thread(shutdownHook);
    shutdownThread.start();
    // Shutdown thread should start waiting for context to become inactive
    Awaitility.await().atMost(Duration.ofSeconds(30)).until(shutdownThread::getState, Thread.State.TERMINATED::equals);
    // Allow context thread to proceed, unblocking shutdown thread
    proceedWithClose.countDown();
    contextThread.join();
    shutdownThread.join();
    // Context should have been closed before handler action was run
    assertThat(finished).containsExactly(context, handlerAction);
  }

  @Test
  void waitsForAClosingContextBeforeRunningHandlers() {
    var shutdownHook = new TestApplicationShutdownHook();
    var context = mock(ConfigurableApplicationContext.class);
    shutdownHook.registerApplicationContext(context);
    shutdownHook.onApplicationEvent(new ContextClosedEvent(context));
    given(context.isActive()).willReturn(true, true, false);
    var action = mock(Runnable.class);
    shutdownHook.handlers.add(action);

    shutdownHook.run();

    InOrder ordered = inOrder(context, action);
    ordered.verify(context).isActive();
    ordered.verify(context).close();
    ordered.verify(context, times(2)).isActive();
    ordered.verify(action).run();
  }

  @Test
  void restoresInterruptStatusWhenWaitingForAContext() {
    var shutdownHook = new TestApplicationShutdownHook();
    var context = mock(ConfigurableApplicationContext.class);
    given(context.isActive()).willReturn(true);
    shutdownHook.registerApplicationContext(context);
    var action = mock(Runnable.class);
    shutdownHook.handlers.add(action);

    Thread.currentThread().interrupt();
    try {
      shutdownHook.run();
      assertThat(Thread.currentThread().isInterrupted()).isTrue();
    }
    finally {
      Thread.interrupted();
    }
    InOrder ordered = inOrder(context, action);
    ordered.verify(context).close();
    ordered.verify(action).run();
  }

  @Test
  void removedHandlersDoNotRunAndRunningHandlersResetsRegistrations() {
    var shutdownHook = new TestApplicationShutdownHook();
    var removed = mock(Runnable.class);
    var retained = mock(Runnable.class);
    var addedAfterReset = mock(Runnable.class);
    shutdownHook.handlers.add(removed);
    shutdownHook.handlers.add(retained);
    shutdownHook.handlers.add(retained);
    shutdownHook.handlers.remove(removed);

    shutdownHook.handlers.run();
    shutdownHook.handlers.add(addedAfterReset);
    shutdownHook.handlers.run();

    verifyNoInteractions(removed);
    InOrder ordered = inOrder(retained, addedAfterReset);
    ordered.verify(retained).run();
    ordered.verify(addedAfterReset).run();
    ordered.verifyNoMoreInteractions();
  }

  @Test
  void runDueToExitDuringRefreshWhenContextHasBeenClosedDoesNotDeadlock() {
    GenericApplicationContext context = new GenericApplicationContext();
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    shutdownHook.registerApplicationContext(context);
    context.registerBean(CloseContextAndExit.class, context, shutdownHook);
    context.refresh();
  }

  @Test
  void runWhenContextIsClosedDirectlyRunsHandlerActions() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    List<Object> finished = new CopyOnWriteArrayList<>();
    ConfigurableApplicationContext context = new TestApplicationContext(finished);
    shutdownHook.registerApplicationContext(context);
    context.refresh();
    context.close();
    Runnable handlerAction1 = new TestHandlerAction(finished);
    Runnable handlerAction2 = new TestHandlerAction(finished);
    shutdownHook.handlers.add(handlerAction1);
    shutdownHook.handlers.add(handlerAction2);
    shutdownHook.run();
    assertThat(finished).contains(handlerAction1, handlerAction2);
  }

  @Test
  void addHandlerActionWhenNullThrowsException() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    assertThatIllegalArgumentException().isThrownBy(() -> shutdownHook.handlers.add(null))
            .withMessage("Action is required");
  }

  @Test
  void addHandlerActionWhenShuttingDownThrowsException() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    shutdownHook.run();
    Runnable handlerAction = new TestHandlerAction(new ArrayList<>());
    assertThatIllegalStateException().isThrownBy(() -> shutdownHook.handlers.add(handlerAction))
            .withMessage("Shutdown in progress");
  }

  @Test
  void removeHandlerActionWhenNullThrowsException() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    assertThatIllegalArgumentException().isThrownBy(() -> shutdownHook.handlers.remove(null))
            .withMessage("Action is required");
  }

  @Test
  void removeHandlerActionWhenShuttingDownThrowsException() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    Runnable handlerAction = new TestHandlerAction(new ArrayList<>());
    shutdownHook.handlers.add(handlerAction);
    shutdownHook.run();
    assertThatIllegalStateException().isThrownBy(() -> shutdownHook.handlers.remove(handlerAction))
            .withMessage("Shutdown in progress");
  }

  @Test
  void failsWhenDeregisterActiveContext() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    ConfigurableApplicationContext context = new GenericApplicationContext();
    shutdownHook.registerApplicationContext(context);
    context.refresh();
    assertThatThrownBy(() -> shutdownHook.deregisterFailedApplicationContext(context))
            .isInstanceOf(IllegalStateException.class);
    assertThat(shutdownHook.isApplicationContextRegistered(context)).isTrue();
  }

  @Test
  void deregistersFailedContext() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    GenericApplicationContext context = new GenericApplicationContext();
    shutdownHook.registerApplicationContext(context);
    context.registerBean(FailingBean.class);
    assertThatThrownBy(context::refresh).isInstanceOf(BeanCreationException.class);
    assertThat(shutdownHook.isApplicationContextRegistered(context)).isTrue();
    shutdownHook.deregisterFailedApplicationContext(context);
    assertThat(shutdownHook.isApplicationContextRegistered(context)).isFalse();
  }

  @Test
  void handlersRunInDeterministicOrderFromLastRegisteredToFirst() {
    TestApplicationShutdownHook shutdownHook = new TestApplicationShutdownHook();
    Runnable r1 = mock(Runnable.class);
    Runnable r2 = mock(Runnable.class);
    Runnable r3 = mock(Runnable.class);
    shutdownHook.handlers.add(r2);
    shutdownHook.handlers.add(r1);
    shutdownHook.handlers.add(r3);
    shutdownHook.run();
    InOrder ordered = inOrder(r1, r2, r3);
    ordered.verify(r3).run();
    ordered.verify(r1).run();
    ordered.verify(r2).run();
    ordered.verifyNoMoreInteractions();
  }

  static class TestApplicationShutdownHook extends ApplicationShutdownHook {

    private boolean runtimeShutdownHookAdded;

    @Override
    protected void addRuntimeShutdownHook() {
      this.runtimeShutdownHookAdded = true;
    }

    boolean isRuntimeShutdownHookAdded() {
      return this.runtimeShutdownHookAdded;
    }

  }

  static class TestApplicationContext extends AbstractApplicationContext {

    private final StandardBeanFactory beanFactory = new StandardBeanFactory();

    private final List<Object> finished;

    private final CountDownLatch closing;

    private final CountDownLatch proceedWithClose;

    TestApplicationContext(List<Object> finished) {
      this(finished, null, null);
    }

    TestApplicationContext(List<Object> finished, CountDownLatch closing, CountDownLatch proceedWithClose) {
      this.finished = finished;
      this.closing = closing;
      this.proceedWithClose = proceedWithClose;
    }

    @Override
    protected void refreshBeanFactory() {
    }

    @Override
    protected void closeBeanFactory() {
    }

    @Override
    protected BootstrapContext createBootstrapContext() {
      return new BootstrapContext(beanFactory, this);
    }

    @Override
    protected void onClose() {
      if (this.closing != null) {
        this.closing.countDown();
      }
      if (this.proceedWithClose != null) {
        try {
          this.proceedWithClose.await();
        }
        catch (InterruptedException ex) {
          Thread.currentThread().interrupt();
        }
      }
      this.finished.add(this);
    }

    @Override
    public ConfigurableBeanFactory getBeanFactory() {
      return this.beanFactory;
    }

  }

  static class TestHandlerAction implements Runnable {

    private final List<Object> finished;

    TestHandlerAction(List<Object> finished) {
      this.finished = finished;
    }

    @Override
    public void run() {
      this.finished.add(this);
    }

  }

  static class CloseContextAndExit implements InitializingBean {

    private final ConfigurableApplicationContext context;

    private final Runnable shutdownHook;

    CloseContextAndExit(ConfigurableApplicationContext context, ApplicationShutdownHook shutdownHook) {
      this.context = context;
      this.shutdownHook = shutdownHook;
    }

    @Override
    public void afterPropertiesSet() throws Exception {
      this.context.close();
      // Simulate System.exit by running the hook on a separate thread and waiting
      // for it to complete
      Thread thread = new Thread(this.shutdownHook);
      thread.start();
      thread.join(15000);
      assertThat(thread.isAlive()).isFalse();
    }

  }

  static class FailingBean implements InitializingBean {

    @Override
    public void afterPropertiesSet() throws Exception {
      throw new IllegalArgumentException("test failure");
    }

  }

}
