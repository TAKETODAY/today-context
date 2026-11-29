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

package infra.jdbc.datasource.init;

import org.assertj.core.api.Assertions;
import org.assertj.core.util.Strings;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.LineNumberReader;
import java.io.StringReader;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import infra.core.io.ByteArrayResource;
import infra.core.io.ClassPathResource;
import infra.core.io.EncodedResource;

import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Unit tests for {@link ScriptUtils}.
 *
 * @author Thomas Risberg
 * @author Sam Brannen
 * @author Phillip Webb
 * @author Chris Baldwin
 * @author Nicolas Debeissat
 * @see ScriptUtilsIntegrationTests
 * @since 1.0
 */
public class ScriptUtilsUnitTests {

  @Test
  @SuppressWarnings("deprecation")
  public void splitSqlScriptDelimitedWithSemicolon() {
    String rawStatement1 = "insert into customer (id, name)\nvalues (1, 'Rod ; Johnson'), (2, 'Adrian \n Collier')";
    String cleanedStatement1 = "insert into customer (id, name) values (1, 'Rod ; Johnson'), (2, 'Adrian \n Collier')";
    String rawStatement2 = "insert into orders(id, order_date, customer_id)\nvalues (1, '2008-01-02', 2)";
    String cleanedStatement2 = "insert into orders(id, order_date, customer_id) values (1, '2008-01-02', 2)";
    String rawStatement3 = "insert into orders(id, order_date, customer_id) values (1, '2008-01-02', 2)";
    String cleanedStatement3 = "insert into orders(id, order_date, customer_id) values (1, '2008-01-02', 2)";

    String delimiter = ";";
    String script = Strings.join(rawStatement1, rawStatement2, rawStatement3).with(delimiter);

    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(script, delimiter, statements);

    assertThat(statements).containsExactly(cleanedStatement1, cleanedStatement2, cleanedStatement3);
  }

  @Test
  @SuppressWarnings("deprecation")
  public void splitSqlScriptDelimitedWithNewLine() {
    String statement1 = "insert into customer (id, name) values (1, 'Rod ; Johnson'), (2, 'Adrian \n Collier')";
    String statement2 = "insert into orders(id, order_date, customer_id) values (1, '2008-01-02', 2)";
    String statement3 = "insert into orders(id, order_date, customer_id) values (1, '2008-01-02', 2)";

    String delimiter = "\n";
    String script = Strings.join(statement1, statement2, statement3).with(delimiter);

    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(script, delimiter, statements);

    assertThat(statements).containsExactly(statement1, statement2, statement3);
  }

  @Test
  @SuppressWarnings("deprecation")
  public void splitSqlScriptDelimitedWithNewLineButDefaultDelimiterSpecified() {
    String statement1 = "do something";
    String statement2 = "do something else";

    String script = Strings.join(statement1, statement2).with("\n");

    List<String> statements = new ArrayList<>();

    ScriptUtils.splitSqlScript(script, ScriptUtils.DEFAULT_STATEMENT_SEPARATOR, statements);

    assertThat(statements).as("stripped but not split statements").containsExactly(script.replace('\n', ' '));
  }

  @Test
  @SuppressWarnings("deprecation")
  public void splitScriptWithSingleQuotesNestedInsideDoubleQuotes() {
    String statement1 = "select '1' as \"Dogbert's owner's\" from dual";
    String statement2 = "select '2' as \"Dilbert's\" from dual";

    String delimiter = ";";
    String script = Strings.join(statement1, statement2).with(delimiter);

    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(script, delimiter, statements);

    assertThat(statements).containsExactly(statement1, statement2);
  }

  @Test
  @SuppressWarnings("deprecation")
  public void readAndSplitScriptWithMultipleNewlinesAsSeparator() throws Exception {
    String script = readScript("db-test-data-multi-newline.sql");
    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(script, "\n\n", statements);

    String statement1 = "insert into T_TEST (NAME) values ('Keith')";
    String statement2 = "insert into T_TEST (NAME) values ('Dave')";

    assertThat(statements).containsExactly(statement1, statement2);
  }

  @Test
  public void readAndSplitScriptContainingComments() throws Exception {
    String script = readScript("test-data-with-comments.sql");
    splitScriptContainingComments(script, ScriptUtils.DEFAULT_COMMENT_PREFIXES);
  }

  @Test
  public void readAndSplitScriptContainingCommentsWithWindowsLineEnding() throws Exception {
    String script = readScript("test-data-with-comments.sql").replace("\n", "\r\n");
    splitScriptContainingComments(script, ScriptUtils.DEFAULT_COMMENT_PREFIXES);
  }

  @Test
  public void readAndSplitScriptContainingCommentsWithMultiplePrefixes() throws Exception {
    String script = readScript("test-data-with-multi-prefix-comments.sql");
    splitScriptContainingComments(script, "--", "#", "^");
  }

