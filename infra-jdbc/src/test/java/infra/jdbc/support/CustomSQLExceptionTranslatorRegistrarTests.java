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

package infra.jdbc.support;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.net.URLClassLoader;
import java.sql.SQLException;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import infra.context.support.ClassPathXmlApplicationContext;
import infra.dao.DataAccessException;
import infra.dao.TransientDataAccessResourceException;
import infra.jdbc.BadSqlGrammarException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Tests for custom {@link SQLExceptionTranslator}.
 *
 * @author Thomas Risberg
 */
public class CustomSQLExceptionTranslatorRegistrarTests {

  @Test
  void replacesTheTranslatorForTheSameDatabaseWithDebugLoggingEnabled() throws Exception {
    Class<?> registryType = CustomSQLExceptionTranslatorRegistry.class;
    String database = "example";
    var first = mock(SQLExceptionTranslator.class);
    var replacement = mock(SQLExceptionTranslator.class);
    Logger logger = (Logger) LoggerFactory.getLogger(registryType);
    Level previous = logger.getLevel();
    URL location = registryType.getProtectionDomain().getCodeSource().getLocation();

    // The registry caches its logger at class initialization.
    try (var loader = new URLClassLoader(new URL[] { location }, getClass().getClassLoader()) {
      @Override
      protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.equals(registryType.getName())) {
          Class<?> loaded = findLoadedClass(name);
          return loaded != null ? loaded : findClass(name);
        }
        return super.loadClass(name, resolve);
      }
    }) {
      logger.setLevel(Level.DEBUG);
      Class<?> isolated = loader.loadClass(registryType.getName());
      Object registry = isolated.getMethod("getInstance").invoke(null);
      var find = isolated.getMethod("findTranslatorForDatabase", String.class);
      var register = isolated.getMethod("registerTranslator", String.class, SQLExceptionTranslator.class);

      assertThat(find.invoke(registry, database)).isNull();
      register.invoke(registry, database, first);
      assertThat(find.invoke(registry, database)).isSameAs(first);
      register.invoke(registry, database, replacement);
      assertThat(find.invoke(registry, database)).isSameAs(replacement);
    }
    finally {
      logger.setLevel(previous);
    }
  }

  @Test
  @SuppressWarnings("resource")
  public void customErrorCodeTranslation() {
    new ClassPathXmlApplicationContext("test-custom-translators-context.xml",
            CustomSQLExceptionTranslatorRegistrarTests.class);

    SQLErrorCodes codes = SQLErrorCodesFactory.of().getErrorCodes("H2");
    SQLErrorCodeSQLExceptionTranslator sext = new SQLErrorCodeSQLExceptionTranslator();
    sext.setSqlErrorCodes(codes);

    DataAccessException exFor4200 = sext.doTranslate("", "", new SQLException("Ouch", "42000", 42000));
    assertThat(exFor4200).as("Should have been translated").isNotNull();
    assertThat(exFor4200).isInstanceOf(BadSqlGrammarException.class);

    DataAccessException exFor2 = sext.doTranslate("", "", new SQLException("Ouch", "42000", 2));
    assertThat(exFor2).as("Should have been translated").isNotNull();
    assertThat(exFor2).isInstanceOf(TransientDataAccessResourceException.class);

    DataAccessException exFor3 = sext.doTranslate("", "", new SQLException("Ouch", "42000", 3));
    assertThat(exFor3).as("Should not have been translated").isNull();
  }

}
