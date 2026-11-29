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

package infra.sql.config.init;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;

import infra.context.properties.bind.Binder;
import infra.context.properties.source.MapConfigurationPropertySource;
import infra.sql.init.DatabaseInitializationMode;

import static org.assertj.core.api.Assertions.assertThat;

class SqlInitializationPropertiesTests {

  @Test
  void defaultsToEmbeddedInitializationWithStandardScriptNamingAndSeparator() {
    var properties = new Binder(new MapConfigurationPropertySource())
            .bindOrCreate("sql.init", SqlInitializationProperties.class);

    assertThat(properties.getMode()).isEqualTo(DatabaseInitializationMode.EMBEDDED);
    assertThat(properties.getPlatform()).isEqualTo("all");
    assertThat(properties.getSeparator()).isEqualTo(";");
    assertThat(properties.isContinueOnError()).isFalse();
  }

  @Test
  void bindsScriptLocationsCredentialsAndExecutionOptions() {
    var source = new MapConfigurationPropertySource(Map.of(
            "sql.init.schema-locations[0]", "classpath:schema-test.sql",
            "sql.init.data-locations[0]", "classpath:seed-test.sql",
            "sql.init.platform", "test",
            "sql.init.username", "initializer",
            "sql.init.password", "sample",
            "sql.init.continue-on-error", "true",
            "sql.init.separator", "@@",
            "sql.init.encoding", "UTF-16LE",
            "sql.init.mode", "always"));

    var properties = new Binder(source).bind("sql.init", SqlInitializationProperties.class).get();

    assertThat(properties.getSchemaLocations()).containsExactly("classpath:schema-test.sql");
    assertThat(properties.getDataLocations()).containsExactly("classpath:seed-test.sql");
    assertThat(properties.getPlatform()).isEqualTo("test");
    assertThat(properties.getUsername()).isEqualTo("initializer");
    assertThat(properties.getPassword()).isEqualTo("sample");
    assertThat(properties.isContinueOnError()).isTrue();
    assertThat(properties.getSeparator()).isEqualTo("@@");
    assertThat(properties.getEncoding()).isEqualTo(StandardCharsets.UTF_16LE);
    assertThat(properties.getMode()).isEqualTo(DatabaseInitializationMode.ALWAYS);
  }

}
