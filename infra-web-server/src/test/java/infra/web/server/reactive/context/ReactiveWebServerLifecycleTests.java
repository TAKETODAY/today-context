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

package infra.web.server.reactive.context;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import infra.beans.factory.BeanCreationException;
import infra.beans.factory.support.RootBeanDefinition;
import infra.context.ApplicationContextException;
import infra.context.ApplicationEvent;
import infra.context.ApplicationListener;
import infra.context.availability.AvailabilityChangeEvent;
import infra.context.availability.ReadinessState;
import infra.context.event.ContextClosedEvent;
import infra.context.event.ContextRefreshedEvent;
import infra.core.env.ConfigurableEnvironment;
import infra.http.reactive.server.HttpHandler;
import infra.http.reactive.server.ServerHttpRequest;
import infra.http.reactive.server.ServerHttpResponse;
import infra.web.context.StandardWebEnvironment;
import infra.web.server.MissingWebServerFactoryBeanException;
import infra.web.server.WebServer;
import infra.web.server.WebServerException;
import infra.web.server.context.GenericWebServerApplicationContext;
import infra.web.server.context.ServerPortInfoApplicationContextInitializer;
import infra.web.server.context.WebServerInitializedEvent;
import infra.web.server.reactive.MockReactiveWebServerFactory;
import infra.web.server.reactive.ReactiveWebServerFactory;
import reactor.core.publisher.Mono;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;

/**
 * Tests for reactive servers managed by {@link GenericWebServerApplicationContext}.
 *
 * @author Andy Wilkinson
 */
class ReactiveWebServerLifecycleTests {

  private final GenericWebServerApplicationContext context = new GenericWebServerApplicationContext();

  ReactiveWebServerLifecycleTests() {
    var environment = new StandardWebEnvironment();
    environment.setReactive(true);
    this.context.setEnvironment(environment);
  }

  @AfterEach
  void cleanUp() {
    this.context.close();
  }

  @Test
  void whenThereIsNoWebServerFactoryBeanThenContextRefreshWillFail() {
    assertThatExceptionOfType(ApplicationContextException.class)
            .isThrownBy(this.context::refresh)
            .havingCause()
            .isInstanceOf(MissingWebServerFactoryBeanException.class)
            .withMessageContaining(
                    "Unable to start GenericWebServerApplicationContext due to missing ReactiveWebServerFactory bean");
  }

  @Test
  void whenThereIsNoHttpHandlerBeanThenContextRefreshWillFail() {
    addWebServerFactoryBean();
    assertThatExceptionOfType(ApplicationContextException.class)
            .isThrownBy(this.context::refresh)
            .havingCause()
            .isInstanceOf(ApplicationContextException.class)
            .withMessageContaining("missing HttpHandler bean");
  }

  @Test
  void whenThereAreMultipleWebServerFactoryBeansThenContextRefreshWillFail() {
    addWebServerFactoryBean();
    addWebServerFactoryBean("anotherWebServerFactory");
    assertThatExceptionOfType(ApplicationContextException.class)
            .isThrownBy(this.context::refresh)
            .havingCause()
            .isInstanceOf(ApplicationContextException.class)
            .withMessageContaining(
                    "multiple ReactiveWebServerFactory beans");
  }

  @Test
  void whenThereAreMultipleHttpHandlerBeansThenContextRefreshWillFail() {
    addWebServerFactoryBean();
    addHttpHandlerBean("httpHandler1");
    addHttpHandlerBean("httpHandler2");
    assertThatExceptionOfType(ApplicationContextException.class)
            .isThrownBy(this.context::refresh)
            .havingCause()
            .isInstanceOf(ApplicationContextException.class)
            .withMessageContaining(
                    "multiple HttpHandler beans");
  }

