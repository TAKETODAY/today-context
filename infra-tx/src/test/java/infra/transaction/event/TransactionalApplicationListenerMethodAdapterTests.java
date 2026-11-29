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

package infra.transaction.event;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;

import infra.context.PayloadApplicationEvent;
import infra.context.event.ApplicationListenerMethodAdapter;
import infra.context.event.EventListener;
import infra.core.ResolvableType;
import infra.core.annotation.AnnotatedElementUtils;
import infra.scheduling.annotation.Async;
import infra.transaction.annotation.Propagation;
import infra.transaction.annotation.RestrictedTransactionalEventListenerFactory;
import infra.transaction.annotation.Transactional;
import infra.transaction.support.TransactionSynchronization;
import infra.transaction.support.TransactionSynchronizationManager;
import infra.util.ClassUtils;
import infra.util.ReflectionUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.assertj.core.api.Assertions.assertThatRuntimeException;

/**
 * @author Stephane Nicoll
 * @author Juergen Hoeller
 * @author Oliver Drotbohm
 */
class TransactionalApplicationListenerMethodAdapterTests {

  @Test
  void rejectsAnOrdinaryEventListener() throws NoSuchMethodException {
    var method = SampleEvents.class.getMethod("ordinaryListener", String.class);

    assertThatIllegalStateException().isThrownBy(() -> createTestInstance(method))
            .withMessageContaining("No TransactionalEventListener annotation found", "ordinaryListener");
  }

  @Test
  void onlyInvokesFallbackListenersOutsideATransaction() throws NoSuchMethodException {
    var target = new SampleEvents();
    var event = new PayloadApplicationEvent<>(this, "outside transaction");

    var defaultMethod = SampleEvents.class.getMethod("defaultPhase", String.class);
    createTestInstance(defaultMethod, target).onApplicationEvent(event);
    assertThat(target.received).isNull();

    var fallbackMethod = SampleEvents.class.getMethod("rollbackFallback", String.class);
    createTestInstance(fallbackMethod, target).onApplicationEvent(event);
    assertThat(target.received).isEqualTo("outside transaction");
  }

