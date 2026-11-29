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

package infra.core.io;

import org.jspecify.annotations.Nullable;

/**
 * Strategy interface registered in {@code infra.strategies} and used by
 * {@link ApplicationResourceLoader} to determine the file path of loaded resource
 * when it can also be represented as a {@link FileSystemResource}.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public interface FilePathResolver {

  /**
   * Return the {@code path} of the given resource if it can also be represented as
   * a {@link FileSystemResource}.
   *
   * @param location the location used to create the resource
   * @param resource the resource to check
   * @return the file path of the resource or {@code null} if it is not possible to
   * represent the resource as a {@link FileSystemResource}.
   */
  @Nullable
  String resolveFilePath(String location, Resource resource);

}
