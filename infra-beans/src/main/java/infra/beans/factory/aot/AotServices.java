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

package infra.beans.factory.aot;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import infra.beans.factory.BeanFactory;
import infra.beans.factory.BeanFactoryUtils;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.core.annotation.AnnotationAwareOrderComparator;
import infra.util.Assert;
import infra.util.InfraStrategies;
import infra.util.ObjectUtils;

/**
 * A collection of AOT services that can be {@link Loader loaded} from
 * a {@link InfraStrategies} or obtained from a {@link BeanFactory}.
 *
 * @param <T> the service type
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public final class AotServices<T> implements Iterable<T> {

  /**
   * The location to look for AOT factories.
   */
  public static final String FACTORIES_RESOURCE_LOCATION = "META-INF/config/aot.factories";

  private final List<T> services;

  private final Map<String, T> beans;

  private final Map<T, Source> sources;

  private AotServices(List<T> loaded, Map<String, T> beans) {
    this.services = collectServices(loaded, beans);
    this.sources = collectSources(loaded, beans.values());
    this.beans = beans;
  }

  private List<T> collectServices(List<T> loaded, Map<String, T> beans) {
    List<T> services = new ArrayList<>();
    services.addAll(beans.values());
    services.addAll(loaded);
    AnnotationAwareOrderComparator.sort(services);
    return Collections.unmodifiableList(services);
  }

  private Map<T, Source> collectSources(Collection<T> loaded, Collection<T> beans) {
    Map<T, Source> sources = new IdentityHashMap<>();
    loaded.forEach(service -> sources.put(service, Source.INFRA_SPI));
    beans.forEach(service -> sources.put(service, Source.BEAN_FACTORY));
    return Collections.unmodifiableMap(sources);
  }

  /**
   * Create a new {@link Loader} that will obtain AOT services from
   * {@value #FACTORIES_RESOURCE_LOCATION}.
   *
   * @return a new {@link Loader} instance
   */
  public static Loader factories() {
    return factories((ClassLoader) null);
  }

  /**
   * Create a new {@link Loader} that will obtain AOT services from
   * {@value #FACTORIES_RESOURCE_LOCATION}.
   *
   * @param classLoader the class loader used to load the factories resource
   * @return a new {@link Loader} instance
   */
  public static Loader factories(@Nullable ClassLoader classLoader) {
    return factories(getStrategiesLoader(classLoader));
  }

  /**
   * Create a new {@link Loader} that will obtain AOT services from the given
   * {@link InfraStrategies}.
   *
   * @param strategies the strategies loader
   * @return a new {@link Loader} instance
   */
  public static Loader factories(InfraStrategies strategies) {
    Assert.notNull(strategies, "'strategies' is required");
    return new Loader(strategies, null);
  }

  /**
   * Create a new {@link Loader} that will obtain AOT services from
   * {@value #FACTORIES_RESOURCE_LOCATION} as well as the given
   * {@link BeanFactory}.
   *
   * @param beanFactory the bean factory
   * @return a new {@link Loader} instance
   */
  public static Loader factoriesAndBeans(BeanFactory beanFactory) {
    ClassLoader classLoader = (beanFactory instanceof ConfigurableBeanFactory configurableBeanFactory ?
            configurableBeanFactory.getBeanClassLoader() : null);
    return factoriesAndBeans(getStrategiesLoader(classLoader), beanFactory);
  }

  /**
   * Create a new {@link Loader} that will obtain AOT services from the given
   * {@link InfraStrategies} and {@link BeanFactory}.
   *
   * @param strategies the strategies loader
   * @param beanFactory the bean factory
   * @return a new {@link Loader} instance
   */
  public static Loader factoriesAndBeans(InfraStrategies strategies, BeanFactory beanFactory) {
    Assert.notNull(beanFactory, "'beanFactory' is required");
    Assert.notNull(strategies, "'strategies' is required");
    return new Loader(strategies, beanFactory);
  }

  private static InfraStrategies getStrategiesLoader(@Nullable ClassLoader classLoader) {
    return InfraStrategies.forResourceLocation(FACTORIES_RESOURCE_LOCATION, classLoader);
  }

  @Override
  public Iterator<T> iterator() {
    return this.services.iterator();
  }

  /**
   * Return a {@link Stream} of the AOT services.
   *
   * @return a stream of the services
   */
  public Stream<T> stream() {
    return this.services.stream();
  }

  /**
   * Return the AOT services as a {@link List}.
   *
   * @return a list of the services
   */
  public List<T> asList() {
    return this.services;
  }

  /**
   * Find the AOT service that was loaded for the given bean name.
   *
   * @param beanName the bean name
   * @return the AOT service or {@code null}
   */
  @Nullable
  public T findByBeanName(String beanName) {
    return this.beans.get(beanName);
  }

  /**
   * Get the source of the given service.
   *
   * @param service the service instance
   * @return the source of the service
   */
  public Source getSource(T service) {
    Source source = this.sources.get(service);
    Assert.state(source != null,
            () -> "Unable to find service " + ObjectUtils.identityToString(source));
    return source;
  }

  /**
   * Loader class used to actually load the services.
   */
  public static class Loader {

    private final InfraStrategies strategies;

    @Nullable
    private final BeanFactory beanFactory;

    Loader(InfraStrategies strategies, @Nullable BeanFactory beanFactory) {
      this.strategies = strategies;
      this.beanFactory = beanFactory;
    }

    /**
     * Load all AOT services of the given type.
     *
     * @param <T> the service type
     * @param type the service type
     * @return a new {@link AotServices} instance
     */
    public <T> AotServices<T> load(Class<T> type) {
      return new AotServices<>(this.strategies.load(type), loadBeans(type));
    }

    private <T> Map<String, T> loadBeans(Class<T> type) {
      return (this.beanFactory != null) ? BeanFactoryUtils
              .beansOfTypeIncludingAncestors(this.beanFactory, type, true, false)
              : Collections.emptyMap();
    }

  }

  /**
   * Sources from which services were obtained.
   */
  public enum Source {

    /**
     * An AOT service loaded from {@link InfraStrategies}.
     */
    INFRA_SPI,

    /**
     * An AOT service loaded from a {@link BeanFactory}.
     */
    BEAN_FACTORY

  }

}
