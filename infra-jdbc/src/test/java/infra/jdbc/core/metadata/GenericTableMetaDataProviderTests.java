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
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.sql.DatabaseMetaData;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.List;

import infra.dao.DataAccessResourceFailureException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
class GenericTableMetaDataProviderTests {

  @Test
  void shouldCreateGenericTableMetaDataProvider() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThat(provider).isNotNull();
  }

  @Test
  void shouldSetAndGetStoresUpperCaseIdentifiers() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    provider.setStoresUpperCaseIdentifiers(true);
    assertThat(provider.isStoresUpperCaseIdentifiers()).isTrue();

    provider.setStoresUpperCaseIdentifiers(false);
    assertThat(provider.isStoresUpperCaseIdentifiers()).isFalse();
  }

  @Test
  void shouldSetAndGetStoresLowerCaseIdentifiers() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    provider.setStoresLowerCaseIdentifiers(true);
    assertThat(provider.isStoresLowerCaseIdentifiers()).isTrue();

    provider.setStoresLowerCaseIdentifiers(false);
    assertThat(provider.isStoresLowerCaseIdentifiers()).isFalse();
  }

  @Test
  void shouldReturnTableColumnMetaDataUsage() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThat(provider.isTableColumnMetaDataUsed()).isFalse();
  }

  @Test
  void shouldGetTableParameterMetaData() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    List<TableParameterMetaData> metaData = provider.getTableParameterMetaData();

    assertThat(metaData).isNotNull();
    assertThat(metaData).isEmpty();
  }

  @Test
  void shouldReturnGetGeneratedKeysSupport() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThat(provider.isGetGeneratedKeysSupported()).isTrue();
  }

  @Test
  void shouldReturnGetGeneratedKeysSimulation() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThat(provider.isGetGeneratedKeysSimulated()).isFalse();
  }

  @Test
  void shouldReturnNullForSimpleQueryForGetGeneratedKey() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String result = provider.getSimpleQueryForGetGeneratedKey("test_table", "id");

    assertThat(result).isNull();
  }

  @Test
  void shouldSetGetGeneratedKeysSupported() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    provider.setGetGeneratedKeysSupported(false);
    assertThat(provider.isGetGeneratedKeysSupported()).isFalse();

    provider.setGetGeneratedKeysSupported(true);
    assertThat(provider.isGetGeneratedKeysSupported()).isTrue();
  }

  @Test
  void shouldSetGeneratedKeysColumnNameArraySupported() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    provider.setGeneratedKeysColumnNameArraySupported(false);
    assertThat(provider.isGeneratedKeysColumnNameArraySupported()).isFalse();

    provider.setGeneratedKeysColumnNameArraySupported(true);
    assertThat(provider.isGeneratedKeysColumnNameArraySupported()).isTrue();
  }

  @Test
  void shouldInitializeWithMetaData() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.supportsGetGeneratedKeys()).thenReturn(true);
    when(databaseMetaData.getDatabaseProductName()).thenReturn("MySQL");
    when(databaseMetaData.storesUpperCaseIdentifiers()).thenReturn(true);
    when(databaseMetaData.storesLowerCaseIdentifiers()).thenReturn(false);
    when(databaseMetaData.getIdentifierQuoteString()).thenReturn("`");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.initializeWithMetaData(databaseMetaData);

    assertThat(provider.isGetGeneratedKeysSupported()).isTrue();
    assertThat(provider.isGeneratedKeysColumnNameArraySupported()).isTrue();
    assertThat(provider.isStoresUpperCaseIdentifiers()).isTrue();
    assertThat(provider.isStoresLowerCaseIdentifiers()).isFalse();
    assertThat(provider.getIdentifierQuoteString()).isEqualTo("`");
  }

  @Test
  void shouldHandleExceptionWhenInitializingWithMetaData() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.supportsGetGeneratedKeys()).thenThrow(new SQLException("Test exception"));

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    assertThatCode(() -> provider.initializeWithMetaData(databaseMetaData)).doesNotThrowAnyException();
  }

  @Test
  void shouldHandleUnsupportedGeneratedKeys() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.supportsGetGeneratedKeys()).thenReturn(false);
    when(databaseMetaData.getDatabaseProductName()).thenReturn("MySQL");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.initializeWithMetaData(databaseMetaData);

    assertThat(provider.isGetGeneratedKeysSupported()).isFalse();
    assertThat(provider.isGeneratedKeysColumnNameArraySupported()).isFalse();
  }

  @Test
  void shouldHandleProductsNotSupportingGeneratedKeysColumnNameArray() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.supportsGetGeneratedKeys()).thenReturn(true);
    when(databaseMetaData.getDatabaseProductName()).thenReturn("HSQL Database Engine");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.initializeWithMetaData(databaseMetaData);

    assertThat(provider.isGeneratedKeysColumnNameArraySupported()).isFalse();
  }

  @Test
  void shouldTableNameToUseWithUpperCaseIdentifiers() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresUpperCaseIdentifiers(true);
    provider.setStoresLowerCaseIdentifiers(false);

    String result = provider.tableNameToUse("test_table");

    assertThat(result).isEqualTo("TEST_TABLE");
  }

  @Test
  void shouldTableNameToUseWithLowerCaseIdentifiers() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresUpperCaseIdentifiers(false);
    provider.setStoresLowerCaseIdentifiers(true);

    String result = provider.tableNameToUse("TEST_TABLE");

    assertThat(result).isEqualTo("test_table");
  }

  @Test
  void shouldTableNameToUseWithMixedCaseIdentifiers() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresUpperCaseIdentifiers(false);
    provider.setStoresLowerCaseIdentifiers(false);

    String tableName = "Test_Table";
    String result = provider.tableNameToUse(tableName);

    assertThat(result).isEqualTo(tableName);
  }

  @Test
  void shouldColumnNameToUse() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresUpperCaseIdentifiers(true);

    String result = provider.columnNameToUse("id");

    assertThat(result).isEqualTo("ID");
  }

  @Test
  void shouldCatalogNameToUse() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresLowerCaseIdentifiers(true);

    String result = provider.catalogNameToUse("CATALOG");

    assertThat(result).isEqualTo("CATALOG");
  }

  @Test
  void shouldSchemaNameToUse() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresUpperCaseIdentifiers(true);

    String result = provider.schemaNameToUse("schema");

    assertThat(result).isEqualTo("SCHEMA");
  }

  @Test
  void shouldReturnMetaDataCatalogNameToUse() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresLowerCaseIdentifiers(true);

    String result = provider.metaDataCatalogNameToUse("CATALOG");

    assertThat(result).isEqualTo("CATALOG");
  }

  @Test
  void shouldReturnMetaDataSchemaNameToUse() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresUpperCaseIdentifiers(true);
    when(databaseMetaData.getUserName()).thenReturn("testuser");

    String result = provider.metaDataSchemaNameToUse("schema");

    assertThat(result).isEqualTo("SCHEMA");
  }

  @Test
  void shouldReturnDefaultSchemaNameToUse() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.setStoresUpperCaseIdentifiers(true);

    String result = provider.metaDataSchemaNameToUse(null);

    assertThat(result).isEqualTo("TESTUSER");
  }

  @Test
  void shouldGetIdentifierQuoteString() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.getIdentifierQuoteString()).thenReturn("\"");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.initializeWithMetaData(databaseMetaData);

    assertThat(provider.getIdentifierQuoteString()).isEqualTo("\"");
  }

  @Test
  void shouldInitializeWithTableColumnMetaData() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithTableColumnMetaData(databaseMetaData, null, null, "test_table"))
            .doesNotThrowAnyException();

    assertThat(provider.isTableColumnMetaDataUsed()).isTrue();
  }

  @Test
  void shouldHandleExceptionDuringTableColumnMetaDataInitialization() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.getTables(null, null, "TEST_TABLE", null))
            .thenThrow(new SQLException("Database error"));

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithTableColumnMetaData(databaseMetaData, null, null, "test_table"))
            .doesNotThrowAnyException();

    assertThat(provider.isTableColumnMetaDataUsed()).isTrue();
    assertThat(provider.getTableParameterMetaData()).isEmpty();
  }

  @Test
  void shouldTableNameToUseReturnNullForNullInput() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String result = provider.tableNameToUse(null);

    assertThat(result).isNull();
  }

  @Test
  void shouldColumnNameToUseReturnNullForNullInput() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String result = provider.columnNameToUse(null);

    assertThat(result).isNull();
  }

  @Test
  void shouldCatalogNameToUseReturnNullForNullInput() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String result = provider.catalogNameToUse(null);

    assertThat(result).isNull();
  }

  @Test
  void shouldSchemaNameToUseReturnNullForNullInput() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String result = provider.schemaNameToUse(null);

    assertThat(result).isNull();
  }

  @Test
  void shouldMetaDataCatalogNameToUseReturnNullForNullInput() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String result = provider.metaDataCatalogNameToUse(null);

    assertThat(result).isNull();
  }

  @Test
  void shouldGetDefaultSchema() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String defaultSchema = provider.getDefaultSchema();

    assertThat(defaultSchema).isEqualTo("testuser");
  }

  @Test
  void shouldGetDatabaseVersion() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.getDatabaseProductVersion()).thenReturn("8.0.0");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);
    provider.initializeWithMetaData(databaseMetaData);

    String version = provider.getDatabaseVersion();

    assertThat(version).isEqualTo("8.0.0");
  }

  @Test
  void shouldGetDatabaseVersionReturnNullWhenNotInitialized() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    String version = provider.getDatabaseVersion();

    assertThat(version).isNull();
  }

  @Test
  void shouldHandleSQLExceptionWhenGettingDatabaseVersion() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.getDatabaseProductVersion()).thenThrow(new SQLException("Error"));

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithMetaData(databaseMetaData)).doesNotThrowAnyException();

    String version = provider.getDatabaseVersion();
    assertThat(version).isNull();
  }

  @Test
  void shouldHandleSQLExceptionWhenGettingIdentifierQuoteString() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.getIdentifierQuoteString()).thenThrow(new SQLException("Error"));

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithMetaData(databaseMetaData)).doesNotThrowAnyException();

    assertThat(provider.getIdentifierQuoteString()).isEqualTo(" ");
  }

  @Test
  void shouldHandleSQLExceptionWhenGettingStoresUpperCaseIdentifiers() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.storesUpperCaseIdentifiers()).thenThrow(new SQLException("Error"));

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithMetaData(databaseMetaData)).doesNotThrowAnyException();

    // Default value should remain
    assertThat(provider.isStoresUpperCaseIdentifiers()).isTrue();
  }

  @Test
  void shouldHandleSQLExceptionWhenGettingStoresLowerCaseIdentifiers() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.storesLowerCaseIdentifiers()).thenThrow(new SQLException("Error"));

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithMetaData(databaseMetaData)).doesNotThrowAnyException();

    // Default value should remain
    assertThat(provider.isStoresLowerCaseIdentifiers()).isFalse();
  }

  @Test
  void shouldHandleSQLExceptionWhenGettingSupportsGetGeneratedKeys() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.supportsGetGeneratedKeys()).thenThrow(new SQLException("Error"));
    when(databaseMetaData.getDatabaseProductName()).thenReturn("MySQL");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithMetaData(databaseMetaData)).doesNotThrowAnyException();

    // Default value should remain
    assertThat(provider.isGetGeneratedKeysSupported()).isTrue();
  }

  @Test
  void shouldHandleSQLExceptionWhenGettingDatabaseProductName() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");
    when(databaseMetaData.supportsGetGeneratedKeys()).thenReturn(true);
    when(databaseMetaData.getDatabaseProductName()).thenThrow(new SQLException("Error"));

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    assertThatCode(() -> provider.initializeWithMetaData(databaseMetaData)).doesNotThrowAnyException();

    // Should fallback to default behavior
    assertThat(provider.isGeneratedKeysColumnNameArraySupported()).isTrue();
  }

  @Test
  void shouldLocateTableAndProcessMetaData() throws SQLException {
    DatabaseMetaData databaseMetaData = mock(DatabaseMetaData.class);
    when(databaseMetaData.getUserName()).thenReturn("testuser");

    GenericTableMetaDataProvider provider = new GenericTableMetaDataProvider(databaseMetaData);

    ResultSet tables = mock(ResultSet.class);
    when(tables.next()).thenReturn(true, false);
    when(tables.getString("TABLE_CAT")).thenReturn(null);
    when(tables.getString("TABLE_SCHEM")).thenReturn("testuser");
    when(tables.getString("TABLE_NAME")).thenReturn("test_table");

    when(databaseMetaData.getTables(null, "TESTUSER", "TEST_TABLE", null)).thenReturn(tables);

    ResultSet tableColumns = mock(ResultSet.class);
    when(tableColumns.next()).thenReturn(false);

    when(databaseMetaData.getColumns(null, "TESTUSER", "TEST_TABLE", null)).thenReturn(tableColumns);

    provider.locateTableAndProcessMetaData(databaseMetaData, null, null, "test_table");

  }

  @ParameterizedTest
  @CsvSource(value = {
      "NONE, APP, PUBLIC, DBO, APP",
      "NONE, app, PUBLIC, DBO, APP",
      "NONE, user, PUBLIC, DBO, PUBLIC",
      "NONE, user, OTHER, DBO, DBO",
      "other, user, OTHER, DBO, OTHER"
  }, nullValues = "NONE")
  void selectsColumnMetadataFromExpectedSchema(String requestedSchema, String user, String first, String second, String expected)
          throws SQLException {
    var metadata = mock(DatabaseMetaData.class);
    var tables = mock(ResultSet.class);
    var columns = mock(ResultSet.class);
    given(metadata.getUserName()).willReturn(user);
    given(metadata.getTables(null, requestedSchema, "users", null)).willReturn(tables);
    given(tables.next()).willReturn(true, true, true, false);
    given(tables.getString("TABLE_SCHEM")).willReturn(first, second, "APP");
    given(tables.getString("TABLE_NAME")).willReturn("users");
    given(metadata.getColumns(null, expected, "users", null)).willReturn(columns);
    given(columns.next()).willReturn(true, false);
    given(columns.getString("COLUMN_NAME")).willReturn("id");
    given(columns.getInt("DATA_TYPE")).willReturn(Types.BIGINT);
    var provider = new GenericTableMetaDataProvider(metadata);
    provider.initializeWithMetaData(metadata);

    provider.initializeWithTableColumnMetaData(metadata, null, requestedSchema, "users");

    assertThat(provider.getTableParameterMetaData()).extracting(TableParameterMetaData::getParameterName)
            .containsExactly("id");
    verify(tables).close();
    verify(columns).close();
  }

  @ParameterizedTest
  @CsvSource(value = { "missing, the 'missing' schema", "NONE, the default schema" }, nullValues = "NONE")
  void rejectsMetadataFromUnrelatedSchemas(String schema, String expectedMessage) throws SQLException {
    var metadata = mock(DatabaseMetaData.class);
    var tables = mock(ResultSet.class);
    given(metadata.getTables(null, schema, "users", null)).willReturn(tables);
    given(tables.next()).willReturn(true, true, false);
    given(tables.getString("TABLE_SCHEM")).willReturn("SALES", "ACCOUNTING");
    var provider = new GenericTableMetaDataProvider(metadata);
    provider.initializeWithMetaData(metadata);

    assertThatThrownBy(() -> provider.initializeWithTableColumnMetaData(metadata, null, schema, "users"))
            .isInstanceOf(DataAccessResourceFailureException.class).hasMessageContaining(expectedMessage);
    verify(tables).close();
  }

  @Test
  void reportsUnscaledOracleNumberAsNumericButPreservesScaledDecimals() throws SQLException {
    var metadata = mock(DatabaseMetaData.class);
    var tables = mock(ResultSet.class);
    var columns = mock(ResultSet.class);
    given(metadata.getTables(null, null, "users", null)).willReturn(tables);
    given(tables.next()).willReturn(true, false);
    given(tables.getString("TABLE_NAME")).willReturn("users");
    given(metadata.getColumns(null, null, "users", null)).willReturn(columns);
    given(columns.next()).willReturn(true, true, true, false);
    given(columns.getString("COLUMN_NAME")).willReturn("id", "balance", "discount");
    given(columns.getInt("DATA_TYPE")).willReturn(Types.DECIMAL);
    given(columns.getString("TYPE_NAME")).willReturn("NUMBER", "NUMBER", "DECIMAL");
    given(columns.getInt("DECIMAL_DIGITS")).willReturn(0, 2, 0);
    var provider = new GenericTableMetaDataProvider(metadata);
    provider.initializeWithMetaData(metadata);

    provider.initializeWithTableColumnMetaData(metadata, null, null, "users");

    assertThat(provider.getTableParameterMetaData()).extracting(TableParameterMetaData::getSqlType)
            .containsExactly(Types.NUMERIC, Types.DECIMAL, Types.DECIMAL);
    verify(tables).close();
    verify(columns).close();
  }

}
