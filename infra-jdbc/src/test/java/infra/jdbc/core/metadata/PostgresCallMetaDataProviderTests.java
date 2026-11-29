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

import java.sql.Connection;
import java.sql.DatabaseMetaData;
import java.sql.SQLException;
import java.sql.Types;

import infra.jdbc.core.ColumnMapRowMapper;
import infra.jdbc.core.SqlOutParameter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class PostgresCallMetaDataProviderTests {

  private final DatabaseMetaData metadata = mock(DatabaseMetaData.class);

  @Test
  void sqlServerLeavesAnUnnamedParameterUnnamed() throws SQLException {
    var provider = new SqlServerCallMetaDataProvider(this.metadata);

    assertThat(provider.parameterNameToUse(null)).isNull();
  }

  @Test
  void tableMetadataPreservesCaseAndReturnsGeneratedKeys() throws SQLException {
    given(this.metadata.getUserName()).willReturn("default_schema");
    var provider = new PostgresTableMetaDataProvider(this.metadata);

    assertThat(provider.metaDataCatalogNameToUse("MixedCatalog")).isEqualTo("MixedCatalog");
    assertThat(provider.metaDataSchemaNameToUse("MixedSchema")).isEqualTo("MixedSchema");
    assertThat(provider.metaDataSchemaNameToUse(null)).isEqualTo("default_schema");
    assertThat(provider.isGetGeneratedKeysSimulated()).isTrue();
    assertThat(provider.getSimpleQueryForGetGeneratedKey("items", "id")).isEqualTo("RETURNING id");
  }

  @Test
  void usesConnectionSchemaUnlessOneIsExplicitlyRequested() throws SQLException {
    Connection connection = mock(Connection.class);
    given(this.metadata.getConnection()).willReturn(connection);
    given(connection.getSchema()).willReturn("current_schema");
    given(this.metadata.supportsSchemasInProcedureCalls()).willReturn(true);
    given(this.metadata.storesLowerCaseIdentifiers()).willReturn(true);
    var provider = new PostgresCallMetaDataProvider(this.metadata);
    provider.initializeWithMetaData(this.metadata);

    assertThat(provider.metaDataSchemaNameToUse(null)).isEqualTo("current_schema");
    assertThat(provider.metaDataSchemaNameToUse("EXPLICIT_SCHEMA")).isEqualTo("explicit_schema");
  }

  @Test
  void fallsBackToPublicSchemaAndUsesRefCursorsForResultSets() throws SQLException {
    given(this.metadata.getConnection()).willReturn(mock(Connection.class));
    var provider = new PostgresCallMetaDataProvider(this.metadata);

    assertThat(provider.metaDataSchemaNameToUse(null)).isEqualTo("public");
    assertThat(provider.isReturnResultSetSupported()).isFalse();
    assertThat(provider.isRefCursorSupported()).isTrue();
    assertThat(provider.getRefCursorSqlType()).isEqualTo(Types.OTHER);
  }

  @Test
  void mapsRefCursorButLeavesOtherOutputParametersUnmapped() throws SQLException {
    given(this.metadata.getConnection()).willReturn(mock(Connection.class));
    var provider = new PostgresCallMetaDataProvider(this.metadata);
    var cursorMeta = new CallParameterMetaData(true, "rows", DatabaseMetaData.functionColumnOut,
            Types.OTHER, "refcursor", true);
    var otherMeta = new CallParameterMetaData(true, "document", DatabaseMetaData.functionColumnOut,
            Types.OTHER, "jsonb", true);
    var countMeta = new CallParameterMetaData(true, "count", DatabaseMetaData.functionColumnOut,
            Types.INTEGER, "int4", false);

    var cursor = (SqlOutParameter) provider.createDefaultOutParameter("rows", cursorMeta);
    var other = (SqlOutParameter) provider.createDefaultOutParameter("document", otherMeta);
    var count = (SqlOutParameter) provider.createDefaultOutParameter("count", countMeta);

    assertThat(cursor.getRowMapper()).isInstanceOf(ColumnMapRowMapper.class);
    assertThat(cursor.getSqlType()).isEqualTo(Types.OTHER);
    assertThat(other.getRowMapper()).isNull();
    assertThat(count.getRowMapper()).isNull();
    assertThat(count.getSqlType()).isEqualTo(Types.INTEGER);
    assertThat(provider.byPassReturnParameter("returnValue")).isTrue();
    assertThat(provider.byPassReturnParameter("count")).isFalse();
  }

}
