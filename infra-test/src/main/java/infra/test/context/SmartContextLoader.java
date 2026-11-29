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

import infra.beans.factory.annotation.Autowired;
import infra.beans.factory.support.BeanDefinitionRegistry;
import infra.context.ApplicationContext;
import infra.context.annotation.AnnotationConfigUtils;
import infra.core.env.Environment;
import infra.core.env.PropertySource;
import infra.test.context.support.AnnotationConfigContextLoader;
import infra.test.context.support.DelegatingSmartContextLoader;
import infra.test.context.support.GenericXmlContextLoader;
import infra.test.context.support.TestPropertySourceUtils;
import infra.test.context.web.AnnotationConfigWebContextLoader;
import infra.test.context.web.GenericXmlWebContextLoader;
import infra.test.context.web.WebDelegatingSmartContextLoader;

/**
 * Strategy interface for loading an {@link ApplicationContext application context}
 * for an integration test managed by the TestContext Framework.
 *
 * <p>The {@code SmartContextLoader} SPI supersedes the {@link ContextLoader} SPI
 * introduced a {@code SmartContextLoader} can choose to process
 * either resource locations or annotated classes. Furthermore, a
 * {@code SmartContextLoader} can set active bean definition profiles in the
 * context that it loads (see {@link MergedContextConfiguration#getActiveProfiles()}
 * and {@link #loadContext(MergedContextConfiguration)}).
 *
 * <p>See the Javadoc for {@link ContextConfiguration @ContextConfiguration}
 * for a definition of <em>annotated class</em>.
 *
 * <p>Clients of a {@code SmartContextLoader} should call
 * {@link #processContextConfiguration(ContextConfigurationAttributes)
 * processContextConfiguration()} prior to calling
 * {@link #loadContext(MergedContextConfiguration) loadContext()}. This gives a
 * {@code SmartContextLoader} the opportunity to provide custom support for
 * modifying resource locations or detecting default resource locations or
 * default configuration classes. The results of
 * {@link #processContextConfiguration(ContextConfigurationAttributes)
 * processContextConfiguration()} should be merged for all classes in the
 * hierarchy of the root test class and then supplied to
 * {@link #loadContext(MergedContextConfiguration) loadContext()}.
 *
 * <p>Even though {@code SmartContextLoader} extends {@code ContextLoader},
 * clients should favor {@code SmartContextLoader}-specific methods over those
 * defined in {@code ContextLoader}, particularly because a
 * {@code SmartContextLoader} may choose not to support methods defined in the
 * {@code ContextLoader} SPI.
 *
 * <p>Concrete implementations must provide a {@code public} no-args constructor.
 *
 * <p>provides the following out-of-the-box implementations:
 * <ul>
 * <li>{@link DelegatingSmartContextLoader DelegatingSmartContextLoader}</li>
 * <li>{@link AnnotationConfigContextLoader AnnotationConfigContextLoader}</li>
 * <li>{@link GenericXmlContextLoader GenericXmlContextLoader}</li>
 * <li>{@link WebDelegatingSmartContextLoader WebDelegatingSmartContextLoader}</li>
 * <li>{@link AnnotationConfigWebContextLoader AnnotationConfigWebContextLoader}</li>
 * <li>{@link GenericXmlWebContextLoader GenericXmlWebContextLoader}</li>
 * </ul>
 *
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see ContextConfiguration
 * @see ActiveProfiles
 * @see ContextConfigurationAttributes
 * @see MergedContextConfiguration
 * @since 1.0
 */
public interface SmartContextLoader extends ContextLoader {

  /**
   * Process the {@link ContextConfigurationAttributes} for a given test class.
   * <p>Concrete implementations may choose to <em>modify</em> the {@code locations}
   * or {@code classes} in the supplied {@code ContextConfigurationAttributes},
   * <em>generate</em> default configuration locations, or <em>detect</em>
   * default configuration classes if the supplied values are {@code null}
   * or empty.
   * <p><b>Note</b>: a {@code SmartContextLoader} must <em>preemptively</em>
   * verify that a generated or detected default actually exists before setting
   * the corresponding {@code locations} or {@code classes} property in the
   * supplied {@code ContextConfigurationAttributes}. Consequently, leaving the
   * {@code locations} or {@code classes} property empty signals that this
   * {@code SmartContextLoader} was not able to generate or detect defaults.
   *
   * @param configAttributes the context configuration attributes to process
   */
  void processContextConfiguration(ContextConfigurationAttributes configAttributes);

