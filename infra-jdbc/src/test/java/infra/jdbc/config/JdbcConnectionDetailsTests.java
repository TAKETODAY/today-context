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

package infra.jdbc.config;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;

class JdbcConnectionDetailsTests {

  private final JdbcConnectionDetails details = mock(JdbcConnectionDetails.class, CALLS_REAL_METHODS);

  @Test
  void propertyBackedDetailsUseConfiguredCredentialsAndAllowAnXaOverride() {
    var properties = new DataSourceProperties();
    properties.setUrl("jdbc:h2:mem:details");
    properties.setUsername("tester");
    properties.setPassword("local-test-password");
    var details = new PropertiesJdbcConnectionDetails(properties);

    assertThat(details.getJdbcUrl()).isEqualTo("jdbc:h2:mem:details");
    assertThat(details.getUsername()).isEqualTo("tester");
    assertThat(details.getPassword()).isEqualTo("local-test-password");
    assertThat(details.getDriverClassName()).isEqualTo("org.h2.Driver");
    assertThat(details.getXaDataSourceClassName()).isEqualTo("org.h2.jdbcx.JdbcDataSource");

    properties.getXa().setDataSourceClassName("example.CustomXaDataSource");
    assertThat(details.getXaDataSourceClassName()).isEqualTo("example.CustomXaDataSource");
  }

  @Test
  void resolvesDriverAndXaDataSourceFromJdbcUrl() {
    given(this.details.getJdbcUrl()).willReturn("jdbc:postgresql://localhost/sample");

    assertThat(this.details.getDriverClassName()).isEqualTo("org.postgresql.Driver");
    assertThat(this.details.getXaDataSourceClassName()).isEqualTo("org.postgresql.xa.PGXADataSource");
  }

  @Test
  void unknownJdbcProtocolRequiresAnExplicitDriverButNotAnXaDataSource() {
    given(this.details.getJdbcUrl()).willReturn("jdbc:custom:sample");

    assertThatIllegalStateException().isThrownBy(this.details::getDriverClassName)
            .withMessage("'driverClassName' is required");
    assertThat(this.details.getXaDataSourceClassName()).isNull();
  }

}
