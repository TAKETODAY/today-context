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

package infra.core.test.io.support;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

import infra.util.ClassInstantiator;
import infra.util.InfraStrategies;
import infra.util.ClassUtils;

/**
 * Simple mock {@link InfraStrategies} implementation that can be used for testing
 * purposes.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public class MockStrategies extends InfraStrategies {

  private final AtomicInteger sequence = new AtomicInteger();

  private final Map<String, List<String>> factories;

  private final Map<String, Object> implementations = new HashMap<>();

  /**
   * Create a new {@link MockStrategies} instance with the default
   * classloader.
   */
  public MockStrategies() {
    this(ClassUtils.getDefaultClassLoader());
  }

  /**
   * Create a new {@link MockStrategies} instance with the given classloader.
   *
   * @param classLoader the classloader to use
   */
  public MockStrategies(ClassLoader classLoader) {
    this(classLoader, new LinkedHashMap<>());
  }

  protected MockStrategies(ClassLoader classLoader,
          Map<String, List<String>> factories) {
    super(classLoader, factories);
    this.factories = factories;
  }

  @Override
  @SuppressWarnings("unchecked")
  protected <T> @Nullable T instantiateStrategy(String implementationName,
          Class<T> type, ClassInstantiator instantiator, FailureHandler failureHandler) {
    if (implementationName.startsWith("!")) {
      Object implementation = this.implementations.get(implementationName);
      if (implementation != null) {
        return (T) implementation;
      }
    }
    return super.instantiateStrategy(implementationName, type, instantiator, failureHandler);
  }

  /**
   * Add factory implementations to this instance.
   *
   * @param factoryType the factory type class
   * @param factoryImplementations the implementation classes
   */
  @SafeVarargs
  public final <T> void add(Class<T> factoryType, Class<? extends T>... factoryImplementations) {
    for (Class<? extends T> factoryImplementation : factoryImplementations) {
      add(factoryType.getName(), factoryImplementation.getName());
    }
  }

  /**
   * Add factory implementations to this instance.
   *
   * @param factoryType the factory type class name
   * @param factoryImplementations the implementation class names
   */
  public void add(String factoryType, String... factoryImplementations) {
    List<String> implementations = this.factories.computeIfAbsent(
            factoryType, key -> new ArrayList<>());
    Collections.addAll(implementations, factoryImplementations);
  }

  /**
   * Add factory instances to this instance.
   *
   * @param factoryType the factory type class
   * @param factoryInstances the implementation instances to add
   */
  @SuppressWarnings("unchecked")
  public <T> void addInstance(Class<T> factoryType, T... factoryInstances) {
    addInstance(factoryType.getName(), factoryInstances);
  }

  /**
   * Add factory instances to this instance.
   *
   * @param factoryType the factory type class name
   * @param factoryInstance the implementation instances to add
   */
  @SuppressWarnings("unchecked")
  public <T> void addInstance(String factoryType, T... factoryInstance) {
    List<String> implementations = this.factories.computeIfAbsent(factoryType, key -> new ArrayList<>());
    for (T factoryImplementation : factoryInstance) {
      String reference = "!" + factoryType + ":" + factoryImplementation.getClass().getName()
              + this.sequence.getAndIncrement();
      implementations.add(reference);
      this.implementations.put(reference, factoryImplementation);
    }
  }

}