  @Test
  void whenContextIsRefreshedThenWebServerInitializedEventIsPublished() {
    addWebServerFactoryBean();
    addHttpHandlerBean();
    TestApplicationListener listener = new TestApplicationListener();
    this.context.addApplicationListener(listener);
    this.context.refresh();
    List<ApplicationEvent> events = listener.receivedEvents();
    assertThat(events).hasSize(2).extracting("class").containsExactly(WebServerInitializedEvent.class,
            ContextRefreshedEvent.class);
    WebServerInitializedEvent initializedEvent = (WebServerInitializedEvent) events.get(0);
    assertThat(initializedEvent.getWebServer()).isSameAs(this.context.getWebServer());
    assertThat(initializedEvent.getWebServer().getPort()).isGreaterThanOrEqualTo(0);
    assertThat(initializedEvent.getApplicationContext()).isSameAs(this.context);
  }

  @Test
  void whenContextIsRefreshedThenLocalServerPortIsAvailableFromTheEnvironment() {
    addWebServerFactoryBean();
    addHttpHandlerBean();
    new ServerPortInfoApplicationContextInitializer().initialize(this.context);
    this.context.refresh();
    ConfigurableEnvironment environment = this.context.getEnvironment();
    assertThat(environment.containsProperty("local.server.port")).isTrue();
    assertThat(environment.getProperty("local.server.port")).isEqualTo("8080");
  }

  @Test
  void resolvesHttpHandlerAfterServerCreationAndBeforeServerStart() {
    AtomicInteger creations = new AtomicInteger();
    WebServer webServer = mock(WebServer.class);
    this.context.getBeanFactory().registerSingleton("webServerFactory", (ReactiveWebServerFactory) handler -> {
      assertThat(creations).hasValue(0);
      return webServer;
    });
    this.context.registerBean("httpHandler", HttpHandler.class, () -> {
      creations.incrementAndGet();
      return (request, response) -> Mono.empty();
    });
    this.context.getBeanFactory().getBeanDefinition("httpHandler").setLazyInit(true);
    willAnswer(invocation -> {
      assertThat(creations).hasValue(1);
      return null;
    }).given(webServer).start();

    this.context.refresh();

    then(webServer).should().start();
  }

  @Test
  void whenFactoryIsLazyThenFirstRequestInitializesAndInvokesHttpHandler() {
    addWebServerFactoryBean();
    this.context.getBeanFactory().getBeanDefinition("webServerFactory").setLazyInit(true);
    ServerHttpRequest request = mock(ServerHttpRequest.class);
    ServerHttpResponse response = mock(ServerHttpResponse.class);
    HttpHandler target = mock(HttpHandler.class);
    given(target.handle(request, response)).willReturn(Mono.empty());
    AtomicInteger creations = new AtomicInteger();
    this.context.registerBean("httpHandler", HttpHandler.class, () -> {
      creations.incrementAndGet();
      return target;
    });
    this.context.getBeanFactory().getBeanDefinition("httpHandler").setLazyInit(true);

    this.context.refresh();

    HttpHandler handler = this.context.getBean(MockReactiveWebServerFactory.class).getWebServer().getHttpHandler();
    assertThat(creations).hasValue(0);
    handler.handle(request, response).block();
    assertThat(creations).hasValue(1);
    then(target).should().handle(request, response);
  }

  @Test
  void whenContextIsNamespacedThenItsPortIsAvailableUnderThatNamespace() {
    addWebServerFactoryBean();
    addHttpHandlerBean();
    this.context.setServerNamespace("management");
    new ServerPortInfoApplicationContextInitializer().initialize(this.context);

    this.context.refresh();

    assertThat(this.context.getEnvironment().getProperty("local.management.port")).isEqualTo("8080");
    assertThat(this.context.getEnvironment().containsProperty("local.server.port")).isFalse();
  }

  @Test
  void whenContextIsClosedThenWebServerIsStopped() {
    addWebServerFactoryBean();
    addHttpHandlerBean();
    this.context.refresh();
    MockReactiveWebServerFactory factory = this.context.getBean(MockReactiveWebServerFactory.class);
    this.context.close();
    this.context.close();
    then(factory.getWebServer()).should(times(2)).stop();
    then(factory.getWebServer()).should().destroy();
  }

