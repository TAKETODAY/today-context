/*
 * Copyright 2012-present the original author or authors.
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

package infra.jdbc.metadata;

import org.jspecify.annotations.Nullable;

import javax.sql.DataSource;

/**
 * A {@link DataSourcePoolMetadataProvider} implementation that returns the first
 * {@link DataSourcePoolMetadata} that is found by one of its delegate.
 *
 * @author Stephane Nicoll
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class CompositeDataSourcePoolMetadataProvider implements DataSourcePoolMetadataProvider {

  private final @Nullable Iterable<DataSourcePoolMetadataProvider> providers;

  /**
   * Create a {@link CompositeDataSourcePoolMetadataProvider} instance with an initial
   * collection of delegates to use.
   *
   * @param providers the data source pool metadata providers
   */
  public CompositeDataSourcePoolMetadataProvider(@Nullable Iterable<DataSourcePoolMetadataProvider> providers) {
    this.providers = providers;
  }

  @Override
  public @Nullable DataSourcePoolMetadata getDataSourcePoolMetadata(DataSource dataSource) {
    if (providers != null) {
      for (DataSourcePoolMetadataProvider provider : providers) {
        DataSourcePoolMetadata metadata = provider.getDataSourcePoolMetadata(dataSource);
        if (metadata != null) {
          return metadata;
        }
      }
    }
    return null;
  }

}
