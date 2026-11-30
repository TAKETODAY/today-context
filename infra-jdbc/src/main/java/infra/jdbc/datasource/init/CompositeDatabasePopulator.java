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

import java.sql.Connection;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;

import infra.util.Assert;

/**
 * Composite {@link DatabasePopulator} that delegates to a list of given
 * {@code DatabasePopulator} implementations, executing all scripts.
 *
 * @author Dave Syer
 * @author Juergen Hoeller
 * @author Sam Brannen
 * @author Kazuki Shimizu
 * @since 1.0
 */
public class CompositeDatabasePopulator implements DatabasePopulator {

  private final List<DatabasePopulator> populators = new ArrayList<>(4);

  /**
   * Create an empty {@code CompositeDatabasePopulator}.
   *
   * @see #setPopulators
   * @see #addPopulators
   */
  public CompositeDatabasePopulator() {
  }

  /**
   * Create a {@code CompositeDatabasePopulator} with the given populators.
   *
   * @param populators one or more populators to delegate to
   */
  public CompositeDatabasePopulator(Collection<DatabasePopulator> populators) {
    Assert.notNull(populators, "DatabasePopulators is required");
    this.populators.addAll(populators);
  }

  /**
   * Create a {@code CompositeDatabasePopulator} with the given populators.
   *
   * @param populators one or more populators to delegate to
   */
  public CompositeDatabasePopulator(DatabasePopulator... populators) {
    Assert.notNull(populators, "DatabasePopulators is required");
    this.populators.addAll(Arrays.asList(populators));
  }

  /**
   * Specify one or more populators to delegate to.
   */
  public void setPopulators(DatabasePopulator... populators) {
    Assert.notNull(populators, "DatabasePopulators is required");
    this.populators.clear();
    this.populators.addAll(Arrays.asList(populators));
  }

  /**
   * Add one or more populators to the list of delegates.
   */
  public void addPopulators(DatabasePopulator... populators) {
    Assert.notNull(populators, "DatabasePopulators is required");
    this.populators.addAll(Arrays.asList(populators));
  }

  @Override
  public void populate(Connection connection) throws SQLException, ScriptException {
    Assert.notNull(connection, "Connection is required");
    for (DatabasePopulator populator : this.populators) {
      populator.populate(connection);
    }
  }

}
