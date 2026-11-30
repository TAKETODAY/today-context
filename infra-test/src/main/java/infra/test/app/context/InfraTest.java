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

package infra.test.app.context;

import org.junit.jupiter.api.extension.ExtendWith;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

import infra.app.Application;
import infra.app.ApplicationArguments;
import infra.app.ApplicationType;
import infra.app.InfraConfiguration;
import infra.context.ApplicationContext;
import infra.context.annotation.Configuration;
import infra.core.annotation.AliasFor;
import infra.core.env.Environment;
import infra.test.context.BootstrapWith;
import infra.test.context.ContextConfiguration;
import infra.test.context.ContextLoader;
import infra.test.context.junit.jupiter.InfraExtension;
import infra.test.web.reactive.server.WebTestClient;
import infra.test.web.server.LocalServerPort;
import infra.web.reactive.context.ReactiveWebApplicationContext;

/**
 * Annotation that can be specified on a test class that runs Infra based tests.
 * Provides the following features over and above the regular <em>Infra TestContext
 * Framework</em>:
 * <ul>
 * <li>Uses {@link InfraApplicationContextLoader} as the default {@link ContextLoader} when no
 * specific {@link ContextConfiguration#loader() @ContextConfiguration(loader=...)} is
 * defined.</li>
 * <li>Automatically searches for a
 * {@link InfraConfiguration @InfraConfiguration} when nested
 * {@code @Configuration} is not used, and no explicit {@link #classes() classes} are
 * specified.</li>
 * <li>Allows custom {@link Environment} properties to be defined using the
 * {@link #properties() properties attribute}.</li>
 * <li>Allows application arguments to be defined using the {@link #args() args
 * attribute}.</li>
 * <li>Provides support for different {@link #webEnvironment() webEnvironment} modes,
 * including the ability to start a fully running web server listening on a
 * {@link WebEnvironment#DEFINED_PORT defined} or {@link WebEnvironment#RANDOM_PORT
 * random} port.</li>
 * <li>Registers a {@link infra.app.resttestclient.TestRestTemplate
 * TestRestTemplate} and/or
 * {@link WebTestClient WebTestClient} bean
 * for use in web tests that are using a fully running web server.</li>
 * </ul>
 *
 * @author Phillip Webb
 * @author Andy Wilkinson
 * @see ContextConfiguration
 * @since 1.0
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@BootstrapWith(InfraTestContextBootstrapper.class)
@ExtendWith(InfraExtension.class)
public @interface InfraTest {

  /**
   * Alias for {@link #properties()}.
   *
   * @return the properties to apply
   */
  @AliasFor("properties")
  String[] value() default {};

  /**
   * Properties in form {@literal key=value} that should be added to the Infra
   * {@link Environment} before the test runs.
   *
   * @return the properties to add
   */
  @AliasFor("value")
  String[] properties() default {};

  /**
   * Application arguments that should be passed to the application under test.
   *
   * @return the application arguments to pass to the application under test.
   * @see ApplicationArguments
   * @see Application#run(String...)
   */
  String[] args() default {};

  /**
   * The <em>component classes</em> to use for loading an
   * {@link infra.context.ApplicationContext ApplicationContext}. Can also
   * be specified using
   * {@link ContextConfiguration#classes() @ContextConfiguration(classes=...)}. If no
   * explicit classes are defined the test will look for nested
   * {@link Configuration @Configuration} classes, before falling back to a
   * {@link InfraConfiguration @InfraConfiguration} search.
   *
   * @return the component classes used to load the application context
   * @see ContextConfiguration#classes()
   */
  Class<?>[] classes() default {};

  /**
   * The type of web environment to create when applicable. Defaults to
   * {@link WebEnvironment#MOCK}.
   *
   * @return the type of web environment
   */
  WebEnvironment webEnvironment() default WebEnvironment.MOCK;

  /**
   * The type of main method usage to employ when creating the {@link Application}
   * under test.
   *
   * @return the type of main method usage
   */
  UseMainMethod useMainMethod() default UseMainMethod.NEVER;

  /**
   * An enumeration web environment modes.
   */
  enum WebEnvironment {

    /**
     * Creates a {@code GenericWebApplicationContext} with a mock environment if
     * mock APIs are on the classpath, a {@link ReactiveWebApplicationContext} if
     * Infra Reactive is on the classpath or a regular {@link ApplicationContext}
     * otherwise.
     */
    MOCK(false),

    /**
     * Creates a web application context (reactive or mock based) and sets a
     * {@code server.port=0} {@link Environment} property (which usually triggers
     * listening on a random port). Often used in conjunction with a
     * {@link LocalServerPort @LocalServerPort} injected field on the test.
     */
    RANDOM_PORT(true),

    /**
     * Creates a (reactive) web application context without defining any
     * {@code server.port=0} {@link Environment} property.
     */
    DEFINED_PORT(true),

    /**
     * Creates an {@link ApplicationContext} and sets
     * {@link Application#setApplicationType(ApplicationType)} to
     * {@link ApplicationType#NORMAL}.
     */
    NONE(false);

    private final boolean embedded;

    WebEnvironment(boolean embedded) {
      this.embedded = embedded;
    }

    /**
     * Return if the environment uses an {@link infra.web.server.context.WebServerApplicationContext}.
     *
     * @return if an {@link infra.web.server.context.WebServerApplicationContext} is used.
     */
    public boolean isEmbedded() {
      return this.embedded;
    }

  }

  /**
   * Enumeration of how the main method of the
   * {@link InfraConfiguration @InfraConfiguration}-annotated class is used
   * when creating and running the {@link Application} under test.
   *
   * @since 1.0
   */
  enum UseMainMethod {

    /**
     * Always use the {@code main} method. A failure will occur if there is no
     * {@link InfraConfiguration @InfraConfiguration}-annotated class or
     * that class does not have a main method.
     */
    ALWAYS,

    /**
     * Never use the {@code main} method, creating a test-specific
     * {@link Application} instead.
     */
    NEVER,

    /**
     * Use the {@code main} method when it is available. If there is no
     * {@link InfraConfiguration @InfraConfiguration}-annotated class or
     * that class does not have a main method, a test-specific
     * {@link Application} will be used.
     */
    WHEN_AVAILABLE

  }

}