  @Test
  void defaultPhase() {
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "defaultPhase", String.class);
    assertPhase(m, TransactionPhase.AFTER_COMMIT);
  }

  @Test
  void phaseSet() {
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "phaseSet", String.class);
    assertPhase(m, TransactionPhase.AFTER_ROLLBACK);
  }

  @Test
  void phaseAndClassesSet() {
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "phaseAndClassesSet");
    assertPhase(m, TransactionPhase.AFTER_COMPLETION);
    supportsEventType(true, m, createGenericEventType(String.class));
    supportsEventType(true, m, createGenericEventType(Integer.class));
    supportsEventType(false, m, createGenericEventType(Double.class));
  }

  @Test
  void valueSet() {
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "valueSet");
    assertPhase(m, TransactionPhase.AFTER_COMMIT);
    supportsEventType(true, m, createGenericEventType(String.class));
    supportsEventType(false, m, createGenericEventType(Double.class));
  }

  @Test
  void invokesCompletionCallbackOnSuccess() {
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "defaultPhase", String.class);
    CapturingSynchronizationCallback callback = new CapturingSynchronizationCallback();
    PayloadApplicationEvent<Object> event = new PayloadApplicationEvent<>(this, new Object());

    TransactionalApplicationListenerMethodAdapter adapter = createTestInstance(m);
    adapter.addCallback(callback);
    runInTransaction(() -> adapter.onApplicationEvent(event));

    assertThat(callback.preEvent).isEqualTo(event);
    assertThat(callback.postEvent).isEqualTo(event);
    assertThat(callback.ex).isNull();
    assertThat(adapter.getTransactionPhase()).isEqualTo(TransactionPhase.AFTER_COMMIT);
    assertThat(adapter.getListenerId()).endsWith("SampleEvents.defaultPhase(java.lang.String)");
  }

  @Test
  void invokesExceptionHandlerOnException() {
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "throwing", String.class);
    CapturingSynchronizationCallback callback = new CapturingSynchronizationCallback();
    PayloadApplicationEvent<String> event = new PayloadApplicationEvent<>(this, "event");

    TransactionalApplicationListenerMethodAdapter adapter = createTestInstance(m);
    adapter.addCallback(callback);

    assertThatRuntimeException()
            .isThrownBy(() -> runInTransaction(() -> adapter.onApplicationEvent(event)))
            .withMessage("event");

    assertThat(callback.preEvent).isEqualTo(event);
    assertThat(callback.postEvent).isEqualTo(event);
    assertThat(callback.ex).isInstanceOf(RuntimeException.class);
    assertThat(callback.ex.getMessage()).isEqualTo("event");
    assertThat(adapter.getTransactionPhase()).isEqualTo(TransactionPhase.BEFORE_COMMIT);
    assertThat(adapter.getListenerId()).isEqualTo(ClassUtils.getQualifiedMethodName(m) + "(java.lang.String)");
  }

  @Test
  void usesAnnotatedIdentifier() {
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "identified", String.class);
    CapturingSynchronizationCallback callback = new CapturingSynchronizationCallback();
    PayloadApplicationEvent<String> event = new PayloadApplicationEvent<>(this, "event");

    TransactionalApplicationListenerMethodAdapter adapter = createTestInstance(m);
    adapter.addCallback(callback);
    runInTransaction(() -> adapter.onApplicationEvent(event));

    assertThat(callback.preEvent).isEqualTo(event);
    assertThat(callback.postEvent).isEqualTo(event);
    assertThat(callback.ex).isNull();
    assertThat(adapter.getTransactionPhase()).isEqualTo(TransactionPhase.AFTER_COMMIT);
    assertThat(adapter.getListenerId()).endsWith("identifier");
  }

  @Test
  void withTransactionalAnnotation() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "withTransactionalAnnotation", String.class);
    assertThatIllegalStateException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.class, m));
  }

  @Test
  void withTransactionalRequiresNewAnnotation() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "withTransactionalRequiresNewAnnotation", String.class);
    assertThatNoException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.class, m));
  }

  @Test
  void withTransactionalNotSupportedAnnotation() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "withTransactionalNotSupportedAnnotation", String.class);
    assertThatNoException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.class, m));
  }

  @Test
  void withAsyncTransactionalAnnotation() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "withAsyncTransactionalAnnotation", String.class);
    assertThatNoException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.class, m));
  }

  @Test
  void withTransactionalAnnotationBeforeCommit() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.class, "withTransactionalAnnotationBeforeCommit", String.class);
    assertThatNoException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.class, m));
  }

  @Test
  void withTransactionalAnnotationOnEnclosingClass() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.SampleEventsWithTransactionalAnnotation.class, "defaultPhase", String.class);
    assertThatIllegalStateException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.SampleEventsWithTransactionalAnnotation.class, m));
  }

  @Test
  void withTransactionalRequiresNewAnnotationAndTransactionalAnnotationOnEnclosingClass() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.SampleEventsWithTransactionalAnnotation.class, "withTransactionalRequiresNewAnnotation", String.class);
    assertThatNoException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.SampleEventsWithTransactionalAnnotation.class, m));
  }

  @Test
  void withTransactionalNotSupportedAnnotationAndTransactionalAnnotationOnEnclosingClass() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.SampleEventsWithTransactionalAnnotation.class, "withTransactionalNotSupportedAnnotation", String.class);
    assertThatNoException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.SampleEventsWithTransactionalAnnotation.class, m));
  }

  @Test
  void withAsyncTransactionalAnnotationAndTransactionalAnnotationOnEnclosingClass() {
    RestrictedTransactionalEventListenerFactory factory = new RestrictedTransactionalEventListenerFactory();
    Method m = ReflectionUtils.findMethod(SampleEvents.SampleEventsWithTransactionalAnnotation.class, "withAsyncTransactionalAnnotation", String.class);
    assertThatNoException().isThrownBy(() -> factory.createApplicationListener("test", SampleEvents.SampleEventsWithTransactionalAnnotation.class, m));
  }

  private static void assertPhase(Method method, TransactionPhase expected) {
    assertThat(method).as("Method is required").isNotNull();
    TransactionalEventListener annotation =
            AnnotatedElementUtils.findMergedAnnotation(method, TransactionalEventListener.class);
    assertThat(annotation.phase()).as("Wrong phase for '" + method + "'").isEqualTo(expected);
  }

  private static void supportsEventType(boolean match, Method method, ResolvableType eventType) {
    ApplicationListenerMethodAdapter adapter = createTestInstance(method);
    assertThat(adapter.supportsEventType(eventType)).as("Wrong match for event '" + eventType + "' on " + method).isEqualTo(match);
  }

  private static TransactionalApplicationListenerMethodAdapter createTestInstance(Method m) {
    return createTestInstance(m, new SampleEvents());
  }

  private static TransactionalApplicationListenerMethodAdapter createTestInstance(Method m, SampleEvents target) {
    return new TransactionalApplicationListenerMethodAdapter("test", SampleEvents.class, m) {
      @Override
      protected Object getTargetBean() {
        return target;
      }
    };
  }

  private static ResolvableType createGenericEventType(Class<?> payloadType) {
    return ResolvableType.forClassWithGenerics(PayloadApplicationEvent.class, payloadType);
  }

  private static void runInTransaction(Runnable runnable) {
    TransactionSynchronizationManager.setActualTransactionActive(true);
    TransactionSynchronizationManager.initSynchronization();
    try {
      runnable.run();
      TransactionSynchronizationManager.getSynchronizations().forEach(it -> {
        it.beforeCommit(false);
        it.afterCommit();
        it.afterCompletion(TransactionSynchronization.STATUS_COMMITTED);
      });
    }
    finally {
      TransactionSynchronizationManager.clearSynchronization();
      TransactionSynchronizationManager.setActualTransactionActive(false);
    }
  }

  static class SampleEvents {

    private String received;

    @EventListener
    public void ordinaryListener(String data) {
      this.received = data;
    }

    @TransactionalEventListener
    public void defaultPhase(String data) {
      this.received = data;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK, fallbackExecution = true)
    public void rollbackFallback(String data) {
      this.received = data;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_ROLLBACK)
    public void phaseSet(String data) {
    }

    @TransactionalEventListener(event = { String.class, Integer.class },
            phase = TransactionPhase.AFTER_COMPLETION)
    public void phaseAndClassesSet() {
    }

    @TransactionalEventListener(String.class)
    public void valueSet() {
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void throwing(String data) {
      throw new RuntimeException(data);
    }

    @TransactionalEventListener(id = "identifier")
    public void identified(String data) {
    }

    @TransactionalEventListener
    @Transactional
    public void withTransactionalAnnotation(String data) {
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void withTransactionalRequiresNewAnnotation(String data) {
    }

    @TransactionalEventListener
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    public void withTransactionalNotSupportedAnnotation(String data) {
    }

    @TransactionalEventListener
    @Async
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void withAsyncTransactionalAnnotation(String data) {
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    @Transactional
    public void withTransactionalAnnotationBeforeCommit(String data) {
    }

    @Transactional
    static class SampleEventsWithTransactionalAnnotation {

      @TransactionalEventListener
      public void defaultPhase(String data) {
      }

      @TransactionalEventListener
      @Transactional(propagation = Propagation.REQUIRES_NEW)
      public void withTransactionalRequiresNewAnnotation(String data) {
      }

      @TransactionalEventListener
      @Transactional(propagation = Propagation.NOT_SUPPORTED)
      public void withTransactionalNotSupportedAnnotation(String data) {
      }

      @TransactionalEventListener
      @Async
      @Transactional(propagation = Propagation.REQUIRES_NEW)
      public void withAsyncTransactionalAnnotation(String data) {
      }
    }
  }

}
