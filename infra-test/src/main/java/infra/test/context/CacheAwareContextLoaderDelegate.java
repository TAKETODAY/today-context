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

package infra.test.context;

import org.jspecify.annotations.Nullable;

import infra.context.ApplicationContext;
import infra.context.ConfigurableApplicationContext;
import infra.util.InfraStrategies;
import infra.test.annotation.DirtiesContext.HierarchyMode;
import infra.test.context.cache.ContextCache;
import infra.test.context.cache.DefaultCacheAwareContextLoaderDelegate;

/**
 * A {@code CacheAwareContextLoaderDelegate} is responsible for {@linkplain
 * #loadContext loading} and {@linkplain #closeContext closing} application
 * contexts, interacting transparently with a
 * {@link ContextCache ContextCache}
 * behind the scenes.
 *
 * <p>Note: {@code CacheAwareContextLoaderDelegate} does not extend the
 * {@link ContextLoader} or {@link SmartContextLoader} interface.
 *
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface CacheAwareContextLoaderDelegate {

  /**
   * The default failure threshold for errors encountered while attempting to
   * load an application context: {@value}.
   *
   * @see #CONTEXT_FAILURE_THRESHOLD_PROPERTY_NAME
   */
  int DEFAULT_CONTEXT_FAILURE_THRESHOLD = 1;

  /**
   * System property used to configure the failure threshold for errors
   * encountered while attempting to load an application context: {@value}.
   * <p>May alternatively be configured via the
   * {@link InfraStrategies} mechanism.
   * <p>Implementations of {@code CacheAwareContextLoaderDelegate} are not
   * required to support this feature. Consult the documentation of the
   * corresponding implementation for details. Note, however, that the standard
   * {@code CacheAwareContextLoaderDelegate} implementation in Infra supports
   * this feature.
   *
   * @see #DEFAULT_CONTEXT_FAILURE_THRESHOLD
   * @see #loadContext(MergedContextConfiguration)
   */
  String CONTEXT_FAILURE_THRESHOLD_PROPERTY_NAME = "infra.test.context.failure.threshold";

  /**
   * System property used to configure the fully qualified class name of the
   * default {@code CacheAwareContextLoaderDelegate}.
   * <p>May alternatively be configured via the
   * {@link InfraStrategies} mechanism.
   * <p>If this property is not defined, the
   * {@link DefaultCacheAwareContextLoaderDelegate
   * DefaultCacheAwareContextLoaderDelegate} will be used as the default.
   */
  String DEFAULT_CACHE_AWARE_CONTEXT_LOADER_DELEGATE_PROPERTY_NAME =
          "infra.test.context.default.CacheAwareContextLoaderDelegate";

  /**
   * Determine if the {@linkplain ApplicationContext application context} for
   * the supplied {@link MergedContextConfiguration} has been loaded (i.e.,
   * is present in the {@code ContextCache}).
   * <p>Implementations of this method <strong>must not</strong> load the
   * application context as a side effect. In addition, implementations of
   * this method should not log the cache statistics via
   * {@link infra.test.context.cache.ContextCache#logStatistics()}.
   * <p>The default implementation of this method always returns {@code false}.
   * Custom {@code CacheAwareContextLoaderDelegate} implementations are
   * therefore highly encouraged to override this method with a more meaningful
   * implementation. Note that the standard {@code CacheAwareContextLoaderDelegate}
   * implementation in Infra overrides this method appropriately.
   *
   * @param mergedConfig the merged context configuration used to load the
   * application context; never {@code null}
   * @return {@code true} if the application context has been loaded
   * @see #loadContext
   * @see #closeContext
   */
  default boolean isContextLoaded(MergedContextConfiguration mergedConfig) {
    return false;
  }

  /**
   * Load the {@linkplain ApplicationContext application context} for the supplied
   * {@link MergedContextConfiguration} by delegating to the {@link ContextLoader}
   * configured in the given {@code MergedContextConfiguration}.
   * <p>If the context is present in the {@code ContextCache} it will simply
   * be returned; otherwise, it will be loaded, stored in the cache, and returned.
   * <p>Implementations of this method should load
   * {@link ApplicationContextFailureProcessor} implementations via the
   * {@link InfraStrategies InfraStrategies}
   * mechanism, catch any exception thrown by the {@link ContextLoader}, and
   * delegate to each of the configured failure processors to process the context
   * load failure if the exception is an instance of {@link ContextLoadException}.
   *
   * <p>Implementations of this method are encouraged
   * to support the <em>failure threshold</em> feature. Specifically, if repeated
   * attempts are made to load an application context and that application
   * context consistently fails to load &mdash; for example, due to a configuration
   * error that prevents the context from successfully loading &mdash; this
   * method should preemptively throw an {@link IllegalStateException} if the
   * configured failure threshold has been exceeded. Note that the {@code ContextCache}
   * provides support for tracking and incrementing the failure count for a given
   * context cache key.
   * <p>The cache statistics should be logged by invoking
   * {@link infra.test.context.cache.ContextCache#logStatistics()}.
   *
   * @param mergedConfig the merged context configuration to use to load the
   * application context; never {@code null}
   * @return the application context (never {@code null})
   * @throws IllegalStateException if an error occurs while retrieving or loading
   * the application context
   * @see #isContextLoaded
   * @see #closeContext
   * @see #CONTEXT_FAILURE_THRESHOLD_PROPERTY_NAME
   */
  ApplicationContext loadContext(MergedContextConfiguration mergedConfig);

  /**
   * Remove the {@linkplain ApplicationContext application context} for the
   * supplied {@link MergedContextConfiguration} from the {@code ContextCache}
   * and {@linkplain ConfigurableApplicationContext#close() close} it if it is
   * an instance of {@link ConfigurableApplicationContext}.
   * <p>The semantics of the supplied {@code HierarchyMode} must be honored when
   * removing the context from the cache. See the Javadoc for {@link HierarchyMode}
   * for details.
   * <p>Generally speaking, this method should only be called if the state of
   * a singleton bean has been changed (potentially affecting future interaction
   * with the context) or if the context needs to be prematurely removed from
   * the cache.
   *
   * @param mergedConfig the merged context configuration for the application
   * context to close; never {@code null}
   * @param hierarchyMode the hierarchy mode; may be {@code null} if the context
   * is not part of a hierarchy
   * @see #isContextLoaded
   * @see #loadContext
   */
  void closeContext(MergedContextConfiguration mergedConfig, @Nullable HierarchyMode hierarchyMode);

  /**
   * Register usage of the {@linkplain ApplicationContext application context}
   * for the supplied {@link MergedContextConfiguration} as well as usage of the
   * application context for its {@linkplain MergedContextConfiguration#getParent()
   * parent}, recursively.
   * <p>This is intended to be invoked whenever a
   * {@link infra.test.context.TestExecutionListener TestExecutionListener}
   * interacts with the application context(s) on behalf of the supplied test class.
   *
   * @param key the context key; never {@code null}
   * @param testClass the test class that is using the application context(s)
   * @see #unregisterContextUsage(MergedContextConfiguration, Class)
   */
  default void registerContextUsage(MergedContextConfiguration key, Class<?> testClass) {
  }

  /**
   * Unregister usage of the {@linkplain ApplicationContext application context}
   * for the supplied {@link MergedContextConfiguration} as well as usage of the
   * application context for its {@linkplain MergedContextConfiguration#getParent()
   * parent}, recursively.
   * <p>This informs the {@code ContextCache} that the application context(s) can be safely
   * {@linkplain infra.context.ConfigurableApplicationContext#pause() paused}
   * if no other test classes are actively using the same application context(s).
   *
   * @param key the context key; never {@code null}
   * @param testClass the test class that is no longer using the application context(s)
   * @see #registerContextUsage(MergedContextConfiguration, Class)
   */
  default void unregisterContextUsage(MergedContextConfiguration key, Class<?> testClass) {
  }

}
