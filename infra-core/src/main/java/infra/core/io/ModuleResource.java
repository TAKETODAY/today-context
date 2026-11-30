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

package infra.core.io;

import org.jspecify.annotations.Nullable;

import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;

import infra.util.Assert;
import infra.util.StringUtils;

/**
 * {@link Resource} implementation for {@link java.lang.Module} resolution,
 * performing {@link #getInputStream()} access via {@link Module#getResourceAsStream}.
 *
 * <p>Alternatively, consider accessing resources in a module path layout via
 * {@link ClassPathResource} for exported resources, or specifically relative to
 * a {@code Class} via {@link ClassPathResource#ClassPathResource(String, Class)}
 * for local resolution within the containing module of that specific class.
 * In common scenarios, module resources will simply be transparently visible as
 * classpath resources and therefore do not need any special treatment at all.
 *
 * @author Juergen Hoeller
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see Module#getResourceAsStream
 * @see ClassPathResource
 * @since 1.0
 */
public class ModuleResource extends AbstractResource {

  private final Module module;

  private final String path;

  /**
   * Create a new {@code ModuleResource} for the given {@link Module}
   * and the given resource path.
   *
   * @param module the runtime module to search within
   * @param path the resource path within the module
   */
  public ModuleResource(Module module, String path) {
    Assert.notNull(module, "Module is required");
    Assert.notNull(path, "Path is required");
    this.module = module;
    this.path = path;
  }

  /**
   * Return the {@link Module} for this resource.
   */
  public final Module getModule() {
    return this.module;
  }

  /**
   * Return the path for this resource.
   */
  public final String getPath() {
    return this.path;
  }

  @Override
  public InputStream getInputStream() throws IOException {
    InputStream is = this.module.getResourceAsStream(this.path);
    if (is == null) {
      throw new FileNotFoundException(this + " cannot be opened because it does not exist");
    }
    return is;
  }

  @Override
  public Resource createRelative(String relativePath) {
    String pathToUse = StringUtils.applyRelativePath(this.path, relativePath);
    return new ModuleResource(this.module, pathToUse);
  }

  @Override
  @Nullable
  public String getName() {
    return StringUtils.getFilename(this.path);
  }

  @Override
  public String toString() {
    return "module resource [" + this.path + "]" +
            (this.module.isNamed() ? " from module [" + this.module.getName() + "]" : "");
  }

  @Override
  public boolean equals(@Nullable Object obj) {
    return (this == obj || (obj instanceof ModuleResource that &&
            this.module.equals(that.module) && this.path.equals(that.path)));
  }

  @Override
  public int hashCode() {
    return this.module.hashCode() * 31 + this.path.hashCode();
  }

}
