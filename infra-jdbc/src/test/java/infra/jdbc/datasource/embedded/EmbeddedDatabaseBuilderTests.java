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

package infra.jdbc.datasource.embedded;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.parallel.Execution;
import org.junit.jupiter.api.parallel.ExecutionMode;

import java.nio.charset.StandardCharsets;

import infra.core.io.ByteArrayResource;
import infra.core.io.ClassRelativeResourceLoader;
import infra.core.io.ResourceLoader;
import infra.jdbc.core.JdbcTemplate;
import infra.jdbc.datasource.init.CannotReadScriptException;
import infra.jdbc.datasource.init.ScriptStatementFailedException;
import infra.transaction.support.TransactionSynchronizationManager;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

/**
 * Integration tests for {@link EmbeddedDatabaseBuilder}.
 *
 * @author Keith Donald
 * @author Sam Brannen
 */
@Execution(ExecutionMode.SAME_THREAD)
public class EmbeddedDatabaseBuilderTests {

  @Test
  void appliesCustomScriptOptionsAndContinuesAfterStatementErrors() throws Exception {
    var sql = """
            # first comment
            ~ second comment
            DROP TABLE absent@@
            CREATE TABLE messages (text_value VARCHAR(20))@@
            INSERT INTO absent VALUES (1)@@
            INSERT INTO messages VALUES ('杭州')@@
            """;
    ResourceLoader loader = mock();
    given(loader.getResource("custom.sql")).willReturn(new ByteArrayResource(sql.getBytes(StandardCharsets.UTF_16LE)));
    EmbeddedDatabase database = new EmbeddedDatabaseBuilder(loader)
            .setType(EmbeddedDatabaseType.H2)
            .setName("script_options")
            .setDataSourceFactory(new SimpleDriverDataSourceFactory())
            .setScriptEncoding("UTF-16LE")
            .setSeparator("@@")
            .setCommentPrefixes("#", "~")
            .continueOnError(true)
            .addScript("custom.sql")
            .build();
    try {
      assertThat(new JdbcTemplate(database).queryForObject("SELECT text_value FROM messages", String.class))
              .isEqualTo("杭州");
      try (var connection = database.getConnection()) {
        assertThat(connection.getMetaData().getURL()).contains("script_options");
      }
    }
    finally {
      database.shutdown();
    }
  }

  @Test
  void ignoresFailedDropStatementsWhenPopulatingTheDatabase() {
    ResourceLoader loader = mock();
    given(loader.getResource("schema.sql")).willReturn(new ByteArrayResource(
            "DROP TABLE absent; CREATE TABLE messages (id INT);".getBytes(StandardCharsets.UTF_8)));
    var database = new EmbeddedDatabaseBuilder(loader)
            .setType(EmbeddedDatabaseType.H2).generateUniqueName(true)
            .ignoreFailedDrops(true).addScript("schema.sql").build();
    try {
      assertThat(new JdbcTemplate(database).queryForObject("SELECT COUNT(*) FROM messages", Integer.class)).isZero();
    }
    finally {
      database.shutdown();
    }
  }

  private final EmbeddedDatabaseBuilder builder = new EmbeddedDatabaseBuilder(
          new ClassRelativeResourceLoader(getClass()));

  @AfterEach
  void cleanup() {
    TransactionSynchronizationManager.clear();
  }

