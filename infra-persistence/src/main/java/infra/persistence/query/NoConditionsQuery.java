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

package infra.persistence.query;

import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.util.List;

import infra.persistence.DebugDescriptive;
import infra.persistence.EntityMetadata;
import infra.persistence.sql.OrderSpec;
import infra.persistence.sql.Restriction;
import infra.persistence.sql.SimpleSelect;

/**
 * resolving {@link OrderSpec} from entity
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public final class NoConditionsQuery extends SimpleSelectQueryStatement implements QueryCondition, DebugDescriptive {

  public static final NoConditionsQuery instance = new NoConditionsQuery();

  @Override
  protected void renderInternal(EntityMetadata metadata, SimpleSelect select) {
    select.orderBy(resolveOrderByClause(metadata));
  }

  @Override
  public int setParameter(EntityMetadata metadata, PreparedStatement statement, int parameterIndex) throws SQLException {
    return parameterIndex;
  }

  @Override
  public String getDescription() {
    return "Query entities without conditions";
  }

  @Override
  public void collectRestrictions(EntityMetadata metadata, List<Restriction> restrictions) {
    // noop
  }

}