  @SuppressWarnings("deprecation")
  private void splitScriptContainingComments(String script, String... commentPrefixes) {
    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(null, script, ";", commentPrefixes, ScriptUtils.DEFAULT_BLOCK_COMMENT_START_DELIMITER,
            ScriptUtils.DEFAULT_BLOCK_COMMENT_END_DELIMITER, statements);

    String statement1 = "insert into customer (id, name) values (1, 'Rod; Johnson'), (2, 'Adrian Collier')";
    String statement2 = "insert into orders(id, order_date, customer_id) values (1, '2008-01-02', 2)";
    String statement3 = "insert into orders(id, order_date, customer_id) values (1, '2008-01-02', 2)";
    // Statement 4 addresses the error described in SPR-9982.
    String statement4 = "INSERT INTO persons( person_id , name) VALUES( 1 , 'Name' )";

    assertThat(statements).containsExactly(statement1, statement2, statement3, statement4);
  }

  @Test
  @SuppressWarnings("deprecation")
  public void readAndSplitScriptContainingCommentsWithLeadingTabs() throws Exception {
    String script = readScript("test-data-with-comments-and-leading-tabs.sql");
    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(script, ';', statements);

    String statement1 = "insert into customer (id, name) values (1, 'Sam Brannen')";
    String statement2 = "insert into orders(id, order_date, customer_id) values (1, '2013-06-08', 1)";
    String statement3 = "insert into orders(id, order_date, customer_id) values (2, '2013-06-08', 1)";

    assertThat(statements).containsExactly(statement1, statement2, statement3);
  }

  @Test  //
  @SuppressWarnings("deprecation")
  public void readAndSplitScriptContainingMultiLineComments() throws Exception {
    String script = readScript("test-data-with-multi-line-comments.sql");
    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(script, ';', statements);

    String statement1 = "INSERT INTO users(first_name, last_name) VALUES('Juergen', 'Hoeller')";
    String statement2 = "INSERT INTO users(first_name, last_name) VALUES( 'Sam' , 'Brannen' )";

    assertThat(statements).containsExactly(statement1, statement2);
  }

  @Test
  @SuppressWarnings("deprecation")
  public void readAndSplitScriptContainingMultiLineNestedComments() throws Exception {
    String script = readScript("test-data-with-multi-line-nested-comments.sql");
    List<String> statements = new ArrayList<>();
    ScriptUtils.splitSqlScript(script, ';', statements);

    String statement1 = "INSERT INTO users(first_name, last_name) VALUES('Juergen', 'Hoeller')";
    String statement2 = "INSERT INTO users(first_name, last_name) VALUES( 'Sam' , 'Brannen' )";

    assertThat(statements).containsExactly(statement1, statement2);
  }

  @ParameterizedTest
  @CsvSource(delimiter = '|', quoteCharacter = '~', textBlock = """
          # semicolon
          ~select 1\n select ';'~                                                            | ;      | false
          ~select 1\n select ";"~                                                            | ;      | false
          ~select 1; select 2~                                                               | ;      | true

          # newline
          ~select 1; select '\n'~                                                            | ~\n~   | false
          ~select 1; select "\n"~                                                            | ~\n~   | false
          ~select 1\n select 2~                                                              | ~\n~   | true

          # double newline
          ~select 1\n select 2~                                                              | ~\n\n~ | false
          ~select 1\n\n select 2~                                                            | ~\n\n~ | true

          # semicolon with MySQL style escapes '\\'
          ~insert into users(first, last)\n values('a\\\\', 'b;')~                           | ;      | false
          ~insert into users(first, last)\n values('Charles', 'd\\'Artagnan'); select 1~     | ;      | true

          # semicolon inside comments
          ~-- a;b;c\n insert into colors(color_num) values(42);~                             | ;      | true
          ~/* a;b;c */\n insert into colors(color_num) values(42);~                          | ;      | true
          ~-- a;b;c\n insert into colors(color_num) values(42)~                              | ;      | false
          ~/* a;b;c */\n insert into colors(color_num) values(42)~                           | ;      | false

          # single quotes inside comments
          ~-- What\\'s your favorite color?\n insert into colors(color_num) values(42);~     | ;      | true
          ~-- What's your favorite color?\n insert into colors(color_num) values(42);~       | ;      | true
          ~/* What\\'s your favorite color? */\n insert into colors(color_num) values(42);~  | ;      | true
          ~/* What's your favorite color? */\n insert into colors(color_num) values(42);~    | ;      | true

          # double quotes inside comments
          ~-- double " quotes\n insert into colors(color_num) values(42);~                   | ;      | true
          ~-- double \\" quotes\n insert into colors(color_num) values(42);~                 | ;      | true
          ~/* double " quotes */\n insert into colors(color_num) values(42);~                | ;      | true
          ~/* double \\" quotes */\n insert into colors(color_num) values(42);~              | ;      | true
          """)
  @SuppressWarnings("deprecation")
  public void containsStatementSeparator(String script, String delimiter, boolean expected) {
    // Indirectly tests ScriptUtils.containsStatementSeparator(EncodedResource, String, String, String[], String, String).
    Assertions.assertThat(ScriptUtils.containsSqlScriptDelimiters(script, delimiter)).isEqualTo(expected);
  }

