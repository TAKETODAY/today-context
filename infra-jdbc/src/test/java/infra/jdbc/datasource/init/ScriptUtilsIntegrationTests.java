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

package infra.jdbc.datasource.init;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.Parameter;
import org.junit.jupiter.params.ParameterizedClass;
import org.junit.jupiter.params.provider.EnumSource;

import java.nio.charset.StandardCharsets;
import java.sql.SQLException;
import java.util.List;

import infra.core.io.ByteArrayResource;
import infra.core.io.EncodedResource;
import infra.core.io.Resource;
import infra.jdbc.core.DataClassRowMapper;
import infra.jdbc.datasource.embedded.EmbeddedDatabaseType;

import static infra.jdbc.datasource.init.ScriptUtils.executeSqlScript;
import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link ScriptUtils}.
 *
 * @author Sam Brannen
 * @see ScriptUtilsUnitTests
 * @since 1.0
 */
@ParameterizedClass
@EnumSource(EmbeddedDatabaseType.class)
class ScriptUtilsIntegrationTests extends AbstractDatabaseInitializationTests {

  @Parameter
  EmbeddedDatabaseType databaseType;

  @Override
  protected EmbeddedDatabaseType getEmbeddedDatabaseType() {
    return this.databaseType;
  }

  @BeforeEach
  void setUpSchema() throws SQLException {
    executeSqlScript(db.getConnection(), encodedResource(usersSchema()), false, true, "--", null, "/*", "*/");
  }

  @Test
  void executeSqlScriptContainingMultiLineComments() throws SQLException {
    executeSqlScript(db.getConnection(), resource("test-data-with-multi-line-comments.sql"));
    assertUsersDatabaseCreated("Hoeller", "Brannen");
  }

  @Test
  void executeSqlScriptContainingSingleQuotesNestedInsideDoubleQuotes() throws SQLException {
    executeSqlScript(db.getConnection(), resource("users-data-with-single-quotes-nested-in-double-quotes.sql"));
    assertUsersDatabaseCreated("Hoeller", "Brannen");
  }

  @Test
  @SuppressWarnings({ "unchecked", "removal" })
  void statementWithMultipleResultSets() throws SQLException {

    EncodedResource resource = encodedResource(resource("users-data.sql"));
    executeSqlScript(db.getConnection(), resource, false, true, "--", null, "/*", "*/");

    assertUsersInDatabase(user("Sam", "Brannen"));

    resource = encodedResource(inlineResource("""
            SELECT last_name FROM users WHERE id = 0;
            UPDATE users SET first_name = 'Jane' WHERE id = 0;
            UPDATE users SET last_name = 'Smith' WHERE id = 0;
            SELECT last_name FROM users WHERE id = 0;
            GO
            """));

    String separator = "GO\n";
    executeSqlScript(db.getConnection(), resource, false, true, "--", separator, "/*", "*/");

    assertUsersInDatabase(user("Jane", "Smith"));
  }

  private void assertUsersInDatabase(User... expectedUsers) {
    List<User> users = jdbcTemplate.query("SELECT * FROM users WHERE id = 0",
            new DataClassRowMapper<>(User.class));
    assertThat(users).containsExactly(expectedUsers);
  }

  private static EncodedResource encodedResource(Resource resource) {
    return new EncodedResource(resource);
  }

  private static Resource inlineResource(String sql) {
    byte[] bytes = sql.getBytes(StandardCharsets.UTF_8);
    return new ByteArrayResource(bytes, "inline SQL");
  }

  private static User user(String firstName, String lastName) {
    return new User(0, firstName, lastName);
  }

  record User(int id, String firstName, String lastName) {
  }

}