  @Test
  void whenServerStartFailsThenServerIsStoppedAndDestroyed() {
    WebServer webServer = mock(WebServer.class);
    this.context.getBeanFactory().registerSingleton("webServerFactory", (ReactiveWebServerFactory) handler -> webServer);
    addHttpHandlerBean();
    WebServerException failure = new WebServerException("expected start failure", new IllegalStateException());
    willThrow(failure).given(webServer).start();

    assertThatExceptionOfType(ApplicationContextException.class).isThrownBy(this.context::refresh)
            .havingCause().isSameAs(failure);
    this.context.close();

    var order = inOrder(webServer);
    order.verify(webServer).start();
    order.verify(webServer).stop();
    order.verify(webServer).destroy();
    order.verifyNoMoreInteractions();
    assertThat(this.context.getWebServer()).isNull();
  }

  @Test
  @SuppressWarnings("unchecked")
  void whenContextIsClosedThenApplicationAvailabilityChangesToRefusingTraffic() {
    addWebServerFactoryBean();
    addHttpHandlerBean();
    TestApplicationListener listener = new TestApplicationListener();
    this.context.refresh();
    this.context.addApplicationListener(listener);
//    this.context.addApplicationListener(new ApplicationRefusingTrafficListener());
    this.context.close();
    List<ApplicationEvent> events = listener.receivedEvents();
    assertThat(events).hasSize(2).extracting("class")
            .contains(AvailabilityChangeEvent.class, ContextClosedEvent.class);
    assertThat(((AvailabilityChangeEvent<ReadinessState>) events.get(0)).getState())
            .isEqualTo(ReadinessState.REFUSING_TRAFFIC);
  }

  @Test
  void whenContextIsNotActiveThenCloseDoesNotChangeTheApplicationAvailability() {
    addWebServerFactoryBean();
    addHttpHandlerBean();
    TestApplicationListener listener = new TestApplicationListener();
    this.context.addApplicationListener(listener);
    this.context.registerBeanDefinition("refreshFailure", new RootBeanDefinition(RefreshFailure.class));
    assertThatExceptionOfType(BeanCreationException.class).isThrownBy(this.context::refresh);
    this.context.close();
    assertThat(listener.receivedEvents()).isEmpty();
  }

  @Test
  void whenTheContextIsRefreshedThenASubsequentRefreshAttemptWillFail() {
    addWebServerFactoryBean();
    addHttpHandlerBean();
    this.context.refresh();
    assertThatIllegalStateException().isThrownBy(() -> this.context.refresh())
            .withMessageContaining("multiple refresh attempts");
  }

  private void addHttpHandlerBean() {
    addHttpHandlerBean("httpHandler");
  }

  private void addHttpHandlerBean(String beanName) {
    this.context.registerBeanDefinition(beanName,
            new RootBeanDefinition(HttpHandler.class, () -> (request, response) -> null));
  }

  private void addWebServerFactoryBean() {
    addWebServerFactoryBean("webServerFactory");
  }

  private void addWebServerFactoryBean(String beanName) {
    this.context.registerBeanDefinition(beanName, new RootBeanDefinition(MockReactiveWebServerFactory.class));
  }

  static class TestApplicationListener implements ApplicationListener<ApplicationEvent> {

    private Deque<ApplicationEvent> events = new ArrayDeque<>();

    @Override
    public void onApplicationEvent(ApplicationEvent event) {
      this.events.add(event);
    }

    List<ApplicationEvent> receivedEvents() {
      List<ApplicationEvent> receivedEvents = new ArrayList<>();
      while (!this.events.isEmpty()) {
        receivedEvents.add(this.events.pollFirst());
      }
      return receivedEvents;
    }

  }

  static class RefreshFailure {

    RefreshFailure() {
      throw new RuntimeException("Fail refresh");
    }

  }

}
