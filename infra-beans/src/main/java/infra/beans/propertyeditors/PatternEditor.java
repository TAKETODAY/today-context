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

package infra.beans.propertyeditors;

import org.jspecify.annotations.Nullable;

import java.beans.PropertyEditorSupport;
import java.util.regex.Pattern;

/**
 * Editor for {@code java.util.regex.Pattern}, to directly populate a Pattern property.
 * Expects the same syntax as Pattern's {@code compile} method.
 *
 * @author Juergen Hoeller
 * @see Pattern
 * @see Pattern#compile(String)
 * @since 1.0
 */
public class PatternEditor extends PropertyEditorSupport {

  private final int flags;

  /**
   * Create a new PatternEditor with default settings.
   */
  public PatternEditor() {
    this.flags = 0;
  }

  /**
   * Create a new PatternEditor with the given settings.
   *
   * @param flags the {@code java.util.regex.Pattern} flags to apply
   * @see Pattern#compile(String, int)
   * @see Pattern#CASE_INSENSITIVE
   * @see Pattern#MULTILINE
   * @see Pattern#DOTALL
   * @see Pattern#UNICODE_CASE
   * @see Pattern#CANON_EQ
   */
  public PatternEditor(int flags) {
    this.flags = flags;
  }

  @Override
  public void setAsText(@Nullable String text) {
    setValue(text != null ? Pattern.compile(text, this.flags) : null);
  }

  @Override
  public String getAsText() {
    Pattern value = (Pattern) getValue();
    return (value != null ? value.pattern() : "");
  }

}
