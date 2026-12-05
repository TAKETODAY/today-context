/*
 * #%L
 * MariaDB4j
 * %%
 * Copyright (C) 2014 Michael Vorburger
 * %%
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 * #L%
 */

// Modifications Copyright 2017 - 2026 the TODAY authors.

package infra.mariadb4j;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.io.File;

import infra.core.ApplicationTemp;
import infra.mariadb4j.config.MariaDB4jAutoConfiguration;
import infra.test.context.runner.ApplicationContextRunner;
import infra.test.context.runner.AutoConfigurations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * Tests the default and overridden MariaDB4j port and directories.
 *
 * @author Michael Vorburger
 */
class MariaDB4jConfigurationTests {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(MariaDB4jAutoConfiguration.class));

  @Test
  void usesDefaultPortAndDirectories() {
    DBConfiguration configuration = loadConfiguration();
    var baseDir = ApplicationTemp.instance.getDir().resolve("mariaDB4j");
    assertThat(configuration.getPort()).isPositive().isNotEqualTo(3306);
    assertThat(configuration.getBaseDir()).isEqualTo(baseDir.toFile());
    assertThat(configuration.getDataDir()).isEqualTo(baseDir.resolve("data").toFile());
    assertThat(configuration.getTmpDir()).isEqualTo(baseDir.resolve("tmp").toFile());
  }

  @Test
  void overridesPortAndDirectories() {
    DBConfiguration configuration = loadConfiguration(
            "mariadb4j.port=5679",
            "mariadb4j.baseDir=build/MariaDB4jConfigurationTests/baseDir",
            "mariadb4j.libDir=build/MariaDB4jConfigurationTests/libDir",
            "mariadb4j.dataDir=build/MariaDB4jConfigurationTests/dataDir",
            "mariadb4j.tmpDir=build/MariaDB4jConfigurationTests/tmpDir");
    assertThat(configuration.getPort()).isEqualTo(5679);
    assertThat(configuration.getBaseDir()).isEqualTo(new File("build/MariaDB4jConfigurationTests/baseDir"));
    assertThat(configuration.getLibDir()).isEqualTo(new File("build/MariaDB4jConfigurationTests/libDir"));
    assertThat(configuration.getDataDir()).isEqualTo(new File("build/MariaDB4jConfigurationTests/dataDir"));
    assertThat(configuration.getTmpDir()).isEqualTo(new File("build/MariaDB4jConfigurationTests/tmpDir"));
  }

  @Test
  void derivesDefaultLibDirFromOverriddenBaseDir() {
    DBConfiguration configuration = loadConfiguration(
            "mariadb4j.port=5677",
            "mariadb4j.baseDir=build/MariaDB4jConfigurationTests/baseDir",
            "mariadb4j.dataDir=build/MariaDB4jConfigurationTests/dataDir");
    assertThat(configuration.getPort()).isEqualTo(5677);
    assertThat(configuration.getBaseDir()).isEqualTo(new File("build/MariaDB4jConfigurationTests/baseDir"));
    assertThat(configuration.getDataDir()).isEqualTo(new File("build/MariaDB4jConfigurationTests/dataDir"));
    assertThat(configuration.getLibDir()).isEqualTo(new File("build/MariaDB4jConfigurationTests/baseDir/libs"));
  }

  private DBConfiguration loadConfiguration(String... properties) {
    MariaDB database = mock(MariaDB.class);
    try (var factory = mockStatic(MariaDB.class)) {
      factory.when(() -> MariaDB.newEmbeddedDB(any(DBConfiguration.class))).thenReturn(database);
      contextRunner.withPropertyValues(properties)
              .run(context -> assertThat(context).hasSingleBean(MariaDB.class));

      var captor = ArgumentCaptor.forClass(DBConfiguration.class);
      factory.verify(() -> MariaDB.newEmbeddedDB(captor.capture()));
      return captor.getValue();
    }
  }
}
