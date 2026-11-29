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

package infra.jdbc.datasource;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.Properties;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.spy;
import static org.mockito.Mockito.verify;

/**
 * @author Rod Johnson
 */
public class DriverManagerDataSourceTests {

  @Test
  void connectsToAnInMemoryDatabaseThroughDriverManager() throws SQLException {
    String url = "jdbc:h2:mem:" + UUID.randomUUID();
    var source = new DriverManagerDataSource("  " + url + "  ", "sa", "");
    source.setDriverClassName(" org.h2.Driver ");

    try (Connection connection = source.getConnection(); var statement = connection.createStatement();
            var rows = statement.executeQuery("SELECT 42")) {
      assertThat(source.getUrl()).isEqualTo(url);
      assertThat(rows.next()).isTrue();
      assertThat(rows.getInt(1)).isEqualTo(42);
    }
  }

  @Test
  void mergesExplicitCredentialsAndAppliesCatalogAndSchema() throws SQLException {
    var properties = new Properties();
    properties.setProperty("user", "default");
    properties.setProperty("mode", "test");
    var source = spy(new DriverManagerDataSource("jdbc:example:test", properties));
    var expected = new Properties();
    expected.setProperty("user", "explicit");
    expected.setProperty("password", "sample");
    expected.setProperty("mode", "test");
    Connection connection = mock(Connection.class);
    doReturn(connection).when(source).getConnectionFromDriverManager("jdbc:example:test", expected);
    source.setCatalog("catalog");
    source.setSchema("schema");

    assertThat(source.getConnection("explicit", "sample")).isSameAs(connection);
    assertThat(source.getCatalog()).isEqualTo("catalog");
    assertThat(source.getSchema()).isEqualTo("schema");
    assertThat(properties).containsEntry("user", "default");
    verify(connection).setCatalog("catalog");
    verify(connection).setSchema("schema");
  }

  @Test
  void rejectsMissingUrlAndBlankDriverName() {
    var source = new DriverManagerDataSource();
    assertThatIllegalStateException().isThrownBy(source::getConnection).withMessage("'url' not set");
    assertThatIllegalArgumentException().isThrownBy(() -> source.setDriverClassName(" "))
            .withMessageContaining("driverClassName");
    assertThat(new DriverManagerDataSource("jdbc:example:test").getUrl()).isEqualTo("jdbc:example:test");
  }

  @Test
  void abstractDataSourceDefaultsAndWrapperContract() throws Exception {
    var source = mock(AbstractDataSource.class, CALLS_REAL_METHODS);
    assertThat(source.getLoginTimeout()).isZero();
    assertThat(source.getParentLogger()).isEqualTo(java.util.logging.Logger.getGlobal());
    assertThat(source.isWrapperFor(javax.sql.DataSource.class)).isTrue();
    assertThat(source.isWrapperFor(String.class)).isFalse();
    assertThat(source.unwrap(javax.sql.DataSource.class)).isSameAs(source);
    assertThatThrownBy(() -> source.unwrap(String.class)).isInstanceOf(java.sql.SQLException.class);
    assertThatThrownBy(() -> source.setLoginTimeout(1)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(source::getLogWriter).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> source.setLogWriter(null)).isInstanceOf(UnsupportedOperationException.class);
  }

  private Connection connection = mock(Connection.class);

  @Test
  public void testStandardUsage() throws Exception {
    final String jdbcUrl = "url";
    final String uname = "uname";
    final String pwd = "pwd";

    class TestDriverManagerDataSource extends DriverManagerDataSource {
      @Override
      protected Connection getConnectionFromDriverManager(String url, Properties props) {
        assertThat(url).isEqualTo(jdbcUrl);
        assertThat(props.getProperty("user")).isEqualTo(uname);
        assertThat(props.getProperty("password")).isEqualTo(pwd);
        return connection;
      }
    }

    DriverManagerDataSource ds = new TestDriverManagerDataSource();
    //ds.setDriverClassName("foobar");
    ds.setUrl(jdbcUrl);
    ds.setUsername(uname);
    ds.setPassword(pwd);

    Connection actualCon = ds.getConnection();
    assertThat(actualCon == connection).isTrue();

    assertThat(ds.getUrl().equals(jdbcUrl)).isTrue();
    assertThat(ds.getPassword().equals(pwd)).isTrue();
    assertThat(ds.getUsername().equals(uname)).isTrue();
  }

  @Test
  public void testUsageWithConnectionProperties() throws Exception {
    final String jdbcUrl = "url";

    final Properties connProps = new Properties();
    connProps.setProperty("myProp", "myValue");
    connProps.setProperty("yourProp", "yourValue");
    connProps.setProperty("user", "uname");
    connProps.setProperty("password", "pwd");

    class TestDriverManagerDataSource extends DriverManagerDataSource {
      @Override
      protected Connection getConnectionFromDriverManager(String url, Properties props) {
        assertThat(url).isEqualTo(jdbcUrl);
        assertThat(props.getProperty("user")).isEqualTo("uname");
        assertThat(props.getProperty("password")).isEqualTo("pwd");
        assertThat(props.getProperty("myProp")).isEqualTo("myValue");
        assertThat(props.getProperty("yourProp")).isEqualTo("yourValue");
        return connection;
      }
    }

    DriverManagerDataSource ds = new TestDriverManagerDataSource();
    //ds.setDriverClassName("foobar");
    ds.setUrl(jdbcUrl);
    ds.setConnectionProperties(connProps);

    Connection actualCon = ds.getConnection();
    assertThat(actualCon == connection).isTrue();

    assertThat(ds.getUrl().equals(jdbcUrl)).isTrue();
  }

  @Test
  public void testUsageWithConnectionPropertiesAndUserCredentials() throws Exception {
    final String jdbcUrl = "url";
    final String uname = "uname";
    final String pwd = "pwd";

    final Properties connProps = new Properties();
    connProps.setProperty("myProp", "myValue");
    connProps.setProperty("yourProp", "yourValue");
    connProps.setProperty("user", "uname2");
    connProps.setProperty("password", "pwd2");

    class TestDriverManagerDataSource extends DriverManagerDataSource {
      @Override
      protected Connection getConnectionFromDriverManager(String url, Properties props) {
        assertThat(url).isEqualTo(jdbcUrl);
        assertThat(props.getProperty("user")).isEqualTo(uname);
        assertThat(props.getProperty("password")).isEqualTo(pwd);
        assertThat(props.getProperty("myProp")).isEqualTo("myValue");
        assertThat(props.getProperty("yourProp")).isEqualTo("yourValue");
        return connection;
      }
    }

    DriverManagerDataSource ds = new TestDriverManagerDataSource();
    //ds.setDriverClassName("foobar");
    ds.setUrl(jdbcUrl);
    ds.setUsername(uname);
    ds.setPassword(pwd);
    ds.setConnectionProperties(connProps);

    Connection actualCon = ds.getConnection();
    assertThat(actualCon == connection).isTrue();

    assertThat(ds.getUrl().equals(jdbcUrl)).isTrue();
    assertThat(ds.getPassword().equals(pwd)).isTrue();
    assertThat(ds.getUsername().equals(uname)).isTrue();
  }

  @Test
  public void testInvalidClassName() throws Exception {
    String bogusClassName = "foobar";
    DriverManagerDataSource ds = new DriverManagerDataSource();
    assertThatIllegalStateException().isThrownBy(() ->
                    ds.setDriverClassName(bogusClassName))
            .withCauseInstanceOf(ClassNotFoundException.class);
  }

}
