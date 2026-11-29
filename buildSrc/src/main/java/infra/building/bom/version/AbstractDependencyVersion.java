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

package infra.building.bom.version;

import org.apache.maven.artifact.versioning.ComparableVersion;

/**
 * Base class for {@link DependencyVersion} implementations.
 *
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
abstract class AbstractDependencyVersion implements DependencyVersion {

  private final String version;

  private transient ComparableVersion comparableVersion;

  protected AbstractDependencyVersion(ComparableVersion comparableVersion) {
    this.version = comparableVersion.toString();
    this.comparableVersion = comparableVersion;
  }

  private ComparableVersion comparableVersion() {
    if (this.comparableVersion == null) {
      this.comparableVersion = new ComparableVersion(this.version);
    }
    return this.comparableVersion;
  }

  @Override
  public int compareTo(DependencyVersion other) {
    ComparableVersion otherComparable = (other instanceof AbstractDependencyVersion otherVersion)
            ? otherVersion.comparableVersion : new ComparableVersion(other.toString());
    return comparableVersion().compareTo(otherComparable);
  }

  @Override
  public boolean equals(Object obj) {
    if (this == obj) {
      return true;
    }
    if (obj == null) {
      return false;
    }
    if (getClass() != obj.getClass()) {
      return false;
    }
    AbstractDependencyVersion other = (AbstractDependencyVersion) obj;
    return comparableVersion().equals(other.comparableVersion());
  }

  @Override
  public int hashCode() {
    return comparableVersion().hashCode();
  }

  @Override
  public String toString() {
    return this.version;
  }

}