  @Test
  void wrapsFailureToCreateJdbcStatementWithScriptContext() throws SQLException {
    var connection = mock(Connection.class);
    var failure = new SQLException("cannot create statement");
    given(connection.createStatement()).willThrow(failure);

    assertThatThrownBy(() -> ScriptUtils.executeSqlScript(connection, script("select 1;")))
            .isInstanceOf(UncategorizedScriptException.class).hasMessageContaining("migration.sql").hasCause(failure);
  }

  @Test
  void drainsMixedResultsAndIgnoresFailureToCloseStatement() throws SQLException {
    var connection = mock(Connection.class);
    var statement = mock(Statement.class);
    given(connection.createStatement()).willReturn(statement);
    given(statement.getUpdateCount()).willReturn(3, -1, -1);
    given(statement.getMoreResults()).willReturn(true, false);
    willThrow(new SQLException("driver failed to close statement")).given(statement).close();

    ScriptUtils.executeSqlScript(connection, script("select 1; select 2;"));

    var order = inOrder(statement);
    order.verify(statement).execute("select 1");
    order.verify(statement).getUpdateCount();
    order.verify(statement).getResultSet();
    order.verify(statement).execute("select 2");
    order.verify(statement).close();
    verify(statement, times(3)).getUpdateCount();
    verify(statement, times(4)).getMoreResults();
  }

  @Test
  void parseExceptionRetainsTheResourceAndUnderlyingCause() {
    var cause = new IllegalArgumentException("unexpected token");
    var resource = new EncodedResource(script("SELECT"));

    assertThat(new ScriptParseException("incomplete statement", resource, cause))
            .hasMessageContaining("migration.sql", "incomplete statement").hasCause(cause);
  }

  @Test
  void rejectsUnclosedBlockCommentBeforeOpeningAStatement() {
    var connection = mock(Connection.class);

    assertThatThrownBy(() -> ScriptUtils.executeSqlScript(connection, script("select 1 /* unfinished")))
            .isInstanceOf(ScriptParseException.class).hasMessageContaining("end delimiter", "migration.sql");
    verifyNoInteractions(connection);

    List<String> statements = new ArrayList<>();
    assertThatThrownBy(() -> ScriptUtils.splitSqlScript("select 1 /* unfinished", ';', statements))
            .isInstanceOf(ScriptParseException.class).hasMessageContaining("end delimiter");
    assertThat(statements).isEmpty();
  }

  @Test
  void readingWithOneCommentPrefixPreservesBlockCommentEnd() throws Exception {
    try (var reader = new LineNumberReader(new StringReader("-- discard\n-- keep */\nselect 1;"))) {
      assertThat(ScriptUtils.readScript(reader, "--", ";", "*/")).isEqualTo("-- keep */\nselect 1;");
    }
    try (var reader = new LineNumberReader(new StringReader("select 1;\n-- discard"))) {
      assertThat(ScriptUtils.readScript(reader, "--", ";", null)).isEqualTo("select 1;");
    }
  }

  @Test
  void executesScriptWithoutDelimiterUsingLineBreaks() throws SQLException {
    var connection = mock(Connection.class);
    var statement = mock(Statement.class);
    given(connection.createStatement()).willReturn(statement);
    given(statement.getUpdateCount()).willReturn(-1);

    ScriptUtils.executeSqlScript(connection, new EncodedResource(script("select ';'\nselect 2")),
            false, false, "--", null, "/*", "*/");

    var order = inOrder(statement);
    order.verify(statement).execute("select ';'");
    order.verify(statement).execute("select 2");
    order.verify(statement).close();
  }

  private static ByteArrayResource script(String sql) {
    return new ByteArrayResource(sql.getBytes(UTF_8), "migration.sql");
  }

  private String readScript(String path) throws Exception {
    EncodedResource resource = new EncodedResource(new ClassPathResource(path, getClass()));
    return ScriptUtils.readScript(resource, ScriptUtils.DEFAULT_STATEMENT_SEPARATOR, ScriptUtils.DEFAULT_COMMENT_PREFIXES,
            ScriptUtils.DEFAULT_BLOCK_COMMENT_END_DELIMITER);
  }

}
