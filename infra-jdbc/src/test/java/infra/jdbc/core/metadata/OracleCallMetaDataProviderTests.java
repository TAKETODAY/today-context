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

package infra.jdbc.core.metadata;

import org.junit.jupiter.api.Test;

import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.sql.Types;

import infra.jdbc.core.ColumnMapRowMapper;
import infra.jdbc.core.SqlOutParameter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class OracleCallMetaDataProviderTests {

  @Test
  void mapsAnOracleRefCursorToNamedResultRows() throws SQLException {
    var provider = new OracleCallMetaDataProvider(mock(DatabaseMetaData.class));
    var cursor = new CallParameterMetaData(false, "rows", DatabaseMetaData.procedureColumnOut,
            Types.OTHER, "REF CURSOR", true);

    assertThat(provider.createDefaultOutParameter("rows", cursor))
            .isInstanceOfSatisfying(SqlOutParameter.class, parameter -> {
              assertThat(parameter.getName()).isEqualTo("rows");
              assertThat(parameter.getSqlType()).isEqualTo(-10);
              assertThat(parameter.getRowMapper()).isInstanceOf(ColumnMapRowMapper.class);
            });
  }

}
