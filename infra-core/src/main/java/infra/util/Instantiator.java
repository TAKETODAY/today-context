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

package infra.util;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import infra.core.annotation.AnnotationAwareOrderComparator;
import infra.lang.Modifiable;

/**
 * Simple factory used to instantiate objects by injecting available parameters.
 *
 * @param <T> the type to instantiate
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class Instantiator<T> {

  private static final Comparator<Constructor<?>> CONSTRUCTOR_COMPARATOR =
          Comparator.<Constructor<?>>comparingInt(Constructor::getParameterCount).reversed();

  private static final FailureHandler throwingFailureHandler = (type, implementationName, failure) -> {
    throw new IllegalArgumentException(
            "Unable to instantiate %s [%s]".formatted(implementationName, type.getName()), failure);
  };

  private final Class<?> type;

  private final Map<Class<?>, Function<Class<?>, @Nullable Object>> availableParameters;

  private final FailureHandler failureHandler;

  /**
   * Create a new {@link Instantiator} instance for the given type.
   *
   * @param type the type to instantiate
   * @param availableParameters consumer used to register available parameters
   */
  public Instantiator(Class<?> type, Consumer<AvailableParameters> availableParameters) {
    this(type, availableParameters, throwingFailureHandler);
  }

  /**
   * Create a new {@link Instantiator} instance for the given type.
   *
   * @param type the type to instantiate
   * @param availableParameters consumer used to register available parameters
   * @param failureHandler a {@link FailureHandler} that will be called in case of
   * failure when instantiating objects
   */
  public Instantiator(Class<?> type, Consumer<AvailableParameters> availableParameters, FailureHandler failureHandler) {
    this.type = type;
    this.failureHandler = failureHandler;
    this.availableParameters = getAvailableParameters(availableParameters);
  }

  private Map<Class<?>, Function<Class<?>, @Nullable Object>> getAvailableParameters(Consumer<AvailableParameters> availableParameters) {
    var result = new LinkedHashMap<Class<?>, Function<Class<?>, @Nullable Object>>();
    availableParameters.accept(new AvailableParameters() {

      @Override
      public void add(Class<?> type, @Nullable Object instance) {
        result.put(type, (factoryType) -> instance);
      }

      @Override
      public void add(Class<?> type, Function<Class<?>, @Nullable Object> factory) {
        result.put(type, factory);
      }

    });
    return Collections.unmodifiableMap(result);
  }

  /**
   * Instantiate the given set of class name, injecting constructor arguments as
   * necessary.
   *
   * @param name the class name to instantiate
   * @return an instantiated instance
   */
  public @Nullable T instantiate(String name) {
    return instantiate(null, name);
  }

  /**
   * Instantiate the given set of class name, injecting constructor arguments as
   * necessary.
   *
   * @param classLoader the source classloader
   * @param name the class name to instantiate
   * @return an instantiated instance
   */
  public @Nullable T instantiate(@Nullable ClassLoader classLoader, String name) {
    return instantiate(TypeSupplier.forName(classLoader, name));
  }

  /**
   * Instantiate the given set of class name, injecting constructor arguments as
   * necessary.
   *
   * @param names the class names to instantiate
   * @return An ordered list of instantiated instances, can be modified
   */
  @Modifiable
  public List<T> instantiate(Collection<String> names) {
    return instantiate(null, names);
  }

  /**
   * Instantiate the given set of class name, injecting constructor arguments as
   * necessary.
   *
   * @param classLoader the source classloader
   * @param names the class names to instantiate
   * @return An ordered list of instantiated instances, can be modified
   */
  @Modifiable
  public List<T> instantiate(@Nullable ClassLoader classLoader, Collection<String> names) {
    Assert.notNull(names, "Names is required");
    return instantiate(names.stream().map((name) -> TypeSupplier.forName(classLoader, name)));
  }

  /**
   * Instantiate the given set of classes, injecting constructor arguments as necessary.
   *
   * @param types the types to instantiate
   * @return An ordered list of instantiated instances, can be modified
   */
  @Modifiable
  public List<T> instantiateTypes(Collection<Class<?>> types) {
    Assert.notNull(types, "Types is required");
    return instantiate(types.stream().map(TypeSupplier::forType));
  }

  /**
   * Get an injectable argument instance for the given type. This method can be used
   * when manually instantiating an object without reflection.
   *
   * @param <A> the argument type
   * @param type the argument type
   * @return the argument to inject or {@code null}
   */
  @SuppressWarnings("unchecked")
  public <A> @Nullable A getArg(Class<A> type) {
    Assert.notNull(type, "'type' is required");
    Function<Class<?>, @Nullable Object> parameter = getAvailableParameter(type);
    if (parameter == null) {
      throw new IllegalArgumentException("Unknown argument type " + type.getName());
    }
    return (A) parameter.apply(this.type);
  }

  private List<T> instantiate(Stream<TypeSupplier> typeSuppliers) {
    ArrayList<T> instances = new ArrayList<>();
    typeSuppliers.map(this::instantiate)
            .filter(Objects::nonNull)
            .forEach(instances::add);
    AnnotationAwareOrderComparator.sort(instances);
    return instances;
  }

  private @Nullable T instantiate(TypeSupplier typeSupplier) {
    try {
      Class<?> type = typeSupplier.get();
      Assert.isAssignable(this.type, type);
      return instantiate(type);
    }
    catch (Throwable ex) {
      this.failureHandler.handleFailure(this.type, typeSupplier.getName(), ex);
      return null;
    }
  }

  @SuppressWarnings("unchecked")
  private T instantiate(Class<?> type) throws Exception {
    Constructor<?>[] constructors = type.getDeclaredConstructors();
    Arrays.sort(constructors, CONSTRUCTOR_COMPARATOR);
    for (Constructor<?> constructor : constructors) {
      @Nullable Object[] args = getArgs(constructor.getParameterTypes());
      if (args != null) {
        ReflectionUtils.makeAccessible(constructor);
        return (T) constructor.newInstance(args);
      }
    }
    throw new IllegalAccessException("Class [%s] has no suitable constructor".formatted(type.getName()));
  }

  private @Nullable Object @Nullable [] getArgs(Class<?>[] parameterTypes) {
    @Nullable Object[] args = new Object[parameterTypes.length];
    for (int i = 0; i < parameterTypes.length; i++) {
      Function<Class<?>, @Nullable Object> parameter = getAvailableParameter(parameterTypes[i]);
      if (parameter == null) {
        return null;
      }
      args[i] = parameter.apply(this.type);
    }
    return args;
  }

  private @Nullable Function<Class<?>, @Nullable Object> getAvailableParameter(Class<?> parameterType) {
    for (Map.Entry<Class<?>, Function<Class<?>, Object>> entry : this.availableParameters.entrySet()) {
      if (entry.getKey().isAssignableFrom(parameterType)) {
        return entry.getValue();
      }
    }
    return null;
  }

  /**
   * Callback used to register available parameters.
   */
  public interface AvailableParameters {

    /**
     * Add a parameter with an instance value.
     *
     * @param type the parameter type
     * @param instance the instance that should be injected
     */
    void add(Class<?> type, @Nullable Object instance);

    /**
     * Add a parameter with an instance factory.
     *
     * @param type the parameter type
     * @param factory the factory used to create the instance that should be injected
     */
    void add(Class<?> type, Function<Class<?>, @Nullable Object> factory);

  }

  /**
   * {@link Supplier} that provides a class type.
   */
  private abstract static class TypeSupplier {

    abstract String getName();

    abstract Class<?> get() throws ClassNotFoundException;

    static TypeSupplier forName(@Nullable ClassLoader classLoader, String name) {
      return new TypeSupplier() {

        @Override
        public String getName() {
          return name;
        }

        @Override
        public Class<?> get() throws ClassNotFoundException {
          return ClassUtils.forName(name, classLoader);
        }

      };
    }

    static TypeSupplier forType(Class<?> type) {
      return new TypeSupplier() {

        @Override
        public String getName() {
          return type.getName();
        }

        @Override
        public Class<?> get() {
          return type;
        }

      };
    }

  }

  /**
   * Strategy for handling a failure that occurs when instantiating a type.
   */
  public interface FailureHandler {

    /**
     * Handle the {@code failure} that occurred when instantiating the {@code type}
     * that was expected to be of the given {@code typeSupplier}.
     *
     * @param type the type
     * @param implementationName the name of the implementation type
     * @param failure the failure that occurred
     */
    void handleFailure(Class<?> type, String implementationName, Throwable failure);

  }

}
