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

package infra.jdbc.datasource;

import org.junit.jupiter.api.Test;

import java.sql.Connection;
import java.sql.Driver;
import java.sql.SQLException;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class SimpleDriverDataSourceTests {

  private static final String URL = "jdbc:test:example";

  @Test
  void asksTheDriverForANewConnectionOnEveryCall() throws SQLException {
    Driver driver = mock(Driver.class);
    Connection first = mock(Connection.class);
    Connection second = mock(Connection.class);
    given(driver.connect(URL, new Properties())).willReturn(first, second);

    var dataSource = new SimpleDriverDataSource(driver, URL);

    assertThat(dataSource.getConnection()).isSameAs(first);
    assertThat(dataSource.getConnection()).isSameAs(second);
  }

  @Test
  void mergesConnectionPropertiesWithExplicitCredentials() throws SQLException {
    Driver driver = mock(Driver.class);
    Connection connection = mock(Connection.class);
    var configured = new Properties();
    configured.setProperty("user", "default");
    configured.setProperty("applicationName", "sample");
    var expected = new Properties();
    expected.setProperty("user", "override");
    expected.setProperty("password", "secret");
    expected.setProperty("applicationName", "sample");
    given(driver.connect(URL, expected)).willReturn(connection);

    var dataSource = new SimpleDriverDataSource(driver, URL, configured);

    assertThat(dataSource.getConnection("override", "secret")).isSameAs(connection);
    assertThat(configured).containsEntry("user", "default").doesNotContainKey("password");
  }

}