  /**
   * Load a new {@link ApplicationContext} based on the supplied
   * {@link MergedContextConfiguration}, configure the context, and return the
   * context in a fully <em>refreshed</em> state.
   * <p>Concrete implementations should register annotation configuration
   * processors with bean factories of
   * {@link ApplicationContext application contexts} loaded by this
   * {@code SmartContextLoader}. Beans will therefore automatically be
   * candidates for annotation-based dependency injection using
   * {@link Autowired @Autowired},
   * {@link jakarta.annotation.Resource @Resource}, and
   * {@link jakarta.inject.Inject @Inject}. In addition, concrete implementations
   * should perform the following actions.
   * <ul>
   * <li>Set the parent {@code ApplicationContext} if appropriate (see
   * {@link MergedContextConfiguration#getParent()}).</li>
   * <li>Set the active bean definition profiles in the context's
   * {@link Environment Environment} (see
   * {@link MergedContextConfiguration#getActiveProfiles()}).</li>
   * <li>Add test {@link PropertySource PropertySources}
   * to the {@code Environment} (see
   * {@link MergedContextConfiguration#getPropertySourceLocations()},
   * {@link MergedContextConfiguration#getPropertySourceProperties()}, and
   * {@link TestPropertySourceUtils
   * TestPropertySourceUtils}).</li>
   * <li>Invoke {@link infra.context.ApplicationContextInitializer
   * ApplicationContextInitializers} (see
   * {@link MergedContextConfiguration#getContextInitializerClasses()}).</li>
   * <li>Invoke {@link ContextCustomizer ContextCustomizers} (see
   * {@link MergedContextConfiguration#getContextCustomizers()}).</li>
   * <li>Register a JVM shutdown hook for the {@link ApplicationContext}. Unless
   * the context gets closed early, all context instances will be automatically
   * closed on JVM shutdown. This allows for freeing of external resources held
   * by beans within the context &mdash; for example, temporary files.</li>
   * </ul>
   * <p> any exception thrown while attempting to
   * load an {@code ApplicationContext} should be wrapped in a
   * {@link ContextLoadException}. Concrete implementations should therefore
   * contain a try-catch block similar to the following.
   * <pre style="code">
   * ApplicationContext context = // create context
   * try {
   *     // configure and refresh context
   * }
   * catch (Exception ex) {
   *     throw new ContextLoadException(context, ex);
   * }
   * </pre>
   *
   * @param mergedConfig the merged context configuration to use to load the
   * application context
   * @return a new application context
   * @throws ContextLoadException if context loading failed
   * @see #processContextConfiguration(ContextConfigurationAttributes)
   * @see AnnotationConfigUtils#registerAnnotationConfigProcessors(BeanDefinitionRegistry)
   * @see infra.context.ConfigurableApplicationContext#getEnvironment()
   */
  ApplicationContext loadContext(MergedContextConfiguration mergedConfig) throws Exception;

  /**
   * {@code SmartContextLoader} does not support deprecated {@link ContextLoader} methods.
   * Call {@link #processContextConfiguration(ContextConfigurationAttributes)} instead.
   *
   * @throws UnsupportedOperationException in this implementation
   */
  @Override
  default String[] processLocations(Class<?> clazz, String @Nullable ... locations) {
    throw new UnsupportedOperationException("""
            SmartContextLoader does not support the ContextLoader SPI. \
            Call processContextConfiguration(ContextConfigurationAttributes) instead.""");
  }

  /**
   * {@code SmartContextLoader} does not support deprecated {@link ContextLoader} methods.
   * <p>Call {@link #loadContext(MergedContextConfiguration)} instead.
   *
   * @throws UnsupportedOperationException in this implementation
   */
  @Override
  default ApplicationContext loadContext(String... locations) throws Exception {
    throw new UnsupportedOperationException("""
            SmartContextLoader does not support the ContextLoader SPI. \
            Call loadContext(MergedContextConfiguration) instead.""");
  }

}
