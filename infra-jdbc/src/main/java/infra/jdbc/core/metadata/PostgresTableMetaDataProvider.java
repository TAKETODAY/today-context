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

package infra.jdbc.core.metadata;

import org.jspecify.annotations.Nullable;

import java.sql.DatabaseMetaData;
import java.sql.SQLException;

/**
 * The PostgreSQL specific implementation of {@link TableMetaDataProvider}.
 * Supports a feature for retrieving generated keys without the JDBC 3.0
 * {@code getGeneratedKeys} support. Also, it processes PostgreSQL-returned
 * catalog and schema names from {@code DatabaseMetaData} in the given case.
 *
 * @author Thomas Risberg
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public class PostgresTableMetaDataProvider extends GenericTableMetaDataProvider {

  public PostgresTableMetaDataProvider(DatabaseMetaData databaseMetaData) throws SQLException {
    super(databaseMetaData);
  }

  @Nullable
  @Override
  public String metaDataCatalogNameToUse(@Nullable String catalogName) {
    return catalogName;
  }

  @Nullable
  @Override
  public String metaDataSchemaNameToUse(@Nullable String schemaName) {
    return schemaName != null ? schemaName : getDefaultSchema();
  }

  @Override
  public boolean isGetGeneratedKeysSimulated() {
    return true;
  }

  @Override
  public String getSimpleQueryForGetGeneratedKey(String tableName, String keyColumnName) {
    return "RETURNING " + keyColumnName;
  }

}
