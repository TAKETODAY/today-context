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

package infra.app.context.config;

import org.jspecify.annotations.Nullable;

import java.nio.charset.Charset;

import infra.app.env.PropertySourceLoader;
import infra.util.StringUtils;

/**
 * A reference expanded from the original {@link ConfigDataLocation} that can ultimately
 * be resolved to one or more {@link StandardConfigDataResource resources}.
 *
 * @author Phillip Webb
 * @author Moritz Halbritter
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class StandardConfigDataReference {

  public final ConfigDataLocation configDataLocation;

  public final String resourceLocation;

  public final PropertySourceLoader propertySourceLoader;

  public final @Nullable String directory;

  public final @Nullable String profile;

  public final @Nullable Charset encoding;

  /**
   * Create a new {@link StandardConfigDataReference} instance.
   *
   * @param configDataLocation the original location passed to the resolver
   * @param directory the directory of the resource or {@code null} if the reference is
   * to a file
   * @param root the root of the resource location
   * @param profile the profile being loaded
   * @param extension the file extension for the resource
   * @param propertySourceLoader the property source loader that should be used for this
   * reference
   * @param encoding the encoding of the resource
   */
  StandardConfigDataReference(ConfigDataLocation configDataLocation,
          @Nullable String directory, String root, @Nullable String profile,
          @Nullable String extension, PropertySourceLoader propertySourceLoader, @Nullable Charset encoding) {
    this.configDataLocation = configDataLocation;
    String profileSuffix = StringUtils.hasText(profile) ? "-" + profile : "";
    this.resourceLocation = root + profileSuffix + ((extension != null) ? "." + extension : "");
    this.directory = directory;
    this.profile = profile;
    this.propertySourceLoader = propertySourceLoader;
    this.encoding = encoding;
  }

  boolean isMandatoryDirectory() {
    return !this.configDataLocation.isOptional() && this.directory != null;
  }

  boolean isSkippable() {
    return this.configDataLocation.isOptional() || this.directory != null || this.profile != null;
  }

  @Override
  public boolean equals(@Nullable Object obj) {
    if (this == obj) {
      return true;
    }
    if ((obj == null) || (getClass() != obj.getClass())) {
      return false;
    }
    StandardConfigDataReference other = (StandardConfigDataReference) obj;
    return this.resourceLocation.equals(other.resourceLocation);
  }

  @Override
  public int hashCode() {
    return this.resourceLocation.hashCode();
  }

  @Override
  public String toString() {
    return this.resourceLocation;
  }

}
