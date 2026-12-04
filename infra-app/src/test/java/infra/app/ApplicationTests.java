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

import org.assertj.core.api.Condition;
import org.awaitility.Awaitility;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledForJreRange;
import org.junit.jupiter.api.condition.JRE;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;
import org.mockito.ArgumentCaptor;
import org.mockito.ArgumentMatcher;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import infra.aot.AotDetector;
import infra.aot.hint.RuntimeHints;
import infra.aot.hint.predicate.RuntimeHintsPredicates;
import infra.app.Application.NativeImageRequirementsException;
import infra.app.BootstrapRegistry.InstanceSupplier;
import infra.app.builder.ApplicationBuilder;
import infra.app.context.event.ApplicationContextInitializedEvent;
import infra.app.context.event.ApplicationEnvironmentPreparedEvent;
import infra.app.context.event.ApplicationFailedEvent;
import infra.app.context.event.ApplicationPreparedEvent;
import infra.app.context.event.ApplicationReadyEvent;
import infra.app.context.event.ApplicationStartedEvent;
import infra.app.context.event.ApplicationStartingEvent;
import infra.beans.CachedIntrospectionResults;
import infra.beans.factory.BeanCreationException;
import infra.beans.factory.BeanCurrentlyInCreationException;
import infra.beans.factory.BeanDefinitionStoreException;
import infra.beans.factory.BeanRegistrar;
import infra.beans.factory.ObjectProvider;
import infra.beans.factory.UnsatisfiedDependencyException;
import infra.beans.factory.annotation.Autowired;
import infra.beans.factory.config.BeanFactoryPostProcessor;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.beans.factory.support.BeanDefinitionOverrideException;
import infra.beans.factory.support.BeanDefinitionRegistry;
import infra.beans.factory.support.BeanNameGenerator;
import infra.beans.factory.support.DefaultBeanNameGenerator;
import infra.context.ApplicationContext;
import infra.context.ApplicationContextAware;
import infra.context.ApplicationContextException;
import infra.context.ApplicationContextInitializer;
import infra.context.ApplicationEvent;
import infra.context.ApplicationListener;
import infra.context.ConfigurableApplicationContext;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.AnnotationConfigUtils;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.context.annotation.Lazy;
import infra.context.annotation.Profile;
import infra.context.availability.AvailabilityChangeEvent;
import infra.context.availability.AvailabilityState;
import infra.context.availability.LivenessState;
import infra.context.availability.ReadinessState;
import infra.context.event.ApplicationEventMulticaster;
import infra.context.event.ContextRefreshedEvent;
import infra.context.event.SimpleApplicationEventMulticaster;
import infra.context.event.SmartApplicationListener;
import infra.context.support.AbstractApplicationContext;
import infra.context.support.GenericApplicationContext;
import infra.context.support.StaticApplicationContext;
import infra.core.Ordered;
import infra.core.annotation.Order;
import infra.core.env.CommandLinePropertySource;
import infra.core.env.CompositePropertySource;
import infra.core.env.ConfigurableEnvironment;
import infra.core.env.Environment;
import infra.core.env.MapPropertySource;
import infra.core.env.Profiles;
import infra.core.env.PropertySource;
import infra.core.env.StandardEnvironment;
import infra.core.io.ClassPathResource;
import infra.core.io.DefaultResourceLoader;
import infra.core.io.Resource;
import infra.core.io.ResourceLoader;
import infra.core.testfixture.DisabledIfInContinuousIntegration;
import infra.format.support.ApplicationConversionService;
import infra.test.mock.env.MockEnvironment;
import infra.stereotype.Component;
import infra.test.classpath.ForkedClassPath;
import infra.test.classpath.resources.WithResource;
import infra.test.stdio.CapturedOutput;
import infra.test.stdio.OutputCaptureExtension;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import infra.util.StringUtils;
import infra.web.server.MockWebServerFactory;
import jakarta.annotation.PostConstruct;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatNoException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.spy;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@Execution(ExecutionMode.SAME_THREAD)
@ExtendWith(OutputCaptureExtension.class)
class ApplicationTests {

  private String headlessProperty;

  private ConfigurableApplicationContext context;

  private Environment getEnvironment() {
    if (this.context != null) {
      return this.context.getEnvironment();
    }
    throw new IllegalStateException("Could not obtain Environment");
  }

  @BeforeEach
  void storeAndClearHeadlessProperty() {
    this.headlessProperty = System.getProperty("java.awt.headless");
    System.clearProperty("java.awt.headless");
  }

  @AfterEach
  void reinstateHeadlessProperty() {
    if (this.headlessProperty == null) {
      System.clearProperty("java.awt.headless");
    }
    else {
      System.setProperty("java.awt.headless", this.headlessProperty);
    }
  }

  @AfterEach
  void cleanUp() {
    if (this.context != null) {
      this.context.close();
    }
    System.clearProperty("app.main.banner-mode");
    System.clearProperty(CachedIntrospectionResults.IGNORE_BEANINFO_PROPERTY_NAME);
    ApplicationShutdownHookInstance.reset();
  }

  @Test
  void sourcesMustNotBeNull() {
    assertThatIllegalArgumentException().isThrownBy(() -> new Application((Class<?>[]) null).run())
            .withMessageContaining("PrimarySources is required");
  }

  @Test
  void sourcesMustNotBeEmpty() {
    assertThatIllegalArgumentException().isThrownBy(() -> new Application().run())
            .withMessageContaining("Sources must not be empty");
  }

  @Test
  void sourcesMustBeAccessible() {
    assertThatExceptionOfType(BeanDefinitionStoreException.class)
            .isThrownBy(() -> new Application(InaccessibleConfiguration.class).run())
            .havingRootCause()
            .isInstanceOf(IllegalArgumentException.class)
            .withMessageContaining("No visible constructors");
  }

  @Test
  @WithResource(name = "test-banner.txt", content = "Running a Test!")
  void customBanner(CapturedOutput output) {
    Application application = spy(new Application(ExampleConfig.class));
    application.setApplicationType(ApplicationType.NORMAL);
    assertThat(application.getApplicationType()).isEqualTo(ApplicationType.NORMAL);
    this.context = application.run("--banner.location=classpath:test-banner.txt");
    assertThat(output).startsWith("Running a Test!");
  }

  @Test
  @WithResource(name = "test-banner-with-placeholder.txt", content = """
      Running a Test!

      ${test.property}
      """)
  void customBannerWithProperties(CapturedOutput output) {
    Application application = spy(new Application(ExampleConfig.class));
    application.setApplicationType(ApplicationType.NORMAL);
    assertThat(application.getApplicationType()).isEqualTo(ApplicationType.NORMAL);
    this.context = application.run("--banner.location=classpath:test-banner-with-placeholder.txt",
            "--test.property=123456");
    assertThat(output).containsPattern("Running a Test!\\s+123456");
  }

  @Test
  @DisabledIfInContinuousIntegration(disabledReason = "out stream problem")
  void logsActiveProfilesWithoutProfileAndSingleDefault(CapturedOutput output) {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    assertThat(application.getApplicationType()).isEqualTo(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(output).contains("No active profile set, falling back to 1 default profile: \"default\"");
  }

  @Test
  @DisabledIfInContinuousIntegration(disabledReason = "out stream problem")
  void logsActiveProfilesWithoutProfileAndMultipleDefaults(CapturedOutput output) {
    MockEnvironment environment = new MockEnvironment();
    environment.setDefaultProfiles("p0", "default");
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setEnvironment(environment);
    this.context = application.run();
    assertThat(output).contains("No active profile set, falling back to 2 default profiles: \"p0\", \"default\"");
  }

  @Test
  @DisabledIfInContinuousIntegration(disabledReason = "out stream problem")
  void logsActiveProfilesWithSingleProfile(CapturedOutput output) {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--infra.profiles.active=myprofiles");
    assertThat(output).contains("The following 1 profile is active: \"myprofiles\"");
  }

  @Test
  @DisabledIfInContinuousIntegration(disabledReason = "out stream problem")
  void logsActiveProfilesWithMultipleProfiles(CapturedOutput output) {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setAdditionalProfiles("p1", "p2");
    application.run();
    assertThat(output).contains("The following 2 profiles are active: \"p1\", \"p2\"");
  }

  @Test
  void enableBannerInLogViaProperty(CapturedOutput output) {
    Application application = spy(new Application(ExampleConfig.class));
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--app.main.banner-mode=log");
    then(application).should(atLeastOnce()).setBannerMode(Banner.Mode.LOG);
    assertThat(output).contains(".Application");
  }

  @Test
  void setIgnoreBeanInfoPropertyByDefault(CapturedOutput output) {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    String property = System.getProperty(CachedIntrospectionResults.IGNORE_BEANINFO_PROPERTY_NAME);
    assertThat(property).isEqualTo("true");
  }

  @Test
  void disableIgnoreBeanInfoProperty() {
    System.setProperty(CachedIntrospectionResults.IGNORE_BEANINFO_PROPERTY_NAME, "false");
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    String property = System.getProperty(CachedIntrospectionResults.IGNORE_BEANINFO_PROPERTY_NAME);
    assertThat(property).isEqualTo("false");
  }

  @Test
  @WithResource(name = "bindtoapplication.properties", content = "app.main.banner-mode=off")
  void triggersConfigFileApplicationListenerBeforeBinding() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--app.config.name=bindtoapplication");
    assertThat(application).hasFieldOrPropertyWithValue("bannerMode", Banner.Mode.OFF);
  }

