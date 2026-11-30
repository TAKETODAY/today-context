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

package infra.app.context.event;

import org.jspecify.annotations.Nullable;

import java.time.Duration;

import infra.app.Application;
import infra.app.ApplicationArguments;
import infra.app.ApplicationStartupListener;
import infra.app.ConfigurableBootstrapContext;
import infra.context.ApplicationContextAware;
import infra.context.ApplicationEvent;
import infra.context.ApplicationListener;
import infra.context.ConfigurableApplicationContext;
import infra.context.availability.AvailabilityChangeEvent;
import infra.context.availability.LivenessState;
import infra.context.availability.ReadinessState;
import infra.context.event.ApplicationEventMulticaster;
import infra.context.event.SimpleApplicationEventMulticaster;
import infra.context.support.AbstractApplicationContext;
import infra.core.Ordered;
import infra.core.env.ConfigurableEnvironment;
import infra.logging.LoggerFactory;
import infra.util.ErrorHandler;

/**
 * {@link ApplicationStartupListener} to publish {@link ApplicationStartupEvent}s.
 * <p>
 * Uses an internal {@link ApplicationEventMulticaster} for the events that are fired
 * before the context is actually refreshed.
 *
 * @author Phillip Webb
 * @author Stephane Nicoll
 * @author Andy Wilkinson
 * @author Artsiom Yudovin
 * @author Brian Clozel
 * @author Chris Bono
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class EventPublishingStartupListener implements ApplicationStartupListener, Ordered, ErrorHandler {

  private final Application application;

  private final ApplicationArguments args;

  private final SimpleApplicationEventMulticaster initialMulticaster;

  public EventPublishingStartupListener(Application application, ApplicationArguments args) {
    this.args = args;
    this.application = application;
    this.initialMulticaster = new SimpleApplicationEventMulticaster();
  }

  @Override
  public int getOrder() {
    return LOWEST_PRECEDENCE;
  }

  @Override
  public void starting(ConfigurableBootstrapContext bootstrapContext, @Nullable Class<?> mainApplicationClass, ApplicationArguments arguments) {
    multicastInitialEvent(new ApplicationStartingEvent(bootstrapContext, application, args));
  }

  @Override
  public void environmentPrepared(ConfigurableBootstrapContext bootstrapContext, ConfigurableEnvironment environment) {
    multicastInitialEvent(
            new ApplicationEnvironmentPreparedEvent(bootstrapContext, application, args, environment));
  }

  @Override
  public void contextPrepared(ConfigurableApplicationContext context) {
    multicastInitialEvent(new ApplicationContextInitializedEvent(application, args, context));
  }

  @Override
  public void contextLoaded(ConfigurableApplicationContext context) {
    for (ApplicationListener<?> listener : application.getListeners()) {
      if (listener instanceof ApplicationContextAware contextAware) {
        contextAware.setApplicationContext(context);
      }
      context.addApplicationListener(listener);
    }
    multicastInitialEvent(new ApplicationPreparedEvent(application, args, context));
  }

  @Override
  public void started(ConfigurableApplicationContext context, @Nullable Duration timeTaken) {
    context.publishEvent(new ApplicationStartedEvent(application, args, context, timeTaken));
    AvailabilityChangeEvent.publish(context, LivenessState.CORRECT);
  }

  @Override
  public void ready(ConfigurableApplicationContext context, @Nullable Duration timeTaken) {
    context.publishEvent(new ApplicationReadyEvent(application, args, context, timeTaken));
    AvailabilityChangeEvent.publish(context, ReadinessState.ACCEPTING_TRAFFIC);
  }

  @Override
  public void failed(@Nullable ConfigurableApplicationContext context, Throwable exception) {
    ApplicationFailedEvent event = new ApplicationFailedEvent(application, args, context, exception);
    if (context != null && context.isActive()) {
      // Listeners have been registered to the application context, so we should
      // use it at this point if we can
      context.publishEvent(event);
    }
    else {
      // An inactive context may not have a multicaster so we use our multicaster to
      // call all the context's listeners instead
      if (context instanceof AbstractApplicationContext aaCtx) {
        for (ApplicationListener<?> listener : aaCtx.getApplicationListeners()) {
          initialMulticaster.addApplicationListener(listener);
        }
      }
      initialMulticaster.setErrorHandler(this);
      initialMulticaster.multicastEvent(event);
    }
  }

  @Override
  public void handleError(Throwable throwable) {
    LoggerFactory.getLogger(getClass())
            .warn("Error calling ApplicationEventListener", throwable);
  }

  private void multicastInitialEvent(ApplicationEvent event) {
    refreshApplicationListeners();
    initialMulticaster.multicastEvent(event);
  }

  private void refreshApplicationListeners() {
    for (ApplicationListener<?> listener : application.getListeners()) {
      initialMulticaster.addApplicationListener(listener);
    }
  }

}