  @Test
  public void addDefaultScripts() throws Exception {
    doTwice(() -> {
      EmbeddedDatabase db = new EmbeddedDatabaseBuilder()//
              .addDefaultScripts()//
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  public void addScriptWithBogusFileName() {
    assertThatExceptionOfType(CannotReadScriptException.class).isThrownBy(
            new EmbeddedDatabaseBuilder().addScript("bogus.sql")::build);
  }

  @Test
  public void addScript() throws Exception {
    doTwice(() -> {
      EmbeddedDatabase db = builder//
              .addScript("db-schema.sql")//
              .addScript("db-test-data.sql")//
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  public void addScripts() throws Exception {
    doTwice(() -> {
      EmbeddedDatabase db = builder//
              .addScripts("db-schema.sql", "db-test-data.sql")//
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  public void addScriptsWithDefaultCommentPrefix() throws Exception {
    doTwice(() -> {
      EmbeddedDatabase db = builder//
              .addScripts("db-schema-comments.sql", "db-test-data.sql")//
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  public void addScriptsWithCustomCommentPrefix() throws Exception {
    doTwice(() -> {
      EmbeddedDatabase db = builder//
              .addScripts("db-schema-custom-comments.sql", "db-test-data.sql")//
              .setCommentPrefix("~")//
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  public void addScriptsWithCustomBlockComments() throws Exception {
    doTwice(() -> {
      EmbeddedDatabase db = builder//
              .addScripts("db-schema-block-comments.sql", "db-test-data.sql")//
              .setBlockCommentStartDelimiter("{*")//
              .setBlockCommentEndDelimiter("*}")//
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  public void setTypeToH2() throws Exception {
    doTwice(() -> {
      EmbeddedDatabase db = builder//
              .setType(EmbeddedDatabaseType.H2)//
              .addScripts("db-schema.sql", "db-test-data.sql")//
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  void setTypeConfigurerToCustomH2() {
    doTwice(() -> {
      EmbeddedDatabase db = builder
              .setDatabaseConfigurer(EmbeddedDatabaseConfigurer.customizeConfigurer(EmbeddedDatabaseType.H2, defaultConfigurer ->
                      new EmbeddedDatabaseConfigurerDelegate(defaultConfigurer) {
                        @Override
                        public void configureConnectionProperties(ConnectionProperties properties, String databaseName) {
                          super.configureConnectionProperties(properties, databaseName);
                        }
                      }))
              .addScripts("db-schema.sql", "db-test-data.sql")
              .build();
      assertDatabaseCreatedAndShutdown(db);
    });
  }

  @Test
  public void createSameSchemaTwiceWithoutUniqueDbNames() throws Exception {
    EmbeddedDatabase db1 = new EmbeddedDatabaseBuilder(new ClassRelativeResourceLoader(getClass()))
            .addScripts("db-schema-without-dropping.sql").build();
    try {
      assertThatExceptionOfType(ScriptStatementFailedException.class)
              .isThrownBy(() ->
                      new EmbeddedDatabaseBuilder(new ClassRelativeResourceLoader(getClass()))
                              .addScripts("db-schema-without-dropping.sql").build());
    }
    finally {
      db1.shutdown();
    }
  }

  @Test
  public void createSameSchemaTwiceWithGeneratedUniqueDbNames() throws Exception {
    EmbeddedDatabase db1 = new EmbeddedDatabaseBuilder(new ClassRelativeResourceLoader(getClass()))//
            .addScripts("db-schema-without-dropping.sql", "db-test-data.sql")//
            .generateUniqueName(true)//
            .build();

    JdbcTemplate template1 = new JdbcTemplate(db1);
    assertNumRowsInTestTable(template1, 1);
    template1.update("insert into T_TEST (NAME) values ('Sam')");
    assertNumRowsInTestTable(template1, 2);

    EmbeddedDatabase db2 = new EmbeddedDatabaseBuilder(new ClassRelativeResourceLoader(getClass()))//
            .addScripts("db-schema-without-dropping.sql", "db-test-data.sql")//
            .generateUniqueName(true)//
            .build();
    assertDatabaseCreated(db2);

    db1.shutdown();
    db2.shutdown();
  }

  private void doTwice(Runnable test) {
    test.run();
    test.run();
  }

  private void assertNumRowsInTestTable(JdbcTemplate template, int count) {
    assertThat(template.queryForObject("select count(*) from T_TEST", Integer.class).intValue()).isEqualTo(count);
  }

  private void assertDatabaseCreated(EmbeddedDatabase db) {
    assertNumRowsInTestTable(new JdbcTemplate(db), 1);
  }

  private void assertDatabaseCreatedAndShutdown(EmbeddedDatabase db) {
    assertDatabaseCreated(db);
    db.shutdown();
  }

}
