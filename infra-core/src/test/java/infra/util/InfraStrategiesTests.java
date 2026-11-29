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

package infra.util;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Disabled;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

import java.io.File;
import java.lang.reflect.Modifier;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;
import java.util.ServiceLoader;

import infra.lang.DummyFactory;
import infra.lang.MyDummyFactory1;
import infra.lang.MyDummyFactory2;
import infra.util.InfraStrategies.ArgumentResolver;
import infra.util.InfraStrategies.DefaultInstantiator;
import infra.util.InfraStrategies.FailureHandler;
import infra.logging.LogMessage;
import infra.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isA;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class InfraStrategiesTests {

  @BeforeAll
  static void clearCache() {
    InfraStrategies.strategiesCache.clear();
    assertThat(InfraStrategies.strategiesCache).isEmpty();
  }

  @AfterAll
  static void checkCache() {
    assertThat(InfraStrategies.strategiesCache).hasSize(5);
    InfraStrategies.strategiesCache.clear();
  }

  @Test
  @Deprecated
  void loadFactoryNames() {
    List<String> strategyNames = InfraStrategies.findNames(DummyFactory.class, null);
    assertThat(strategyNames).containsExactlyInAnyOrder(MyDummyFactory1.class.getName(), MyDummyFactory2.class.getName());
  }

  @Test
  void loadWhenNoRegisteredImplementationsReturnsEmptyList() {
    List<Integer> factories = InfraStrategies.forDefaultResourceLocation().load(Integer.class);
    assertThat(factories).isEmpty();
  }

  @Test
  void loadWhenDuplicateRegistrationsPresentReturnsListInCorrectOrder() {
    List<DummyFactory> factories = InfraStrategies.forDefaultResourceLocation().load(DummyFactory.class);
    assertThat(factories).hasSize(2);
    assertThat(factories.get(0)).isInstanceOf(MyDummyFactory1.class);
    assertThat(factories.get(1)).isInstanceOf(MyDummyFactory2.class);
  }

  @Test
  void loadWhenPackagePrivateFactory() {
    List<DummyPackagePrivateFactory> factories =
            InfraStrategies.forDefaultResourceLocation().load(DummyPackagePrivateFactory.class);
    assertThat(factories).hasSize(1);
    assertThat(Modifier.isPublic(factories.get(0).getClass().getModifiers())).isFalse();
  }

  @Test
  void loadWhenIncompatibleTypeThrowsException() {
    assertThatIllegalArgumentException()
            .isThrownBy(() -> InfraStrategies.forDefaultResourceLocation().load(String.class))
            .withMessageContaining("Unable to instantiate strategy class "
                    + "[infra.lang.MyDummyFactory1] for strategy type [java.lang.String]");
  }

  @Test
  void loadWithLoggingFailureHandlerWhenIncompatibleTypeReturnsEmptyList() {
    Logger logger = mock(Logger.class);
    FailureHandler failureHandler = FailureHandler.logging(logger);
    List<String> factories = InfraStrategies.forDefaultResourceLocation().load(String.class, failureHandler);
    assertThat(factories).isEmpty();
  }

  @Test
  void loadWithArgumentResolverWhenNoDefaultConstructor() {
    ArgumentResolver resolver = ArgumentResolver.of(String.class, "injected");
    List<DummyFactory> list = InfraStrategies.forDefaultResourceLocation(LimitedClassLoader.constructorArgumentFactories)
            .load(DummyFactory.class, resolver);
    assertThat(list).hasSize(3);
    assertThat(list.get(0)).isInstanceOf(MyDummyFactory1.class);
    assertThat(list.get(1)).isInstanceOf(MyDummyFactory2.class);
    assertThat(list.get(2)).isInstanceOf(ConstructorArgsDummyFactory.class);
    assertThat(list).extracting(DummyFactory::getString).containsExactly("Foo", "Bar", "injected");
  }

  @Test
  void loadWhenMultipleConstructorsThrowsException() {
    ArgumentResolver resolver = ArgumentResolver.of(String.class, "injected");
    assertThatIllegalArgumentException()
            .isThrownBy(() -> InfraStrategies.forDefaultResourceLocation(LimitedClassLoader.multipleArgumentFactories)
                    .load(DummyFactory.class, resolver))
            .withMessageContaining("Unable to instantiate strategy class "
                    + "[infra.lang.MultipleConstructorArgsDummyFactory] for strategy type [infra.lang.DummyFactory]")
            .havingRootCause().withMessageContaining("Class [infra.lang.MultipleConstructorArgsDummyFactory] has no suitable constructor");
  }

  @Test
  void loadWithLoggingFailureHandlerWhenMissingArgumentDropsItem() {
    Logger logger = mock(Logger.class);
    FailureHandler failureHandler = FailureHandler.logging(logger);
    List<DummyFactory> factories = InfraStrategies.forDefaultResourceLocation(LimitedClassLoader.multipleArgumentFactories)
            .load(DummyFactory.class, failureHandler);
    assertThat(factories).hasSize(2);
    assertThat(factories.get(0)).isInstanceOf(MyDummyFactory1.class);
    assertThat(factories.get(1)).isInstanceOf(MyDummyFactory2.class);
  }

  @Test
  void loadFactoriesLoadsFromDefaultLocation() {
    List<DummyFactory> factories = InfraStrategies.find(DummyFactory.class, (ClassLoader) null);
    assertThat(factories).hasSize(2);
    assertThat(factories.get(0)).isInstanceOf(MyDummyFactory1.class);
    assertThat(factories.get(1)).isInstanceOf(MyDummyFactory2.class);
  }

  @Test
  void loadForResourceLocationWhenLocationDoesNotExistReturnsEmptyList() {
    List<DummyFactory> factories = InfraStrategies.forResourceLocation(
            "META-INF/missing/missing-infra.strategies").load(DummyFactory.class);
    assertThat(factories).isEmpty();
  }

  @Test
  void loadForResourceLocationLoadsFactories() {
    List<DummyFactory> factories = InfraStrategies.forResourceLocation(
            "META-INF/custom/custom.strategies").load(DummyFactory.class);
    assertThat(factories).hasSize(1);
    assertThat(factories.get(0)).isInstanceOf(MyDummyFactory1.class);
  }

  @Test
  void sameCachedResultIsUsedForDefaultClassLoaderAndNullClassLoader() {
    InfraStrategies forNull = InfraStrategies.forDefaultResourceLocation(null);
    InfraStrategies forDefault = InfraStrategies.forDefaultResourceLocation(ClassUtils.getDefaultClassLoader());
    assertThat(forNull).isSameAs(forDefault);
  }

  @Test
  @Disabled
  void staleClassLoaderIsUsedWithCachedResult() {
    ClassLoader defaultClassLoader = ClassUtils.getDefaultClassLoader();
    ClassLoader cl1 = new ClassLoader() {
    };
    InfraStrategies factories1 = InfraStrategies.forDefaultResourceLocation(defaultClassLoader);
    assertThat(factories1).extracting("classLoader").isEqualTo(defaultClassLoader);
    ClassLoader previousClassLoader = Thread.currentThread().getContextClassLoader();
    try {
      Thread.currentThread().setContextClassLoader(cl1);
      InfraStrategies factories2 = InfraStrategies.forDefaultResourceLocation(null);
      assertThat(factories2).extracting("classLoader").isNull();
    }
    finally {
      Thread.currentThread().setContextClassLoader(previousClassLoader);
    }
  }

  @Test
  void resourceLocationShouldBeLoadedAndCached() {
    InfraStrategies strategies1 = InfraStrategies.forResourceLocation("META-INF/test.strategies");
    InfraStrategies strategies2 = InfraStrategies.forResourceLocation("META-INF/test.strategies");
    assertThat(strategies1).isSameAs(strategies2);
  }

  @Test
  void differentClassLoadersShouldHaveSeparateCache() {
    ClassLoader loader1 = new URLClassLoader(new URL[0]);
    ClassLoader loader2 = new URLClassLoader(new URL[0]);

    InfraStrategies strategies1 = InfraStrategies.forDefaultResourceLocation(loader1);
    InfraStrategies strategies2 = InfraStrategies.forDefaultResourceLocation(loader2);

    assertThat(strategies1).isNotSameAs(strategies2);
  }

  @Test
  void defaultResourceLocationShouldLoadStrategies() {
    InfraStrategies strategies = InfraStrategies.forDefaultResourceLocation();
    List<DummyFactory> factories = strategies.load(DummyFactory.class);
    assertThat(factories).hasSize(2);
  }

  @Test
  void loadStrategiesShouldHandleEmptyResourceLocation() {
    InfraStrategies strategies = InfraStrategies.forResourceLocation("META-INF/empty.strategies");
    List<DummyFactory> factories = strategies.load(DummyFactory.class);
    assertThat(factories).isEmpty();
  }

  @Test
  void loadStrategiesShouldHandleCustomInstantiator() throws Exception {
    ClassInstantiator instantiator = mock(ClassInstantiator.class);
    InfraStrategies strategies = InfraStrategies.forDefaultResourceLocation();

    strategies.load(DummyFactory.class, instantiator);

    verify(instantiator, times(2)).instantiate(any());
  }

  @Test
  void findFirstShouldReturnNullWhenEmpty() {
    assertThat(InfraStrategies.findFirst("non.existent.strategy")).isNull();
  }

  @Nested
  class ServiceLoaderTests {

    @Test
    void serviceLoader() {
      List<DemoProvider> providers = InfraStrategies.forDefaultResourceLocation().load(DemoProvider.class);
      List<DemoProvider> list = ServiceLoader.load(DemoProvider.class)
              .stream().map(ServiceLoader.Provider::get).toList();

      assertThat(providers).isEqualTo(list);
    }

  }

  @Nested
  class FailureHandlerTests {

    @Test
    void throwingReturnsHandlerThatThrowsIllegalArgumentException() {
      FailureHandler handler = FailureHandler.throwing();
      RuntimeException cause = new RuntimeException();
      assertThatIllegalArgumentException().isThrownBy(() -> handler.handleFailure(
              DummyFactory.class, MyDummyFactory1.class.getName(),
              cause)).withMessageStartingWith("Unable to instantiate strategy class").withCause(cause);
    }

    @Test
    void throwingWithFactoryReturnsHandlerThatThrows() {
      FailureHandler handler = FailureHandler.throwing(IllegalStateException::new);
      RuntimeException cause = new RuntimeException();
      assertThatIllegalStateException().isThrownBy(() -> handler.handleFailure(
              DummyFactory.class, MyDummyFactory1.class.getName(),
              cause)).withMessageStartingWith("Unable to instantiate strategy class").withCause(cause);
    }

    @Test
    void loggingReturnsHandlerThatLogs() {
      Logger logger = mock(Logger.class);
      FailureHandler handler = FailureHandler.logging(logger);
      RuntimeException cause = new RuntimeException();
      handler.handleFailure(DummyFactory.class, MyDummyFactory1.class.getName(), cause);
      verify(logger).trace(isA(LogMessage.class), eq(cause));
    }

    @Test
    void handleMessageReturnsHandlerThatAcceptsMessage() {
      List<Throwable> failures = new ArrayList<>();
      List<String> messages = new ArrayList<>();
      FailureHandler handler = FailureHandler.handleMessage((message, failure) -> {
        failures.add(failure);
        messages.add(message.get());
      });
      RuntimeException cause = new RuntimeException();
      handler.handleFailure(DummyFactory.class, MyDummyFactory1.class.getName(), cause);
      assertThat(failures).containsExactly(cause);
      assertThat(messages).hasSize(1);
      assertThat(messages.get(0)).startsWith("Unable to instantiate strategy class");
    }

  }

  @Nested
  class ArgumentResolverTests {

    @Test
    void ofValueResolvesValue() {
      ArgumentResolver resolver = ArgumentResolver.of(CharSequence.class, "test");
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
      assertThat(resolver.resolve(String.class)).isNull();
      assertThat(resolver.resolve(Integer.class)).isNull();
    }

    @Test
    void ofValueSupplierResolvesValue() {
      ArgumentResolver resolver = ArgumentResolver.ofSupplied(CharSequence.class, () -> "test");
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
      assertThat(resolver.resolve(String.class)).isNull();
      assertThat(resolver.resolve(Integer.class)).isNull();
    }

    @Test
    void fromAdaptsFunction() {
      ArgumentResolver resolver = ArgumentResolver.from(
              type -> CharSequence.class.equals(type) ? "test" : null);
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
      assertThat(resolver.resolve(String.class)).isNull();
      assertThat(resolver.resolve(Integer.class)).isNull();
    }

    @Test
    void andValueReturnsComposite() {
      ArgumentResolver resolver = ArgumentResolver.of(CharSequence.class, "test").and(Integer.class, 123);
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
      assertThat(resolver.resolve(String.class)).isNull();
      assertThat(resolver.resolve(Integer.class)).isEqualTo(123);
    }

    @Test
    void andValueWhenSameTypeReturnsCompositeResolvingFirst() {
      ArgumentResolver resolver = ArgumentResolver.of(CharSequence.class, "test").and(CharSequence.class, "ignore");
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
    }

    @Test
    void andValueSupplierReturnsComposite() {
      ArgumentResolver resolver = ArgumentResolver.of(CharSequence.class, "test").andSupplied(Integer.class, () -> 123);
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
      assertThat(resolver.resolve(String.class)).isNull();
      assertThat(resolver.resolve(Integer.class)).isEqualTo(123);
    }

    @Test
    void andValueSupplierWhenSameTypeReturnsCompositeResolvingFirst() {
      ArgumentResolver resolver = ArgumentResolver.of(CharSequence.class, "test").andSupplied(CharSequence.class, () -> "ignore");
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
    }

    @Test
    void andResolverReturnsComposite() {
      ArgumentResolver resolver = ArgumentResolver.of(CharSequence.class, "test").and(Integer.class, 123);
      resolver = resolver.and(ArgumentResolver.of(CharSequence.class, "ignore").and(Long.class, 234L));
      assertThat(resolver.resolve(CharSequence.class)).isEqualTo("test");
      assertThat(resolver.resolve(String.class)).isNull();
      assertThat(resolver.resolve(Integer.class)).isEqualTo(123);
      assertThat(resolver.resolve(Long.class)).isEqualTo(234L);
    }

  }

  @Nested
  class FactoryInstantiatorTests {

    private final ArgumentResolver resolver = ArgumentResolver.of(String.class, "test");
    DefaultInstantiator instantiator = new DefaultInstantiator(resolver);

    @Test
    void defaultConstructorCreatesInstance() throws Exception {
      Object instance = instantiator.instantiate(DefaultConstructor.class);
      assertThat(instance).isNotNull();
    }

    @Test
    void singleConstructorWithArgumentsCreatesInstance() throws Exception {
      Object instance = instantiator.instantiate(SingleConstructor.class);
      assertThat(instance).isNotNull();
    }

    @Test
    void multiplePrivateAndSinglePublicConstructorCreatesInstance() throws Exception {
      Object instance = instantiator.instantiate(MultiplePrivateAndSinglePublicConstructor.class);
      assertThat(instance).isNotNull();
    }

    @Test
    void multiplePackagePrivateAndSinglePublicConstructorCreatesInstance() throws Exception {
      Object instance = instantiator.instantiate(
              MultiplePackagePrivateAndSinglePublicConstructor.class);
      assertThat(instance).isNotNull();
    }

    @Test
    void singlePackagePrivateConstructorCreatesInstance() throws Exception {
      Object instance = instantiator.instantiate(
              SinglePackagePrivateConstructor.class);
      assertThat(instance).isNotNull();
    }

    @Test
    void singlePrivateConstructorCreatesInstance() throws Exception {
      Object instance = instantiator.instantiate(SinglePrivateConstructor.class);
      assertThat(instance).isNotNull();
    }

    @Test
    void multiplePackagePrivateConstructorsThrowsException() {
      assertThatIllegalStateException()
              .isThrownBy(() -> instantiator.instantiate(MultiplePackagePrivateConstructors.class))
              .withMessageContaining("has no suitable constructor");
    }

    static class DefaultConstructor {

    }

    static class SingleConstructor {

      SingleConstructor(String arg) {
      }

    }

    static class MultiplePrivateAndSinglePublicConstructor {

      public MultiplePrivateAndSinglePublicConstructor(String arg) {
        this(arg, false);
      }

      private MultiplePrivateAndSinglePublicConstructor(String arg, boolean extra) {
      }

    }

    static class MultiplePackagePrivateAndSinglePublicConstructor {

      public MultiplePackagePrivateAndSinglePublicConstructor(String arg) {
        this(arg, false);
      }

      MultiplePackagePrivateAndSinglePublicConstructor(String arg, boolean extra) {
      }

    }

    static class SinglePackagePrivateConstructor {

      SinglePackagePrivateConstructor(String arg) {
      }

    }

    static class SinglePrivateConstructor {

      private SinglePrivateConstructor(String arg) {
      }

    }

    static class MultiplePackagePrivateConstructors {

      MultiplePackagePrivateConstructors(String arg) {
        this(arg, false);
      }

      MultiplePackagePrivateConstructors(String arg, boolean extra) {
      }

    }

  }

  private static class LimitedClassLoader extends URLClassLoader {

    private static final ClassLoader constructorArgumentFactories = new LimitedClassLoader("constructor-argument-factories");

    private static final ClassLoader multipleArgumentFactories = new LimitedClassLoader("multiple-arguments-factories");

    LimitedClassLoader(String location) {
      super(new URL[] { toUrl(location) });
    }

    private static URL toUrl(String location) {
      try {
        return new File("src/test/resources/infra/lang/" + location + "/").toURI().toURL();
      }
      catch (MalformedURLException ex) {
        throw new IllegalStateException(ex);
      }
    }

  }

}