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

package infra.app.builder;

import org.assertj.core.api.InstanceOfAssertFactories;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.net.URL;
import java.net.URLClassLoader;
import java.util.Collections;
import java.util.concurrent.atomic.AtomicBoolean;

import infra.app.Application;
import infra.app.ApplicationArguments;
import infra.app.ApplicationContextFactory;
import infra.app.ApplicationShutdownHookInstance;
import infra.app.ApplicationType;
import infra.app.Banner;
import infra.app.builder.ParentContextApplicationContextInitializer.ParentContextAvailableEvent;
import infra.app.builder.ParentContextCloserApplicationListener.ContextCloserListener;
import infra.context.ApplicationContext;
import infra.context.ConfigurableApplicationContext;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Configuration;
import infra.context.event.ContextClosedEvent;
import infra.context.support.StaticApplicationContext;
import infra.core.env.ConfigurableEnvironment;
import infra.core.env.Profiles;
import infra.test.classpath.resources.WithResource;
import infra.core.env.StandardEnvironment;
import infra.core.io.DefaultResourceLoader;
import infra.core.io.ResourceLoader;
import infra.util.StringUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ApplicationBuilderTests {

  private ConfigurableApplicationContext context;

  @AfterEach
  void close() {
    close(this.context);
    ApplicationShutdownHookInstance.reset();
  }

  private void close(ApplicationContext context) {
    if (context != null) {
      if (context instanceof ConfigurableApplicationContext configurableContext) {
        configurableContext.close();
      }
      close(context.getParent());
    }
  }

  @Test
  @WithResource(name = "application.properties", content = "foo=bucket")
  void profileAndProperties() {
    ApplicationBuilder application = new ApplicationBuilder().sources(ExampleConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(StaticApplicationContext.class))
            .profiles("foo")
            .properties("foo=bar");
    this.context = application.run();
    assertThat(this.context).isInstanceOf(StaticApplicationContext.class);
    assertThat(this.context.getEnvironment().getProperty("foo")).isEqualTo("bucket");
    assertThat(this.context.getEnvironment().acceptsProfiles(Profiles.parse("foo"))).isTrue();
  }

  @Test
  void propertiesAsMap() {
    ApplicationBuilder application = new ApplicationBuilder().sources(ExampleConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(StaticApplicationContext.class))
            .properties(Collections.singletonMap("bar", "foo"));
    this.context = application.run();
    assertThat(this.context.getEnvironment().getProperty("bar")).isEqualTo("foo");
  }

  @Test
  void propertiesAsProperties() {
    ApplicationBuilder application = new ApplicationBuilder().sources(ExampleConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(StaticApplicationContext.class))
            .properties(StringUtils.splitArrayElementsIntoProperties(new String[] { "bar=foo" }, "="));
    this.context = application.run();
    assertThat(this.context.getEnvironment().getProperty("bar")).isEqualTo("foo");
  }

  @Test
  void propertiesWithRepeatSeparator() {
    ApplicationBuilder application = new ApplicationBuilder().sources(ExampleConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(StaticApplicationContext.class))
            .properties("one=c:\\logging.file.name", "two=a:b", "three:c:\\logging.file.name", "four:a:b");
    this.context = application.run();
    ConfigurableEnvironment environment = this.context.getEnvironment();
    assertThat(environment.getProperty("one")).isEqualTo("c:\\logging.file.name");
    assertThat(environment.getProperty("two")).isEqualTo("a:b");
    assertThat(environment.getProperty("three")).isEqualTo("c:\\logging.file.name");
    assertThat(environment.getProperty("four")).isEqualTo("a:b");
  }

  @Test
  void specificApplicationContextFactory() {
    ApplicationBuilder application = new ApplicationBuilder().sources(ExampleConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(StaticApplicationContext.class));
    this.context = application.run();
    assertThat(this.context).isInstanceOf(StaticApplicationContext.class);
  }

  @Test
  void parentContextCreationThatIsRunDirectly() {
    ApplicationBuilder application = new ApplicationBuilder(ChildConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    application.parent(ExampleConfig.class);
    this.context = application.run("foo.bar=baz");
    then(((SpyApplicationContext) this.context).getApplicationContext()).should()
            .setParent(any(ApplicationContext.class));
    assertThat(ApplicationShutdownHookInstance.get()).didNotRegisterApplicationContext(this.context);
    assertThat(this.context.getParent().getBean(ApplicationArguments.class).getNonOptionArgs())
            .contains("foo.bar=baz");
    assertThat(this.context.getBean(ApplicationArguments.class).getNonOptionArgs()).contains("foo.bar=baz");
  }

  @Test
  void parentContextCreationThatIsBuiltThenRun() {
    ApplicationBuilder application = new ApplicationBuilder(ChildConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    application.parent(ExampleConfig.class);
    this.context = application.build("a=alpha").run("b=bravo");
    then(((SpyApplicationContext) this.context).getApplicationContext()).should()
            .setParent(any(ApplicationContext.class));
    assertThat(ApplicationShutdownHookInstance.get()).didNotRegisterApplicationContext(this.context);
    assertThat(this.context.getParent().getBean(ApplicationArguments.class).getNonOptionArgs()).contains("a=alpha");
    assertThat(this.context.getBean(ApplicationArguments.class).getNonOptionArgs()).contains("b=bravo");
  }

  @Test
  void parentContextCreationWithChildShutdown() {
    ApplicationBuilder application = new ApplicationBuilder(ChildConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class))
            .registerShutdownHook(true);
    application.parent(ExampleConfig.class);
    this.context = application.run();
    then(((SpyApplicationContext) this.context).getApplicationContext()).should()
            .setParent(any(ApplicationContext.class));
    assertThat(ApplicationShutdownHookInstance.get()).registeredApplicationContext(this.context);
  }

  @Test
  void contextWithClassLoader() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    ClassLoader classLoader = new URLClassLoader(new URL[0], getClass().getClassLoader());
    application.resourceLoader(new DefaultResourceLoader(classLoader));
    this.context = application.run();
    assertThat(this.context.getClassLoader()).isEqualTo(classLoader);
  }

  @Test
  void parentContextWithClassLoader() {
    ApplicationBuilder application = new ApplicationBuilder(ChildConfig.class)
            .contextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    ClassLoader classLoader = new URLClassLoader(new URL[0], getClass().getClassLoader());
    application.resourceLoader(new DefaultResourceLoader(classLoader));
    application.parent(ExampleConfig.class);
    this.context = application.run();
    assertThat(((SpyApplicationContext) this.context).getResourceLoader().getClassLoader()).isEqualTo(classLoader);
  }

  @Test
  void parentFirstCreation() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class)
            .child(ChildConfig.class);
    application.contextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    this.context = application.run();
    then(((SpyApplicationContext) this.context).getApplicationContext()).should()
            .setParent(any(ApplicationContext.class));
    assertThat(ApplicationShutdownHookInstance.get()).didNotRegisterApplicationContext(this.context);
  }

  @Test
  @WithResource(name = "application-node.properties", content = "bar=spam")
  void parentFirstCreationWithProfileAndDefaultArgs() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class).profiles("node")
            .properties("transport=redis")
            .child(ChildConfig.class)
            .type(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(this.context.getEnvironment().acceptsProfiles(Profiles.parse("node"))).isTrue();
    assertThat(this.context.getEnvironment().getProperty("transport")).isEqualTo("redis");
    assertThat(this.context.getParent().getEnvironment().acceptsProfiles(Profiles.parse("node"))).isTrue();
    assertThat(this.context.getParent().getEnvironment().getProperty("transport")).isEqualTo("redis");
    // only defined in node profile
    assertThat(this.context.getEnvironment().getProperty("bar")).isEqualTo("spam");
  }

  @Test
  void parentFirstWithDifferentProfile() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class).profiles("node")
            .properties("transport=redis")
            .child(ChildConfig.class)
            .profiles("admin")
            .type(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(this.context.getEnvironment().acceptsProfiles(Profiles.parse("node", "admin"))).isTrue();
    assertThat(this.context.getParent().getEnvironment().acceptsProfiles(Profiles.parse("admin"))).isFalse();
  }

  @Test
  void parentWithDifferentProfile() {
    ApplicationBuilder shared = new ApplicationBuilder(ExampleConfig.class).profiles("node")
            .properties("transport=redis");
    ApplicationBuilder application = shared.child(ChildConfig.class)
            .profiles("admin")
            .type(ApplicationType.NORMAL);
    shared.profiles("parent");
    this.context = application.run();
    assertThat(this.context.getEnvironment().acceptsProfiles(Profiles.parse("node", "admin"))).isTrue();
    assertThat(this.context.getParent().getEnvironment().acceptsProfiles(Profiles.parse("node", "parent"))).isTrue();
    assertThat(this.context.getParent().getEnvironment().acceptsProfiles(Profiles.parse("admin"))).isFalse();
  }

  @Test
  void parentFirstWithDifferentProfileAndExplicitEnvironment() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class)
            .environment(new StandardEnvironment())
            .profiles("node")
            .properties("transport=redis")
            .child(ChildConfig.class)
            .profiles("admin")
            .type(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(this.context.getEnvironment().acceptsProfiles(Profiles.parse("node", "admin"))).isTrue();
    // Now they share an Environment explicitly so there's no way to keep the profiles
    // separate
    assertThat(this.context.getParent().getEnvironment().acceptsProfiles(Profiles.parse("admin"))).isTrue();
  }

  @Test
  void parentContextIdentical() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class);
    application.parent(ExampleConfig.class);
    application.contextFactory(ApplicationContextFactory.forClass(SpyApplicationContext.class));
    this.context = application.run();
    then(((SpyApplicationContext) this.context).getApplicationContext()).should()
            .setParent(any(ApplicationContext.class));
  }

  @Test
  void initializersCreatedOnce() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class)
            .type(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(application.application().getInitializers()).hasSize(5);
  }

  @Test
  void initializersCreatedOnceForChild() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class)
            .child(ChildConfig.class)
            .type(ApplicationType.NORMAL);
    this.context = application.run();
    assertThat(application.application().getInitializers()).hasSize(6);
  }

  @Test
  void initializersIncludeDefaults() {
    ApplicationBuilder application = ApplicationBuilder.forSources(ExampleConfig.class)
            .type(ApplicationType.NORMAL)
            .initializers((ConfigurableApplicationContext context) -> {

            });
    this.context = application.run();
    assertThat(application.application().getInitializers()).hasSize(6);
  }

  @Test
  void sourcesWithBoundSources() {
    ApplicationBuilder application = new ApplicationBuilder()
            .type(ApplicationType.NORMAL)
            .sources(ExampleConfig.class)
            .properties("app.main.sources=" + ChildConfig.class.getName());
    this.context = application.run();
    this.context.getBean(ExampleConfig.class);
    this.context.getBean(ChildConfig.class);
  }

  @Test
  void addBootstrapRegistryInitializer() {
    ApplicationBuilder application = new ApplicationBuilder(ExampleConfig.class)
            .type(ApplicationType.NORMAL)
            .addBootstrapRegistryInitializer(context -> context.addCloseListener(
                    event -> event.getApplicationContext().getBeanFactory().registerSingleton("test", "infra")));
    this.context = application.run();
    assertThat(this.context.getBean("test")).isEqualTo("infra");
  }

  @Test
  void setEnvironmentPrefix() {
    ApplicationBuilder builder = new ApplicationBuilder(ExampleConfig.class).environmentPrefix("test");
    assertThat(builder.application().getEnvironmentPrefix()).isEqualTo("test");
  }

  @Test
  void siblingsShareTheRunningParentAndFirstSiblingReceivesStartupArguments() {
    var first = new ApplicationBuilder(ChildConfig.class).type(ApplicationType.NORMAL).registerShutdownHook(false);
    var parent = first.parent(ExampleConfig.class).registerShutdownHook(false);
    assertThat(first.parent(StringBuilder.class)).isSameAs(parent);
    first.properties("shared=value", "flag");
    assertThat(first.context()).isNull();

    try (var parentContext = parent.run()) {
      var second = first.sibling(new Class<?>[] { ChildConfig.class }, "--first-only=true")
              .type(ApplicationType.NORMAL).registerShutdownHook(false);
      try (var firstContext = first.context(); var secondContext = second.run()) {
        var third = first.sibling(ChildConfig.class).type(ApplicationType.NORMAL).registerShutdownHook(false);
        try (var thirdContext = third.run()) {
          assertThat(firstContext.getParent()).isSameAs(parentContext);
          assertThat(secondContext.getParent()).isSameAs(parentContext);
          assertThat(thirdContext.getParent()).isSameAs(parentContext);
          assertThat(firstContext.getEnvironment().getProperty("first-only")).isEqualTo("true");
          assertThat(secondContext.getEnvironment().getProperty("first-only")).isNull();
          assertThat(parentContext.getEnvironment().getProperty("shared")).isEqualTo("value");
          assertThat(thirdContext.getEnvironment().getProperty("flag")).isEmpty();
          assertThat(parentContext.getBean(StringBuilder.class)).isNotNull();
        }
      }
    }
  }

  @Test
  void rejectsCreatingASiblingWithoutAParent() {
    var builder = new ApplicationBuilder(ExampleConfig.class).type(ApplicationType.NORMAL).registerShutdownHook(false);
    try (var running = builder.run()) {
      assertThatIllegalStateException().isThrownBy(() -> builder.sibling(ChildConfig.class))
              .withMessageContaining("No parent defined yet");
    }
  }

  @Test
  void canAttachToAnExistingParentAndCustomizeStartup() {
    var bannerPrinted = new AtomicBoolean();
    try (var parent = new AnnotationConfigApplicationContext(ExampleConfig.class)) {
      var builder = ApplicationBuilder.forSources(new DefaultResourceLoader(), ChildConfig.class)
              .parent(parent)
              .type(ApplicationType.NORMAL)
              .main(ExampleConfig.class)
              .bannerMode(Banner.Mode.CONSOLE)
              .banner((environment, source, output) -> bannerPrinted.set(source == ExampleConfig.class))
              .beanNameGenerator((definition, registry) -> "customChild")
              .logStartupInfo(false)
              .headless(false)
              .lazyInitialization(true)
              .allowCircularReferences(true)
              .setAddConversionService(false)
              .addCommandLineProperties(false)
              .registerShutdownHook(false);

      try (var child = builder.run("--ignored=true")) {
        assertThat(child.getParent()).isSameAs(parent);
        assertThat(child.getEnvironment().getProperty("ignored")).isNull();
        assertThat(child.getBeanFactory().containsSingleton("customChild")).isFalse();
        assertThat(child.getBean("customChild")).isInstanceOf(ChildConfig.class);
        assertThat(bannerPrinted).isTrue();
      }
    }
  }

  @Test
  void contextCloserIgnoresUnrelatedContextsAndClosesAnActiveChildOnlyOnce() {
    var parent = mock(ConfigurableApplicationContext.class);
    var child = mock(ConfigurableApplicationContext.class);
    var unrelated = mock(ConfigurableApplicationContext.class);
    given(child.getParent()).willReturn(parent);
    given(child.isActive()).willReturn(true, false);
    var listener = new ParentContextCloserApplicationListener();
    listener.setApplicationContext(child);

    listener.onApplicationEvent(new ParentContextAvailableEvent(unrelated));
    then(parent).shouldHaveNoInteractions();
    listener.onApplicationEvent(new ParentContextAvailableEvent(child));

    var closer = listener.createContextCloserListener(child);
    then(parent).should().addApplicationListener(closer);
    closer.onApplicationEvent(new ContextClosedEvent(unrelated));
    then(child).should(never()).close();
    closer.onApplicationEvent(new ContextClosedEvent(parent));
    closer.onApplicationEvent(new ContextClosedEvent(parent));
    then(child).should().close();
    assertThat(closer.equals(closer)).isTrue();
    assertThat(closer.equals(null)).isFalse();
    assertThat(closer).isNotEqualTo(parent).isNotEqualTo(new ContextCloserListener(unrelated));
  }

  @Test
  void customApplicationWithResourceLoader() {
    ResourceLoader resourceLoader = mock(ResourceLoader.class);
    ApplicationBuilder applicationBuilder = new ApplicationBuilder(resourceLoader,
            ExampleConfig.class) {
      @Override
      protected Application createApplication(ResourceLoader resourceLoader, Class<?>... sources) {
        return new CustomApplication(resourceLoader, sources);
      }
    };
    Application application = applicationBuilder.build();
    assertThat(application).asInstanceOf(InstanceOfAssertFactories.type(CustomApplication.class))
            .satisfies((customApp) -> assertThat(customApp.resourceLoader).isEqualTo(resourceLoader));
  }

  @Configuration(proxyBeanMethods = false)
  static class ExampleConfig {

  }

  @Configuration(proxyBeanMethods = false)
  static class ChildConfig {

  }

  static class CustomApplication extends Application {

    private final ResourceLoader resourceLoader;

    CustomApplication(ResourceLoader resourceLoader, Class<?>... primarySources) {
      super(resourceLoader, primarySources);
      this.resourceLoader = resourceLoader;
    }

  }

  static class SpyApplicationContext extends AnnotationConfigApplicationContext {

    private final ConfigurableApplicationContext applicationContext = spy(new AnnotationConfigApplicationContext());

    private ResourceLoader resourceLoader;

    @Override
    public void setParent(ApplicationContext parent) {
      this.applicationContext.setParent(parent);
    }

    ConfigurableApplicationContext getApplicationContext() {
      return this.applicationContext;
    }

    @Override
    public void setResourceLoader(ResourceLoader resourceLoader) {
      super.setResourceLoader(resourceLoader);
      this.resourceLoader = resourceLoader;
    }

    ResourceLoader getResourceLoader() {
      return this.resourceLoader;
    }

    @Override
    public void close() {
      super.close();
      this.applicationContext.close();
    }

    @Override
    public ApplicationContext getParent() {
      return this.applicationContext.getParent();
    }

  }

}