  @Test
  void bindsSystemPropertyToApplication() {
    System.setProperty("app.main.banner-mode", "off");
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(application).hasFieldOrPropertyWithValue("bannerMode", Banner.Mode.OFF);
  }

  @Test
  void bindsYamlStyleBannerModeToApplication() {
    Application application = new Application(ExampleConfig.class);
    application.setDefaultProperties(Collections.singletonMap("app.main.banner-mode", false));
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(application).hasFieldOrPropertyWithValue("bannerMode", Banner.Mode.OFF);
  }

  @Test
  void bindsBooleanAsStringBannerModeToApplication() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--app.main.banner-mode=false");
    assertThat(application).hasFieldOrPropertyWithValue("bannerMode", Banner.Mode.OFF);
  }

  @Test
  void customId() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--app.name=foo");
    assertThat(this.context.getId()).startsWith("foo");
  }

  @Test
  void specificApplicationContextFactory() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationContextFactory(ApplicationContextFactory.forClass(StaticApplicationContext.class));
    this.context = application.run();
    assertThat(this.context).isInstanceOf(StaticApplicationContext.class);
  }

  @Test
  void specificApplicationContextInitializer() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    final AtomicReference<ApplicationContext> reference = new AtomicReference<>();
    application.setInitializers(Collections.singletonList(reference::set));
    this.context = application.run("--foo=bar");
    assertThat(this.context).isSameAs(reference.get());
    // Custom initializers do not switch off the defaults
    assertThat(getEnvironment().getProperty("foo")).isEqualTo("bar");
  }

  @Test
  void applicationRunningEventListener() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    AtomicReference<ApplicationReadyEvent> reference = addListener(application, ApplicationReadyEvent.class);
    this.context = application.run("--foo=bar");
    assertThat(application).isSameAs(reference.get().getApplication());
  }

  @Test
  void contextRefreshedEventListener() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    AtomicReference<ContextRefreshedEvent> reference = addListener(application, ContextRefreshedEvent.class);
    this.context = application.run("--foo=bar");
    assertThat(this.context).isSameAs(reference.get().getApplicationContext());
    // Custom initializers do not switch off the defaults
    assertThat(getEnvironment().getProperty("foo")).isEqualTo("bar");
  }

  @Test
  @SuppressWarnings("unchecked")
  void eventsArePublishedInExpectedOrder() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    this.context = application.run();
    InOrder inOrder = inOrder(listener);
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationStartingEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationEnvironmentPreparedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationContextInitializedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationPreparedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ContextRefreshedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationStartedEvent.class));
    then(listener).should(inOrder)
            .onApplicationEvent(argThat(isAvailabilityChangeEventWithState(LivenessState.CORRECT)));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationReadyEvent.class));
    then(listener).should(inOrder)
            .onApplicationEvent(argThat(isAvailabilityChangeEventWithState(ReadinessState.ACCEPTING_TRAFFIC)));
    inOrder.verifyNoMoreInteractions();
  }

  @Test
  void applicationStartedEventHasStartedTime() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    AtomicReference<ApplicationStartedEvent> reference = addListener(application, ApplicationStartedEvent.class);
    this.context = application.run();
    assertThat(reference.get()).isNotNull().satisfies(event -> {
      assertThat(event.getTimeTaken()).isNotNull();
      assertThat(event.getApplication()).isSameAs(application);
      assertThat(event.getSourceArgs()).containsExactly(event.getArguments().getSourceArgs());
    });
  }

  @Test
  void applicationReadyEventHasReadyTime() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    AtomicReference<ApplicationReadyEvent> reference = addListener(application, ApplicationReadyEvent.class);
    this.context = application.run();
    assertThat(reference.get()).isNotNull().extracting(ApplicationReadyEvent::getTimeTaken).isNotNull();
  }

  @Test
  void defaultApplicationContext() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(this.context).isInstanceOf(AnnotationConfigApplicationContext.class);
  }

  @Test
  void customEnvironment() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run();
    then(application.getLoader()).should().setEnvironment(environment);
  }

  @Test
  void customResourceLoader() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ResourceLoader resourceLoader = new DefaultResourceLoader();
    application.setResourceLoader(resourceLoader);
    this.context = application.run();
    then(application.getLoader()).should().setResourceLoader(resourceLoader);
  }

  @Test
  void customResourceLoaderFromConstructor() {
    ResourceLoader resourceLoader = new DefaultResourceLoader();
    TestApplication application = new TestApplication(resourceLoader, ExampleConfig.class);
    this.context = application.run();
    then(application.getLoader()).should().setResourceLoader(resourceLoader);
  }

  @Test
  void customBeanNameGenerator() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    BeanNameGenerator beanNameGenerator = new DefaultBeanNameGenerator();
    application.setBeanNameGenerator(beanNameGenerator);
    this.context = application.run();
    then(application.getLoader()).should().setBeanNameGenerator(beanNameGenerator);
    Object actualGenerator = this.context.getBean(AnnotationConfigUtils.CONFIGURATION_BEAN_NAME_GENERATOR);
    assertThat(actualGenerator).isSameAs(beanNameGenerator);
  }

  @Test
  void customBeanNameGeneratorWithNonWebApplication() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    BeanNameGenerator beanNameGenerator = new DefaultBeanNameGenerator();
    application.setBeanNameGenerator(beanNameGenerator);
    this.context = application.run();
    then(application.getLoader()).should().setBeanNameGenerator(beanNameGenerator);
    Object actualGenerator = this.context.getBean(AnnotationConfigUtils.CONFIGURATION_BEAN_NAME_GENERATOR);
    assertThat(actualGenerator).isSameAs(beanNameGenerator);
  }

  @Test
  void commandLinePropertySource() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run("--foo=bar");
    assertThat(environment).has(matchingPropertySource(CommandLinePropertySource.class, "commandLineArgs"));
  }

  @Test
  void commandLinePropertySourceEnhancesEnvironment() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ConfigurableEnvironment environment = new StandardEnvironment();
    environment.getPropertySources()
            .addFirst(new MapPropertySource("commandLineArgs", Collections.singletonMap("foo", "original")));
    application.setEnvironment(environment);
    this.context = application.run("--foo=bar", "--bar=foo");
    assertThat(environment).has(matchingPropertySource(CompositePropertySource.class, "commandLineArgs"));
    assertThat(environment.getProperty("bar")).isEqualTo("foo");
    // New command line properties take precedence
    assertThat(environment.getProperty("foo")).isEqualTo("bar");
    CompositePropertySource composite = (CompositePropertySource) environment.getPropertySources()
            .get("commandLineArgs");
    assertThat(composite.getPropertySources()).hasSize(2);
    assertThat(composite.getPropertySources()).first().matches(
            (source) -> source.getName().equals("applicationCommandLineArgs"),
            "is named applicationCommandLineArgs");
    assertThat(composite.getPropertySources()).element(1)
            .matches((source) -> source.getName().equals("commandLineArgs"), "is named commandLineArgs");
  }

  @Test
  @WithResource(name = "application.properties", content = "foo=bucket")
  void propertiesFileEnhancesEnvironment() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run();
    assertThat(environment.getProperty("foo")).isEqualTo("bucket");
  }

  @Test
  void addProfiles() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setAdditionalProfiles("foo");
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run();
    assertThat(environment.acceptsProfiles(Profiles.parse("foo"))).isTrue();
  }

  @Test
  void additionalProfilesOrderedBeforeActiveProfiles() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setAdditionalProfiles("foo");
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run("--infra.profiles.active=bar,spam");
    assertThat(environment.getActiveProfiles()).containsExactly("foo", "bar", "spam");
  }

  @Test
  @WithResource(name = "application.properties", content = "my.property=fromapplicationproperties")
  @WithResource(name = "application-other.properties", content = "my.property=fromotherpropertiesfile")
  void addProfilesOrderWithProperties() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setAdditionalProfiles("other");
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run();
    // Active profile should win over default
    assertThat(environment.getProperty("my.property")).isEqualTo("fromotherpropertiesfile");
  }

  @Test
  @WithResource(name = "application.properties", content = "foo=bucket")
  void emptyCommandLinePropertySourceNotAdded() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run();
    assertThat(environment.getProperty("foo")).isEqualTo("bucket");
  }

  @Test
  void disableCommandLinePropertySource() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setAddCommandLineProperties(false);
    ConfigurableEnvironment environment = new StandardEnvironment();
    application.setEnvironment(environment);
    this.context = application.run("--foo=bar");
    assertThat(environment).doesNotHave(matchingPropertySource(PropertySource.class, "commandLineArgs"));
  }

  @Test
  void contextUsesApplicationConversionService() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(this.context.getBeanFactory().getConversionService())
            .isInstanceOf(ApplicationConversionService.class);
    assertThat(this.context.getEnvironment().getConversionService())
            .isInstanceOf(ApplicationConversionService.class);
  }

  @Test
  void contextWhenHasAddConversionServiceFalseUsesRegularConversionService() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setAddConversionService(false);
    this.context = application.run();
    assertThat(this.context.getBeanFactory().getConversionService()).isNull();
    assertThat(this.context.getEnvironment().getConversionService())
            .isNotInstanceOf(ApplicationConversionService.class);
  }

  @Test
  void runCommandLineRunnersAndApplicationRunners() {
    Application application = new Application(CommandLineRunConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("arg");
    assertThat(this.context).has(runTestRunnerBean("runnerA"));
    assertThat(this.context).has(runTestRunnerBean("runnerB"));
    assertThat(this.context).has(runTestRunnerBean("runnerC"));
  }

  @Test
  void runCommandLineRunnersAndApplicationRunnersUsingOrderOnBeanDefinitions() {
    Application application = new Application(BeanDefinitionOrderRunnerConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("arg");
    BeanDefinitionOrderRunnerConfig config = this.context.getBean(BeanDefinitionOrderRunnerConfig.class);
    assertThat(config.runners).containsExactly("runnerA", "runnerB", "runnerC");
  }

  @Test
  @SuppressWarnings("unchecked")
  @DisabledIfInContinuousIntegration(disabledReason = "out stream problem")
  void runnersAreCalledAfterStartedIsLoggedAndBeforeApplicationReadyEventIsPublished(
          CapturedOutput output) throws Exception {
    Application application = new Application(ExampleConfig.class);
    ApplicationRunner applicationRunner = Mockito.mock(ApplicationRunner.class);
    CommandLineRunner commandLineRunner = Mockito.mock(CommandLineRunner.class);
    application.addInitializers((context) -> {
      ConfigurableBeanFactory beanFactory = context.getBeanFactory();
      beanFactory.registerSingleton("commandLineRunner", (CommandLineRunner) (args) -> {
        assertThat(output).contains("Started");
        commandLineRunner.run(args);
      });
      beanFactory.registerSingleton("applicationRunner", (ApplicationRunner) (args) -> {
        assertThat(output).contains("Started");
        applicationRunner.run(args);
      });
    });
    application.setApplicationType(ApplicationType.NORMAL);
    ApplicationListener<ApplicationReadyEvent> eventListener = mock(ApplicationListener.class);
    application.addListeners(eventListener);
    this.context = application.run();
    InOrder applicationRunnerOrder = inOrder(eventListener, applicationRunner);
    applicationRunnerOrder.verify(applicationRunner).run(any(ApplicationArguments.class));
    applicationRunnerOrder.verify(eventListener).onApplicationEvent(any(ApplicationReadyEvent.class));
    InOrder commandLineRunnerOrder = inOrder(eventListener, commandLineRunner);
    commandLineRunnerOrder.verify(commandLineRunner).run();
    commandLineRunnerOrder.verify(eventListener).onApplicationEvent(any(ApplicationReadyEvent.class));
  }

  @Test
  void runnersAreCalledOnceWhenContextIsRefreshed() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    AtomicInteger runnerCalls = registerCountingRunner(application);
    this.context = application.run();
    assertThat(this.context.isActive()).isTrue();
    assertThat(runnerCalls).hasValue(1);
  }

  @Test
  @SuppressWarnings("unchecked")
  void runnersAreNotCalledWhenContextIsClosedImmediatelyAfterRefresh() {
    Application application = new Application(ExampleConfig.class) {

      @Override
      protected void afterRefresh(ConfigurableApplicationContext context, ApplicationArguments args) {
        // As the shutdown hook does when the JVM stops during refresh
        context.close();
      }

    };
    application.setApplicationType(ApplicationType.NORMAL);
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    AtomicInteger runnerCalls = registerCountingRunner(application);
    this.context = application.run();
    assertThat(this.context.isActive()).isFalse();
    assertThat(runnerCalls).hasValue(0);
    then(listener).should(never()).onApplicationEvent(isA(ApplicationStartedEvent.class));
    then(listener).should(never()).onApplicationEvent(isA(ApplicationReadyEvent.class));
  }

  @Test
  @SuppressWarnings("unchecked")
  void runnersAreNotCalledWhenContextIsClosedWhileHandlingApplicationStartedEvent() {
    Application application = new Application(ExampleConfig.class);
    application.addListeners((ApplicationStartedEvent event) -> event.getApplicationContext().close());
    application.setApplicationType(ApplicationType.NORMAL);
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    AtomicInteger runnerCalls = registerCountingRunner(application);
    this.context = application.run();
    assertThat(this.context.isActive()).isFalse();
    assertThat(runnerCalls).hasValue(0);
    then(listener).should(never()).onApplicationEvent(isA(ApplicationReadyEvent.class));
  }

  private AtomicInteger registerCountingRunner(Application application) {
    AtomicInteger calls = new AtomicInteger();
    ApplicationRunner runner = (args) -> calls.incrementAndGet();
    application.addInitializers((context) -> context.getBeanFactory().registerSingleton("runner", runner));
    return calls;
  }

  @Test
  void applicationRunnerFailureCausesApplicationFailedEventToBePublished() throws Exception {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    @SuppressWarnings("unchecked")
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    ApplicationRunner runner = Mockito.mock(ApplicationRunner.class);
    Exception failure = new Exception();
    willThrow(failure).given(runner).run(isA(ApplicationArguments.class));
    application.addInitializers((context) -> context.getBeanFactory().registerSingleton("runner", runner));
    assertThatIllegalStateException().isThrownBy(application::run).withCause(failure);
    then(listener).should().onApplicationEvent(isA(ApplicationStartedEvent.class));
    then(listener).should().onApplicationEvent(isA(ApplicationFailedEvent.class));
    then(listener).should(never()).onApplicationEvent(isA(ApplicationReadyEvent.class));
  }

  @Test
  void commandLineRunnerFailureCausesApplicationFailedEventToBePublished() throws Exception {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    @SuppressWarnings("unchecked")
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    CommandLineRunner runner = Mockito.mock(CommandLineRunner.class);
    Exception failure = new Exception();
    willThrow(failure).given(runner).run(any(ApplicationArguments.class));
    application.addInitializers((context) -> context.getBeanFactory().registerSingleton("runner", runner));
    assertThatIllegalStateException().isThrownBy(application::run).withCause(failure);
    then(listener).should().onApplicationEvent(isA(ApplicationStartedEvent.class));
    then(listener).should().onApplicationEvent(isA(ApplicationFailedEvent.class));
    then(listener).should(never()).onApplicationEvent(isA(ApplicationReadyEvent.class));
  }

  @Test
  void failureInReadyEventListenerDoesNotCausePublicationOfFailedEvent() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    @SuppressWarnings("unchecked")
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    RuntimeException failure = new RuntimeException();
    willThrow(failure).given(listener).onApplicationEvent(isA(ApplicationReadyEvent.class));
    assertThatExceptionOfType(RuntimeException.class).isThrownBy(application::run).isEqualTo(failure);
    then(listener).should().onApplicationEvent(isA(ApplicationReadyEvent.class));
    then(listener).should(never()).onApplicationEvent(isA(ApplicationFailedEvent.class));
  }

  @Test
  void failureInReadyEventListenerCloseApplicationContext(CapturedOutput output) {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ExitCodeListener exitCodeListener = new ExitCodeListener();
    application.addListeners(exitCodeListener);
    @SuppressWarnings("unchecked")
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    ExitStatusException failure = new ExitStatusException();
    willThrow(failure).given(listener).onApplicationEvent(isA(ApplicationReadyEvent.class));
    assertThatExceptionOfType(RuntimeException.class).isThrownBy(application::run);
    then(listener).should().onApplicationEvent(isA(ApplicationReadyEvent.class));
    then(listener).should(never()).onApplicationEvent(isA(ApplicationFailedEvent.class));
    assertThat(exitCodeListener.getExitCode()).isEqualTo(11);
    assertThat(output).contains("Application run failed");
  }

  @Test
  void failureOnTheJvmLogsApplicationRunFailed(CapturedOutput output) {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ExitCodeListener exitCodeListener = new ExitCodeListener();
    application.addListeners(exitCodeListener);
    @SuppressWarnings("unchecked")
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    ExitStatusException failure = new ExitStatusException();
    willThrow(failure).given(listener).onApplicationEvent(isA(ApplicationReadyEvent.class));
    assertThatExceptionOfType(RuntimeException.class).isThrownBy(application::run);
    then(listener).should().onApplicationEvent(isA(ApplicationReadyEvent.class));
    then(listener).should(never()).onApplicationEvent(isA(ApplicationFailedEvent.class));
    assertThat(exitCodeListener.getExitCode()).isEqualTo(11);
    // Leading space only happens when logging
    assertThat(output).contains(" Application run failed").contains("ExitStatusException");
  }

  @Test
  @ForkedClassPath
  @EnabledForJreRange(max = JRE.JAVA_24)
  void nativeImageShouldCheckForJava25() {
    System.setProperty("org.graalvm.nativeimage.imagecode", "true");
    try {
      Application application = new Application();
      application.setApplicationType(ApplicationType.NORMAL);
      assertThatExceptionOfType(NativeImageRequirementsException.class).isThrownBy(application::run)
              .withMessage("Native Image requirements not met. "
                      + "Native Image must support at least Java 25 but Java %d was detected"
                      .formatted(Runtime.version().feature()));
    }
    finally {
      System.clearProperty("org.graalvm.nativeimage.imagecode");
    }
  }

  @Test
  @ForkedClassPath
  @EnabledForJreRange(max = JRE.JAVA_24)
  void missingAotInitializerTakesPrecedenceOverNativeImageRequirementsCheck() {
    System.setProperty("infra.aot.enabled", "true");
    System.setProperty("org.graalvm.nativeimage.imagecode", "true");
    try {
      Application application = new Application();
      application.setApplicationType(ApplicationType.NORMAL);
      assertThatExceptionOfType(AotInitializerNotFoundException.class).isThrownBy(application::run)
              .withMessageStartingWith("Startup with AOT mode enabled failed");
    }
    finally {
      System.clearProperty("org.graalvm.nativeimage.imagecode");
      System.clearProperty("infra.aot.enabled");
    }
  }

  @Test
  @ForkedClassPath
  @EnabledForJreRange(min = JRE.JAVA_25)
  void failureInANativeImageWritesFailureToSystemOut(CapturedOutput output) {
    System.setProperty("org.graalvm.nativeimage.imagecode", "true");
    try {
      Application application = new Application(ExampleConfig.class);
      application.setApplicationType(ApplicationType.NORMAL);
      ExitCodeListener exitCodeListener = new ExitCodeListener();
      application.addListeners(exitCodeListener);
      @SuppressWarnings("unchecked")
      ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
      application.addListeners(listener);
      ExitStatusException failure = new ExitStatusException();
      willThrow(failure).given(listener).onApplicationEvent(isA(ApplicationReadyEvent.class));
      assertThatExceptionOfType(RuntimeException.class).isThrownBy(application::run);
      then(listener).should().onApplicationEvent(isA(ApplicationReadyEvent.class));
      then(listener).should(never()).onApplicationEvent(isA(ApplicationFailedEvent.class));
      assertThat(exitCodeListener.getExitCode()).isEqualTo(11);
      // Leading space only happens when logging
      assertThat(output).doesNotContain(" Application run failed")
              .contains("Application run failed")
              .contains("ExitStatusException");
    }
    finally {
      System.clearProperty("org.graalvm.nativeimage.imagecode");
    }
  }

  @Test
  void loadSources() {
    Class<?>[] sources = { ExampleConfig.class, TestCommandLineRunner.class };
    TestApplication application = new TestApplication(sources);
    application.getSources().add("a");
    application.setApplicationType(ApplicationType.NORMAL);
    application.setUseMockLoader(true);
    this.context = application.run();
    Set<Object> allSources = application.getAllSources();
    assertThat(allSources).contains(ExampleConfig.class, TestCommandLineRunner.class, "a");
  }

  @Test
  @WithResource(name = "application.properties", content = "sample.app.test.prop=*")
  void wildcardSources() {
    TestApplication application = new TestApplication();
    application.getSources().add("classpath*:infra/app/sample-${sample.app.test.prop}.xml");
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
  }

  @Test
  void run() {
    this.context = Application.run(ExampleConfig.class);
    assertThat(this.context).isNotNull();
  }

  @Test
  void runComponents() {
    this.context = Application.run(new Class<?>[] { ExampleConfig.class, Object.class }, new String[0]);
    assertThat(this.context).isNotNull();
  }

  @Test
  void exit() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(this.context).isNotNull();
    assertThat(Application.exit(this.context)).isEqualTo(0);
  }

  @Test
  void exitWithExplicitCode() {
    Application application = new Application(ExampleConfig.class);
    ExitCodeListener listener = new ExitCodeListener();
    application.addListeners(listener);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(this.context).isNotNull();
    assertThat(Application.exit(this.context, () -> 2)).isEqualTo(2);
    assertThat(listener.getExitCode()).isEqualTo(2);
  }

  @Test
  void exitWithExplicitCodeFromException() {
    final StartupExceptionHandler handler = Mockito.mock(StartupExceptionHandler.class);
    Application application = new Application(ExitCodeCommandLineRunConfig.class) {

      @Override
      StartupExceptionHandler getStartupExceptionHandler() {
        return handler;
      }

    };
    ExitCodeListener listener = new ExitCodeListener();
    application.addListeners(listener);
    application.setApplicationType(ApplicationType.NORMAL);
    assertThatIllegalStateException().isThrownBy(application::run);
    then(handler).should().registerExitCode(11);
    assertThat(listener.getExitCode()).isEqualTo(11);
  }

  @Test
  void exitWithExplicitCodeFromMappedException() {
    final StartupExceptionHandler handler = Mockito.mock(StartupExceptionHandler.class);
    Application application = new Application(MappedExitCodeCommandLineRunConfig.class) {

      @Override
      StartupExceptionHandler getStartupExceptionHandler() {
        return handler;
      }

    };
    ExitCodeListener listener = new ExitCodeListener();
    application.addListeners(listener);
    application.setApplicationType(ApplicationType.NORMAL);
    assertThatIllegalStateException().isThrownBy(application::run);
    then(handler).should().registerExitCode(11);
    assertThat(listener.getExitCode()).isEqualTo(11);
  }

  @Test
  void exceptionFromRefreshIsHandledGracefully(CapturedOutput output) {
    final StartupExceptionHandler handler = Mockito.mock(StartupExceptionHandler.class);
    Application application = new Application(RefreshFailureConfig.class) {

      @Override
      StartupExceptionHandler getStartupExceptionHandler() {
        return handler;
      }

    };
    ExitCodeListener listener = new ExitCodeListener();
    application.addListeners(listener);
    application.setApplicationType(ApplicationType.NORMAL);
    assertThatExceptionOfType(RuntimeException.class).isThrownBy(application::run);
    ArgumentCaptor<RuntimeException> exceptionCaptor = ArgumentCaptor.forClass(RuntimeException.class);
    then(handler).should().registerLoggedException(exceptionCaptor.capture());
    assertThat(exceptionCaptor.getValue()).hasCauseInstanceOf(RefreshFailureException.class);
    assertThat(output).doesNotContain("NullPointerException");
  }

  @Test
  void defaultCommandLineArgs() {
    Application application = new Application(ExampleConfig.class);
    application.setDefaultProperties(
            StringUtils.splitArrayElementsIntoProperties(new String[] { "baz=", "bar=spam" }, "="));
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--bar=foo", "bucket", "crap");
    assertThat(this.context).isInstanceOf(AnnotationConfigApplicationContext.class);
    assertThat(getEnvironment().getProperty("bar")).isEqualTo("foo");
    assertThat(getEnvironment().getProperty("baz")).isEqualTo("");
  }

  @Test
  void defaultPropertiesShouldBeMerged() {
    MockEnvironment environment = new MockEnvironment();
    environment.getPropertySources().addFirst(
            new MapPropertySource(DefaultPropertiesPropertySource.NAME, Collections.singletonMap("bar", "foo")));
    Application application = ApplicationBuilder.forSources(ExampleConfig.class)
            .environment(environment)
            .properties("baz=bing")
            .type(ApplicationType.NORMAL).build();
    this.context = application.run();
    assertThat(getEnvironment().getProperty("bar")).isEqualTo("foo");
    assertThat(getEnvironment().getProperty("baz")).isEqualTo("bing");
  }

  @Test
  void commandLineArgsApplyToApplication() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--app.main.banner-mode=OFF");
    assertThat(application.getBannerMode()).isEqualTo(Banner.Mode.OFF);
  }

  @Test
  void registerShutdownHook() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(ApplicationShutdownHookInstance.get()).registeredApplicationContext(this.context);
  }

  @Test
  void registerShutdownHookOff() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setRegisterShutdownHook(false);
    this.context = application.run();
    assertThat(ApplicationShutdownHookInstance.get()).didNotRegisterApplicationContext(this.context);
  }

  @Test
  void registerListener() {
    Application application = new Application(ExampleConfig.class, ListenerConfig.class);
    application.setApplicationContextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    Set<ApplicationEvent> events = new LinkedHashSet<>();
    application.addListeners(events::add);
    this.context = application.run();
    assertThat(events).hasAtLeastOneElementOfType(ApplicationPreparedEvent.class);
    assertThat(events).hasAtLeastOneElementOfType(ContextRefreshedEvent.class);
    verifyRegisteredListenerSuccessEvents();
  }

  @Test
  void registerListenerWithCustomMulticaster() {
    Application application = new Application(ExampleConfig.class, ListenerConfig.class,
            Multicaster.class);
    application.setApplicationContextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    Set<ApplicationEvent> events = new LinkedHashSet<>();
    application.addListeners(events::add);
    this.context = application.run();
    assertThat(events).hasAtLeastOneElementOfType(ApplicationPreparedEvent.class);
    assertThat(events).hasAtLeastOneElementOfType(ContextRefreshedEvent.class);
    verifyRegisteredListenerSuccessEvents();
  }

  @SuppressWarnings("unchecked")
  private void verifyRegisteredListenerSuccessEvents() {
    ApplicationListener<ApplicationEvent> listener = this.context.getBean("testApplicationListener",
            ApplicationListener.class);
    InOrder inOrder = inOrder(listener);
    then(listener).should(inOrder).onApplicationEvent(isA(ContextRefreshedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationStartedEvent.class));
    then(listener).should(inOrder)
            .onApplicationEvent(argThat(isAvailabilityChangeEventWithState(LivenessState.CORRECT)));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationReadyEvent.class));
    then(listener).should(inOrder)
            .onApplicationEvent(argThat(isAvailabilityChangeEventWithState(ReadinessState.ACCEPTING_TRAFFIC)));
    inOrder.verifyNoMoreInteractions();
  }

  @SuppressWarnings("unchecked")
  @Test
  void applicationListenerFromApplicationIsCalledWhenContextFailsRefreshBeforeListenerRegistration() {
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    Application application = new Application(BrokenBeanFactoryPostProcessing.class);
    application.addListeners(listener);
    assertThatExceptionOfType(ApplicationContextException.class).isThrownBy(application::run);
    verifyRegisteredListenerFailedFromApplicationEvents(listener);
  }

  @SuppressWarnings("unchecked")
  @Test
  void applicationListenerFromApplicationIsCalledWhenContextFailsRefreshAfterListenerRegistration() {
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    Application application = new Application(BrokenPostConstructConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.addListeners(listener);
    assertThatExceptionOfType(BeanCreationException.class).isThrownBy(application::run);
    verifyRegisteredListenerFailedFromApplicationEvents(listener);
  }

  private void verifyRegisteredListenerFailedFromApplicationEvents(ApplicationListener<ApplicationEvent> listener) {
    InOrder inOrder = inOrder(listener);
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationStartingEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationEnvironmentPreparedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationContextInitializedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationPreparedEvent.class));
    then(listener).should(inOrder).onApplicationEvent(isA(ApplicationFailedEvent.class));
    inOrder.verifyNoMoreInteractions();
  }

  @SuppressWarnings("unchecked")
  @Test
  void applicationListenerFromContextIsCalledWhenContextFailsRefreshBeforeListenerRegistration() {
    final ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    Application application = new Application(BrokenBeanFactoryPostProcessing.class);
    application.addInitializers((applicationContext) -> applicationContext.addApplicationListener(listener));
    assertThatExceptionOfType(ApplicationContextException.class).isThrownBy(application::run);
    then(listener).should().onApplicationEvent(isA(ApplicationFailedEvent.class));
    then(listener).shouldHaveNoMoreInteractions();
  }

  @SuppressWarnings("unchecked")
  @Test
  void applicationListenerFromContextIsCalledWhenContextFailsRefreshAfterListenerRegistration() {
    ApplicationListener<ApplicationEvent> listener = mock(ApplicationListener.class);
    Application application = new Application(BrokenPostConstructConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.addInitializers((applicationContext) -> applicationContext.addApplicationListener(listener));
    assertThatExceptionOfType(BeanCreationException.class).isThrownBy(application::run);
    then(listener).should().onApplicationEvent(isA(ApplicationFailedEvent.class));
    then(listener).shouldHaveNoMoreInteractions();
  }

  @Test
  void headless() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(System.getProperty("java.awt.headless")).isEqualTo("true");
  }

  @Test
  void headlessFalse() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setHeadless(false);
    this.context = application.run();
    assertThat(System.getProperty("java.awt.headless")).isEqualTo("false");
  }

  @Test
  void headlessSystemPropertyTakesPrecedence() {
    System.setProperty("java.awt.headless", "false");
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(System.getProperty("java.awt.headless")).isEqualTo("false");
  }

  @Test
  void getApplicationArgumentsBean() {
    TestApplication application = new TestApplication(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--debug", "spring", "boot");
    ApplicationArguments args = this.context.getBean(ApplicationArguments.class);
    assertThat(args.getNonOptionArgs()).containsExactly("spring", "boot");
    assertThat(args.containsOption("debug")).isTrue();
  }

  @Test
  void failureResultsInSingleStackTrace(CapturedOutput output) throws Exception {
    ThreadGroup group = new ThreadGroup("main");
    Thread thread = new Thread(group, "main") {

      @Override
      public void run() {
        Application application = new Application(FailingConfig.class);
        application.setApplicationType(ApplicationType.NORMAL);
        application.run();
      }

    };
    thread.start();
    thread.join(6000);
    assertThat(output).containsOnlyOnce("Caused by: java.lang.RuntimeException: ExpectedError");
  }

  @Test
  void beanDefinitionOverridingIsDisabledByDefault() {
    assertThatExceptionOfType(BeanDefinitionOverrideException.class)
            .isThrownBy(() -> new Application(ExampleConfig.class, OverrideConfig.class).run());
  }

  @Test
  void beanDefinitionOverridingIsAppliedToInitializer() {
    assertThatExceptionOfType(BeanDefinitionOverrideException.class).isThrownBy(() -> {
      BeanRegistrar registrar = (registry, env) -> {
        registry.registerBean("someBean", String.class);
        registry.registerBean("someBean", String.class);
      };
      ApplicationContextInitializer initializer = context -> {
        if (context instanceof GenericApplicationContext gac) {
          gac.register(registrar);
        }
      };

      Application application = new Application(Example.class);
      application.setInitializers(List.of(initializer));
      application.run();
    });
  }

  @Test
  void beanDefinitionOverridingCanBeEnabled() {
    assertThat(new Application(ExampleConfig.class, OverrideConfig.class)
            .run("--app.main.allow-bean-definition-overriding=true", "--app.main.application-type=normal")
            .getBean("someBean")).isEqualTo("override");
  }

  @Test
  void circularReferencesAreDisabledByDefault() {
    assertThatExceptionOfType(UnsatisfiedDependencyException.class)
            .isThrownBy(() -> new Application(ExampleProducerConfiguration.class,
                    ExampleConsumerConfiguration.class).run("--app.main.application-type=normal"))
            .withRootCauseInstanceOf(BeanCurrentlyInCreationException.class);
  }

  @Test
  void circularReferencesCanBeEnabled() {
    assertThatNoException().isThrownBy(
            () -> new Application(ExampleProducerConfiguration.class, ExampleConsumerConfiguration.class).run(
                    "--app.main.application-type=normal", "--app.main.allow-circular-references=true"));
  }

  @Test
  @WithResource(name = "custom-config/application.yml", content = "hello: world")
  void relaxedBindingShouldWorkBeforeEnvironmentIsPrepared() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--app.config.additionalLocation=classpath:custom-config/");
    assertThat(this.context.getEnvironment().getProperty("hello")).isEqualTo("world");
  }

  @Test
  void lazyInitializationIsDisabledByDefault() {
    assertThat(new Application(LazyInitializationConfig.class).run("--app.main.application-type=normal")
            .getBean(AtomicInteger.class)).hasValue(1);
  }

  @Test
  void lazyInitializationCanBeEnabled() {
    assertThat(new Application(LazyInitializationConfig.class)
            .run("--app.main.application-type=normal", "--app.main.lazy-initialization=true")
            .getBean(AtomicInteger.class)).hasValue(0);
  }

  @Test
  void lazyInitializationIgnoresBeansThatAreExplicitlyNotLazy() {
    assertThat(new Application(NotLazyInitializationConfig.class)
            .run("--app.main.application-type=normal", "--app.main.lazy-initialization=true")
            .getBean(AtomicInteger.class)).hasValue(1);
  }

  @Test
  void lazyInitializationIgnoresLazyInitializationExcludeFilteredBeans() {
    assertThat(new Application(LazyInitializationExcludeFilterConfig.class)
            .run("--app.main.application-type=normal", "--app.main.lazy-initialization=true")
            .getBean(AtomicInteger.class)).hasValue(1);
  }

  @Test
  void addBootstrapRegistryInitializer() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.addBootstrapRegistryInitializer(
            (bootstrapContext) -> bootstrapContext.register(String.class, InstanceSupplier.of("boot")));
    TestApplicationListener listener = new TestApplicationListener();
    application.addListeners(listener);
    application.run();
    ApplicationStartingEvent startingEvent = listener.getEvent(ApplicationStartingEvent.class);
    assertThat(startingEvent.getBootstrapContext().get(String.class)).isEqualTo("boot");
    ApplicationEnvironmentPreparedEvent environmentPreparedEvent = listener
            .getEvent(ApplicationEnvironmentPreparedEvent.class);
    assertThat(environmentPreparedEvent.getBootstrapContext().get(String.class)).isEqualTo("boot");
  }

  @Test
  void addBootstrapRegistryInitializerCanRegisterBeans() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.addBootstrapRegistryInitializer((bootstrapContext) -> {
      bootstrapContext.register(String.class, InstanceSupplier.of("boot"));
      bootstrapContext.addCloseListener((event) -> event.getApplicationContext().getBeanFactory()
              .registerSingleton("test", event.getBootstrapContext().get(String.class)));
    });
    ConfigurableApplicationContext applicationContext = application.run();
    assertThat(applicationContext.getBean("test")).isEqualTo("boot");
  }

  @Test
  void settingEnvironmentPrefixViaPropertiesThrowsException() {
    assertThatIllegalStateException()
            .isThrownBy(() -> new Application().run("--app.main.environment-prefix=my"));
  }

  @Test
  void bindsEnvironmentPrefixToApplication() {
    Application application = new Application(ExampleConfig.class);
    application.setEnvironmentPrefix("my");
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(application.getEnvironmentPrefix()).isEqualTo("my");
  }

  @Test
  void deregistersShutdownHookForFailedApplicationContext() {
    Application application = new Application(BrokenPostConstructConfig.class);
    List<ApplicationEvent> events = new ArrayList<>();
    application.addListeners(events::add);
    application.setApplicationType(ApplicationType.NORMAL);
    assertThatExceptionOfType(BeanCreationException.class).isThrownBy(application::run);
    assertThat(events).hasAtLeastOneElementOfType(ApplicationFailedEvent.class);

    ApplicationFailedEvent failure = events.stream()
            .filter((event) -> event instanceof ApplicationFailedEvent)
            .map(ApplicationFailedEvent.class::cast)
            .findFirst()
            .get();

    assertThat(ApplicationShutdownHookInstance.get())
            .didNotRegisterApplicationContext(failure.getApplicationContext());
  }

  @Test
  void withRunnableHookRunsWithHook() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ApplicationStartupListener runListener = Mockito.mock(ApplicationStartupListener.class);
    ApplicationHook hook = app -> runListener;
    Application.withHook(hook, () -> this.context = application.run());
    then(runListener).should().starting(any(), any(), any());
    then(runListener).should().contextPrepared(this.context);
    then(runListener).should().ready(eq(this.context), any());
    assertThat(this.context.isRunning()).isTrue();
  }

  @Test
  void withCallableHookRunsWithHook() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    ApplicationStartupListener runListener = Mockito.mock(ApplicationStartupListener.class);
    ApplicationHook hook = app -> runListener;
    this.context = Application.withHook(hook, () -> application.run());

    then(runListener).should().starting(any(), any(), any());
    then(runListener).should().contextPrepared(this.context);
    then(runListener).should().ready(eq(this.context), any());
    assertThat(this.context.isRunning()).isTrue();
  }

  @Test
  @SuppressWarnings({ "rawtypes", "unchecked" })
  void withHookWhenHookThrowsAbandonedRunExceptionAbandonsRun() {
    Application application = new Application(ExampleConfig.class);
    ApplicationListener listener = mock(ApplicationListener.class);
    application.addListeners(listener);
    application.setApplicationType(ApplicationType.NORMAL);
    ApplicationStartupListener runListener = spy(new ApplicationStartupListener() {

      @Override
      public void contextLoaded(ConfigurableApplicationContext context) {
        throw new Application.AbandonedRunException(context);
      }

    });
    ApplicationHook hook = (app) -> runListener;
    assertThatExceptionOfType(Application.AbandonedRunException.class)
            .isThrownBy(() -> Application.withHook(hook, () -> application.run()))
            .satisfies((ex) -> assertThat(ex.getApplicationContext().isRunning()).isFalse());

    then(runListener).should().starting(any(), any(), any());
    then(runListener).should().contextPrepared(any());
    then(runListener).should(never()).ready(any(), any());
    then(runListener).should(never()).failed(any(), any());
    then(listener).should().onApplicationEvent(any(ApplicationStartingEvent.class));
    then(listener).should().onApplicationEvent(any(ApplicationEnvironmentPreparedEvent.class));
    then(listener).should().onApplicationEvent(any(ApplicationPreparedEvent.class));
    then(listener).should(never()).onApplicationEvent(any(ApplicationReadyEvent.class));
    then(listener).should(never()).onApplicationEvent(any(ApplicationFailedEvent.class));
  }

  @Test
  void shouldRegisterHints() {
    RuntimeHints hints = new RuntimeHints();
    new Application.ApplicationRuntimeHints().registerHints(hints, getClass().getClassLoader());
    assertThat(RuntimeHintsPredicates.reflection().onType(Application.class)).accepts(hints);
    assertThat(RuntimeHintsPredicates.reflection().onMethodInvocation(Application.class, "setBannerMode"))
            .accepts(hints);
    assertThat(RuntimeHintsPredicates.reflection().onMethodInvocation(Application.class, "getSources")).accepts(hints);
    assertThat(RuntimeHintsPredicates.reflection().onMethodInvocation(Application.class, "setSources")).accepts(hints);
    assertThat(RuntimeHintsPredicates.reflection().onMethod(Application.class, "load")).accepts(hints);
  }

  @Test
  void shouldUseAotInitializer() {
    Application application = new Application(ExampleAotProcessedMainClass.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setMainApplicationClass(ExampleAotProcessedMainClass.class);
    System.setProperty(AotDetector.AOT_ENABLED, "true");
    try {
      ApplicationContext context = application.run();
      assertThat(context.getBean("test")).isEqualTo("test");
    }
    finally {
      System.clearProperty(AotDetector.AOT_ENABLED);
    }
  }

  @Test
  void fromReturnsApplicationContext() {
    this.context = Application.from(ExampleFromMainMethod::main)
            .with(ExampleAdditionalConfig.class)
            .run()
            .getApplicationContext();
    assertThat(this.context).isNotNull();
  }

  @Test
  void fromWithMultipleApplicationsOnlyAppliesAdditionalSourcesOnce() {
    this.context = Application.from(MultipleApplicationsMainMethod::main)
            .with(SingleUseAdditionalConfig.class)
            .run()
            .getApplicationContext();
    assertThatNoException().isThrownBy(() -> this.context.getBean(SingleUseAdditionalConfig.class));
  }

  @Test
  void fromAppliesProfiles() {
    this.context = Application.from(ExampleFromMainMethod::main)
            .with(ProfileConfig.class)
            .withAdditionalProfiles("custom")
            .run()
            .getApplicationContext();
    assertThat(this.context).isNotNull();
    assertThat(this.context.getBeanProvider(Example.class).getIfAvailable()).isNotNull();
  }

  @Test
  void shouldStartDaemonThreadIfKeepAliveIsEnabled() {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    this.context = application.run("--app.main.keep-alive=true");
    Set<Thread> threads = getCurrentThreads();
    assertThat(threads).filteredOn((thread) -> thread.getName().equals("keep-alive"))
            .singleElement()
            .satisfies((thread) -> assertThat(thread.isDaemon()).isFalse());
  }

  @Test
  void shouldStopKeepAliveThreadIfContextIsClosed() {
    Application application = Application.forNormalApplication(ExampleConfig.class)
            .keepAlive().application();
    assertThat(application.isKeepAlive()).isTrue();
    this.context = application.run();
    assertThat(getCurrentThreads()).filteredOn((thread) -> thread.getName().equals("keep-alive")).isNotEmpty();
    this.context.close();
    Awaitility.await()
            .atMost(Duration.ofSeconds(30))
            .untilAsserted(() -> assertThat(getCurrentThreads())
                    .filteredOn((thread) -> thread.getName().equals("keep-alive")));
  }

  @Test
  void shouldNotStopKeepAliveThreadIfChildContextIsClosed() throws InterruptedException {
    Application application = new Application(ExampleConfig.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setKeepAlive(true);
    this.context = application.run();
    Thread keepAlive = getCurrentThreads().stream()
            .filter((thread) -> thread.getName().equals("keep-alive"))
            .findFirst()
            .orElseThrow();
    AnnotationConfigApplicationContext child = new AnnotationConfigApplicationContext();
    child.setParent(this.context);
    child.refresh();
    child.close();
    keepAlive.join(250);
    assertThat(keepAlive.isAlive()).isTrue();
  }

  @Test
  void shouldReportFriendlyErrorIfAotInitializerNotFound() {
    Application application = new Application(TestApplication.class);
    application.setApplicationType(ApplicationType.NORMAL);
    application.setMainApplicationClass(TestApplication.class);
    System.setProperty(AotDetector.AOT_ENABLED, "true");
    try {
      assertThatExceptionOfType(AotInitializerNotFoundException.class).isThrownBy(application::run)
              .withMessageMatching("^.+AOT initializer .+ could not be found$");
    }
    finally {
      System.clearProperty(AotDetector.AOT_ENABLED);
    }
  }

  @Test
  void fromRunsWithAdditionalSources() {
    assertThat(ExampleAdditionalConfig.local.get()).isNull();
    Application.from(ExampleFromMainMethod::main).with(ExampleAdditionalConfig.class).run();
    assertThat(ExampleAdditionalConfig.local.get()).isNotNull();
    ExampleAdditionalConfig.local.remove();
  }

  @Test
  void bannerModeShouldBeConsoleIfStructuredLoggingIsNotEnabled() {
    Application application = new Application();
    assertThat(application.determineBannerMode(new MockEnvironment())).isEqualTo(Banner.Mode.CONSOLE);
  }

  @Test
  void bannerModeShouldBeOffIfStructuredLoggingIsEnabled() {
    Application application = new Application();

    MockEnvironment environment = new MockEnvironment();
    environment.setProperty("logging.structured.format.console", "ecs");
    assertThat(application.determineBannerMode(environment)).isEqualTo(Banner.Mode.OFF);
  }

  private <S extends AvailabilityState> ArgumentMatcher<ApplicationEvent> isAvailabilityChangeEventWithState(
          S state) {
    return (argument) -> (argument instanceof AvailabilityChangeEvent<?>)
            && ((AvailabilityChangeEvent<?>) argument).getState().equals(state);
  }

  private <E extends ApplicationEvent> AtomicReference<E> addListener(Application application,
          Class<E> eventType) {
    AtomicReference<E> reference = new AtomicReference<>();
    application.addListeners(new TestEventListener<>(eventType, reference));
    return reference;
  }

  private Condition<ConfigurableEnvironment> matchingPropertySource(final Class<?> propertySourceClass,
          final String name) {

    return new Condition<>("has property source") {

      @Override
      public boolean matches(ConfigurableEnvironment value) {
        for (PropertySource<?> source : value.getPropertySources()) {
          if (propertySourceClass.isInstance(source) && (name == null || name.equals(source.getName()))) {
            return true;
          }
        }
        return false;
      }

    };
  }

  private Condition<ConfigurableApplicationContext> runTestRunnerBean(final String name) {
    return new Condition<>("run testrunner bean") {

      @Override
      public boolean matches(ConfigurableApplicationContext value) {
        return value.getBean(name, AbstractTestRunner.class).hasRun();
      }

    };
  }

  private Set<Thread> getCurrentThreads() {
    return Thread.getAllStackTraces().keySet();
  }

  static class TestEventListener<E extends ApplicationEvent> implements SmartApplicationListener {

    private final Class<E> eventType;

    private final AtomicReference<E> reference;

    TestEventListener(Class<E> eventType, AtomicReference<E> reference) {
      this.eventType = eventType;
      this.reference = reference;
    }

    @Override
    public boolean supportsEventType(Class<? extends ApplicationEvent> eventType) {
      return this.eventType.isAssignableFrom(eventType);
    }

    @Override
    @SuppressWarnings("unchecked")
    public void onApplicationEvent(ApplicationEvent event) {
      this.reference.set((E) event);
    }

  }

  @Configuration
  static class InaccessibleConfiguration {

    private InaccessibleConfiguration() {
    }

    @Component
    String foo() {
      return "foo";
    }

  }

  static class SpyApplicationContext extends AnnotationConfigApplicationContext {

    ConfigurableApplicationContext applicationContext = spy(new AnnotationConfigApplicationContext());

    @Override
    public void registerShutdownHook() {
      this.applicationContext.registerShutdownHook();
    }

    ConfigurableApplicationContext getApplicationContext() {
      return this.applicationContext;
    }

    @Override
    public void close() {
      this.applicationContext.close();
      super.close();
    }

  }

  static class TestApplication extends Application {

    private ApplicationBeanDefinitionLoader loader;

    private boolean useMockLoader;

    private Banner.Mode bannerMode;

    TestApplication(Class<?>... primarySources) {
      super(primarySources);
    }

    TestApplication(ResourceLoader resourceLoader, Class<?>... primarySources) {
      super(resourceLoader, primarySources);
    }

    void setUseMockLoader(boolean useMockLoader) {
      this.useMockLoader = useMockLoader;
    }

    @Override
    protected ApplicationBeanDefinitionLoader createBeanDefinitionLoader(BeanDefinitionRegistry registry, Object[] sources) {
      if (this.useMockLoader) {
        this.loader = Mockito.mock(ApplicationBeanDefinitionLoader.class);
      }
      else {
        this.loader = spy(super.createBeanDefinitionLoader(registry, sources));
      }
      return this.loader;
    }

    ApplicationBeanDefinitionLoader getLoader() {
      return this.loader;
    }

    @Override
    public void setBannerMode(Banner.@Nullable Mode bannerMode) {
      super.setBannerMode(bannerMode);
      this.bannerMode = bannerMode;
    }

    Banner.Mode getBannerMode() {
      return this.bannerMode;
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ExampleConfig {

    @Bean
    String someBean() {
      return "test";
    }

    @Bean
    MockWebServerFactory mockWebServerFactory() {
      return new MockWebServerFactory();
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class OverrideConfig {

    @Bean
    String someBean() {
      return "override";
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class BrokenPostConstructConfig {

    @Bean
    Thing thing() {
      return new Thing();
    }

    static class Thing {

      @PostConstruct
      void boom() {
        throw new IllegalStateException();
      }

    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ListenerConfig {

    @Bean
    ApplicationListener<?> testApplicationListener() {
      return mock(ApplicationListener.class);
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class Multicaster {

    @Bean(name = AbstractApplicationContext.APPLICATION_EVENT_MULTICASTER_BEAN_NAME)
    ApplicationEventMulticaster applicationEventMulticaster() {
      return spy(new SimpleApplicationEventMulticaster());
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class FailingConfig {

    @Bean
    Object fail() {
      throw new RuntimeException("ExpectedError");
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class CommandLineRunConfig {

    @Bean
    TestCommandLineRunner runnerC() {
      return new TestCommandLineRunner(Ordered.LOWEST_PRECEDENCE, "runnerB", "runnerA");
    }

    @Bean
    TestApplicationRunner runnerB() {
      return new TestApplicationRunner(Ordered.LOWEST_PRECEDENCE - 1, "runnerA");
    }

    @Bean
    TestCommandLineRunner runnerA() {
      return new TestCommandLineRunner(Ordered.HIGHEST_PRECEDENCE);
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class BeanDefinitionOrderRunnerConfig {

    private final List<String> runners = new ArrayList<>();

    @Bean
    @Order(Ordered.LOWEST_PRECEDENCE - 1)
    ApplicationRunner runnerB() {
      return (args) -> this.runners.add("runnerB");
    }

    @Bean
    @Order
    CommandLineRunner runnerC() {
      return (args) -> this.runners.add("runnerC");
    }

    @Bean
    @Order(Ordered.HIGHEST_PRECEDENCE)
    CommandLineRunner runnerA() {
      return (args) -> this.runners.add("runnerA");
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ExitCodeCommandLineRunConfig {

    @Bean
    CommandLineRunner runner() {
      return (args) -> {
        throw new IllegalStateException(new ExitStatusException());
      };
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class MappedExitCodeCommandLineRunConfig {

    @Bean
    CommandLineRunner runner() {
      return (args) -> {
        throw new IllegalStateException();
      };
    }

    @Bean
    ExitCodeExceptionMapper exceptionMapper() {
      return (exception) -> {
        if (exception instanceof IllegalStateException) {
          return 11;
        }
        return 0;
      };
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class RefreshFailureConfig {

    @PostConstruct
    void fail() {
      throw new RefreshFailureException();
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class LazyInitializationConfig {

    @Bean
    AtomicInteger counter() {
      return new AtomicInteger();
    }

    @Bean
    LazyBean lazyBean(AtomicInteger counter) {
      return new LazyBean(counter);
    }

    static class LazyBean {

      LazyBean(AtomicInteger counter) {
        counter.incrementAndGet();
      }

    }

  }

  @Configuration(proxyBeanMethods = false)
  static class NotLazyInitializationConfig {

    @Bean
    AtomicInteger counter() {
      return new AtomicInteger();
    }

    @Bean
    @Lazy(false)
    NotLazyBean NotLazyBean(AtomicInteger counter) {
      return new NotLazyBean(counter);
    }

    static class NotLazyBean {

      NotLazyBean(AtomicInteger counter) {
        counter.getAndIncrement();
      }

    }

  }

  @Configuration(proxyBeanMethods = false)
  static class LazyInitializationExcludeFilterConfig {

    @Bean
    AtomicInteger counter() {
      return new AtomicInteger();
    }

    @Bean
    NotLazyBean notLazyBean(AtomicInteger counter) {
      return new NotLazyBean(counter);
    }

    @Bean
    static infra.context.support.LazyInitializationExcludeFilter lazyInitializationExcludeFilter() {
      return infra.context.support.LazyInitializationExcludeFilter.forBeanTypes(NotLazyBean.class);
    }

  }

  static class NotLazyBean {

    NotLazyBean(AtomicInteger counter) {
      counter.getAndIncrement();
    }

  }

  @SuppressWarnings("serial")
  static class ExitStatusException extends RuntimeException implements ExitCodeGenerator {

    @Override
    public int getExitCode() {
      return 11;
    }

  }

  @SuppressWarnings("serial")
  static class RefreshFailureException extends RuntimeException {

  }

  abstract static class AbstractTestRunner implements ApplicationContextAware, Ordered {

    private final String[] expectedBefore;

    private ApplicationContext applicationContext;

    private final int order;

    private boolean run;

    AbstractTestRunner(int order, String... expectedBefore) {
      this.expectedBefore = expectedBefore;
      this.order = order;
    }

    @Override
    public void setApplicationContext(ApplicationContext applicationContext) {
      this.applicationContext = applicationContext;
    }

    @Override
    public int getOrder() {
      return this.order;
    }

    void markAsRan() {
      this.run = true;
      for (String name : this.expectedBefore) {
        AbstractTestRunner bean = this.applicationContext.getBean(name, AbstractTestRunner.class);
        assertThat(bean.hasRun()).isTrue();
      }
    }

    boolean hasRun() {
      return this.run;
    }

  }

  static class TestCommandLineRunner extends AbstractTestRunner implements CommandLineRunner {

    TestCommandLineRunner(int order, String... expectedBefore) {
      super(order, expectedBefore);
    }

    @Override
    public void run(String... args) {
      markAsRan();
    }

  }

  static class TestApplicationRunner extends AbstractTestRunner implements ApplicationRunner {

    TestApplicationRunner(int order, String... expectedBefore) {
      super(order, expectedBefore);
    }

    @Override
    public void run(ApplicationArguments args) {
      markAsRan();
    }

  }

  static class ExitCodeListener implements ApplicationListener<ExitCodeEvent> {

    private Integer exitCode;

    @Override
    public void onApplicationEvent(ExitCodeEvent event) {
      this.exitCode = event.getExitCode();
    }

    Integer getExitCode() {
      return this.exitCode;
    }

  }

  static class MockResourceLoader implements ResourceLoader {

    private final Map<String, Resource> resources = new HashMap<>();

    void addResource(String source, String path) {
      this.resources.put(source, new ClassPathResource(path, getClass()));
    }

    @Override
    public Resource getResource(String path) {
      Resource resource = this.resources.get(path);
      return (resource != null) ? resource : new ClassPathResource("doesnotexist");
    }

    @Override
    public ClassLoader getClassLoader() {
      return getClass().getClassLoader();
    }

  }

  static class TestApplicationListener implements ApplicationListener<ApplicationEvent> {

    private final MultiValueMap<Class<?>, ApplicationEvent> events = new LinkedMultiValueMap<>();

    @Override
    public void onApplicationEvent(ApplicationEvent event) {
      this.events.add(event.getClass(), event);
    }

    @SuppressWarnings("unchecked")
    <E extends ApplicationEvent> E getEvent(Class<E> type) {
      return (E) this.events.get(type).get(0);
    }

  }

  static class Example {

  }

  @FunctionalInterface
  interface ExampleConfigurer {

    void configure(Example example);

  }

  @Configuration(proxyBeanMethods = false)
  static class ExampleProducerConfiguration {

    @Bean
    Example example(ObjectProvider<ExampleConfigurer> configurers) {
      Example example = new Example();
      configurers.orderedStream().forEach((configurer) -> configurer.configure(example));
      return example;
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class ExampleConsumerConfiguration {

    @Autowired
    Example example;

    @Bean
    ExampleConfigurer configurer() {
      return (example) -> {
      };
    }

  }

  static class ExampleFromMainMethod {

    static void main(String[] args) {
      Application application = new Application(ExampleConfig.class);
      application.setApplicationType(ApplicationType.NORMAL);
      application.run(args);
    }

  }

  @Configuration
  static class ExampleAdditionalConfig {

    static ThreadLocal<ExampleAdditionalConfig> local = new ThreadLocal<>();

    ExampleAdditionalConfig() {
      local.set(this);
    }

  }

  static class MultipleApplicationsMainMethod {

    static void main(String[] args) {
      Application application = new Application(ExampleConfig.class);
      application.setApplicationType(ApplicationType.NORMAL);
      application.addListeners(new ApplicationListener<ApplicationEnvironmentPreparedEvent>() {

        @Override
        public void onApplicationEvent(ApplicationEnvironmentPreparedEvent event) {
          ApplicationBuilder builder = new ApplicationBuilder(
                  InnerApplicationConfiguration.class);
          builder.type(ApplicationType.NORMAL);
          builder.run().close();
        }

      });
      application.run(args);
    }

    static class InnerApplicationConfiguration {

    }

  }

  @Configuration
  static class SingleUseAdditionalConfig {

    private static AtomicBoolean used = new AtomicBoolean(false);

    SingleUseAdditionalConfig() {
      if (!used.compareAndSet(false, true)) {
        throw new IllegalStateException("Single-use configuration has already been used");
      }
    }

  }

  static class ExampleAotProcessedMainClass {

  }

  static class ExampleAotProcessedMainClass__ApplicationContextInitializer
          implements ApplicationContextInitializer {

    @Override
    public void initialize(ConfigurableApplicationContext applicationContext) {
      applicationContext.getBeanFactory().registerSingleton("test", "test");
    }

  }

  @Configuration
  static class ProfileConfig {

    @Bean
    @Profile("custom")
    Example example() {
      return new Example();
    }

  }

  @Configuration(proxyBeanMethods = false)
  static class BrokenBeanFactoryPostProcessing {

    @Bean
    static BeanFactoryPostProcessor brokenBeanFactoryPostProcessor() {
      return (beanFactory) -> {
        throw new ApplicationContextException("broken");
      };
    }

  }
}
