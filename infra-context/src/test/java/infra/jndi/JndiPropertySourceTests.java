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

package infra.jndi;

import org.junit.jupiter.api.Test;

import java.net.URL;
import java.net.URLClassLoader;

import javax.naming.Context;
import javax.naming.NamingException;

import infra.context.testfixture.jndi.SimpleNamingContext;
import infra.core.env.PropertySource;
import infra.logging.Logger;
import infra.logging.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * Unit tests for {@link JndiPropertySource}.
 *
 * @author Chris Beams
 * @author Juergen Hoeller
 * @since 1.0
 */
public class JndiPropertySourceTests {

  @Test
  void logsSuccessfulAndFailedLookupsAtDebugLevel() throws Exception {
    var type = JndiPropertySource.class;
    var source = type.getProtectionDomain().getCodeSource().getLocation();
    JndiLocatorDelegate delegate = mock();
    given(delegate.lookup("available")).willReturn("value");
    given(delegate.lookup("missing")).willThrow(new NamingException("not bound"));
    Logger logger = mock();
    given(logger.isDebugEnabled()).willReturn(true);

    // Give this copy its own static logger without changing the backend for other tests.
    try (var loader = new URLClassLoader(new URL[] { source }, type.getClassLoader()) {
      Class<?> loadPropertySource() throws ClassNotFoundException {
        return findClass(type.getName());
      }
    }; var loggers = mockStatic(LoggerFactory.class)) {
      var isolatedType = loader.loadPropertySource();
      loggers.when(() -> LoggerFactory.getLogger(isolatedType)).thenReturn(logger);
      var properties = (PropertySource<?>) isolatedType.getConstructor(String.class, JndiLocatorDelegate.class)
              .newInstance("jndi", delegate);

      assertThat(properties.getProperty("available")).isEqualTo("value");
      assertThat(properties.getProperty("missing")).isNull();
    }

    then(logger).should().debug(contains("returned"), eq("available"), eq("value"));
    then(logger).should().debug(contains("Returning null"), eq("missing"), eq("not bound"));
  }

  @Test
  public void nonExistentProperty() {
    JndiPropertySource ps = new JndiPropertySource("jndiProperties");
    assertThat(ps.getProperty("bogus")).isNull();
  }

  @Test
  public void nameBoundWithoutPrefix() {
    final SimpleNamingContext context = new SimpleNamingContext();
    context.bind("p1", "v1");

    JndiTemplate jndiTemplate = new JndiTemplate() {
      @Override
      protected Context createInitialContext() throws NamingException {
        return context;
      }
    };
    JndiLocatorDelegate jndiLocator = new JndiLocatorDelegate();
    jndiLocator.setResourceRef(true);
    jndiLocator.setJndiTemplate(jndiTemplate);

    JndiPropertySource ps = new JndiPropertySource("jndiProperties", jndiLocator);
    assertThat(ps.getProperty("p1")).isEqualTo("v1");
  }

  @Test
  public void nameBoundWithPrefix() {
    final SimpleNamingContext context = new SimpleNamingContext();
    context.bind("java:comp/env/p1", "v1");

    JndiTemplate jndiTemplate = new JndiTemplate() {
      @Override
      protected Context createInitialContext() throws NamingException {
        return context;
      }
    };
    JndiLocatorDelegate jndiLocator = new JndiLocatorDelegate();
    jndiLocator.setResourceRef(true);
    jndiLocator.setJndiTemplate(jndiTemplate);

    JndiPropertySource ps = new JndiPropertySource("jndiProperties", jndiLocator);
    assertThat(ps.getProperty("p1")).isEqualTo("v1");
  }

  @Test
  public void propertyWithDefaultClauseInResourceRefMode() {
    JndiLocatorDelegate jndiLocator = new JndiLocatorDelegate() {
      @Override
      public Object lookup(String jndiName) throws NamingException {
        throw new IllegalStateException("Should not get called");
      }
    };
    jndiLocator.setResourceRef(true);

    JndiPropertySource ps = new JndiPropertySource("jndiProperties", jndiLocator);
    assertThat(ps.getProperty("propertyKey:defaultValue")).isNull();
  }

  @Test
  public void propertyWithColonInNonResourceRefMode() {
    JndiLocatorDelegate jndiLocator = new JndiLocatorDelegate() {
      @Override
      public Object lookup(String jndiName) throws NamingException {
        assertThat(jndiName).isEqualTo("my:key");
        return "my:value";
      }
    };
    jndiLocator.setResourceRef(false);

    JndiPropertySource ps = new JndiPropertySource("jndiProperties", jndiLocator);
    assertThat(ps.getProperty("my:key")).isEqualTo("my:value");
  }

}
