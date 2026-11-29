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

package infra.web.mock.api;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.ObjectInputStream;
import java.io.Serial;
import java.io.Serializable;
import java.util.Collections;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.regex.Pattern;

import infra.util.LinkedCaseInsensitiveMap;

/**
 * Mutable cookie data used by mock HTTP requests and responses.
 * Cookie names are case-sensitive; attribute names are case-insensitive.
 *
 * @see <a href="https://www.rfc-editor.org/rfc/rfc6265">RFC 6265</a>
 */
public class Cookie implements Cloneable, Serializable {

  @Serial
  private static final long serialVersionUID = -5433071011125749022L;

  // HTTP token syntax (RFC 9110, section 5.6.2).
  private static final Pattern TOKEN = Pattern.compile("[A-Za-z0-9!#$%&'*+.^_`|~-]+");

  private static final String DOMAIN = "domain";
  private static final String PATH = "path";
  private static final String MAX_AGE = "max-age";
  private static final String SECURE = "secure";
  private static final String HTTP_ONLY = "httponly";

  private final String name;

  private @Nullable String value;

  private Map<String, String> attributes = new LinkedCaseInsensitiveMap<>(4, Locale.ROOT);

  /**
   * Create a cookie with an HTTP token as its name and an optional value.
   *
   * @throws IllegalArgumentException if the name is not an HTTP token
   */
  public Cookie(String name, @Nullable String value) {
    validateToken(name, "Cookie name");
    this.name = name;
    this.value = value;
  }

  /** Return the name assigned when the cookie was created. */
  public String getName() {
    return this.name;
  }

  /** Return the cookie value, which may be absent. */
  public @Nullable String getValue() {
    return this.value;
  }

  /** Replace the value, or clear it with {@code null}. */
  public void setValue(@Nullable String value) {
    this.value = value;
  }

  /** Return the configured domain, if any. */
  public @Nullable String getDomain() {
    return getAttribute(DOMAIN);
  }

  /** Store a domain in lowercase, or clear it with {@code null}. */
  public void setDomain(@Nullable String domain) {
    updateAttribute(DOMAIN, domain != null ? domain.toLowerCase(Locale.ROOT) : null);
  }

  /** Return the configured path, if any. */
  public @Nullable String getPath() {
    return getAttribute(PATH);
  }

  /** Set the path, or clear it with {@code null}. */
  public void setPath(@Nullable String path) {
    updateAttribute(PATH, path);
  }

  /** Return the lifetime in seconds, or {@code -1} for a session cookie. */
  public int getMaxAge() {
    String seconds = getAttribute(MAX_AGE);
    return seconds != null ? Integer.parseInt(seconds) : -1;
  }

  /** Set the lifetime in seconds; a negative value clears the limit. */
  public void setMaxAge(int seconds) {
    updateAttribute(MAX_AGE, seconds >= 0 ? Integer.toString(seconds) : null);
  }

  /** Return whether the cookie has the {@code Secure} flag. */
  public boolean getSecure() {
    return Boolean.parseBoolean(getAttribute(SECURE));
  }

  /** Set the {@code Secure} flag. */
  public void setSecure(boolean secure) {
    updateAttribute(SECURE, Boolean.toString(secure));
  }

  /** Return whether the cookie has the {@code HttpOnly} flag. */
  public boolean isHttpOnly() {
    return Boolean.parseBoolean(getAttribute(HTTP_ONLY));
  }

  /** Set the {@code HttpOnly} flag. */
  public void setHttpOnly(boolean httpOnly) {
    updateAttribute(HTTP_ONLY, Boolean.toString(httpOnly));
  }

  /**
   * Set an attribute by name, or remove it with {@code null}.
   * {@code Max-Age} values are interpreted as integer seconds.
   *
   * @throws IllegalArgumentException if the attribute name is not an HTTP token
   * @throws NumberFormatException if a supplied lifetime is not an integer
   */
  public void setAttribute(String name, @Nullable String value) {
    validateToken(name, "Cookie attribute name");
    String key = name.toLowerCase(Locale.ROOT);
    if (MAX_AGE.equals(key) && value != null) {
      setMaxAge(Integer.parseInt(value));
    }
    else {
      updateAttribute(key, value);
    }
  }

  /** Look up an attribute by name regardless of case. */
  public @Nullable String getAttribute(String name) {
    return this.attributes.get(name);
  }

  /** Return a read-only view of the attributes with lowercase keys. */
  public Map<String, String> getAttributes() {
    return Collections.unmodifiableMap(this.attributes);
  }

  /** Return a copy whose attributes can be changed independently. */
  @Override
  public Object clone() {
    try {
      Cookie copy = (Cookie) super.clone();
      copy.attributes = copyAttributes(this.attributes);
      return copy;
    }
    catch (CloneNotSupportedException ex) {
      throw new AssertionError(ex);
    }
  }

  @Override
  public boolean equals(@Nullable Object other) {
    return this == other || (other instanceof Cookie cookie &&
            this.name.equals(cookie.name) && Objects.equals(this.value, cookie.value) &&
            this.attributes.equals(cookie.attributes));
  }

  @Override
  public int hashCode() {
    return Objects.hash(this.name, this.value, this.attributes);
  }

  @Override
  public String toString() {
    return "Cookie[" + this.name + "=" + this.value + ", attributes=" + this.attributes + "]";
  }

  private void updateAttribute(String key, @Nullable String value) {
    if (value != null) {
      this.attributes.put(key, value);
    }
    else {
      this.attributes.remove(key);
    }
  }

  private static void validateToken(@Nullable String name, String description) {
    if (name == null || !TOKEN.matcher(name).matches()) {
      throw new IllegalArgumentException(description + " must be an HTTP token: " + name);
    }
  }

  @Serial
  private void readObject(ObjectInputStream input) throws IOException, ClassNotFoundException {
    input.defaultReadObject();
    // Older cookies may have a null map or attributes with mixed-case keys.
    this.attributes = copyAttributes(this.attributes);
  }

  private static Map<String, String> copyAttributes(@Nullable Map<String, String> source) {
    var copy = new LinkedCaseInsensitiveMap<String>(source != null ? source.size() : 4, Locale.ROOT);
    if (source != null) {
      source.forEach((name, value) -> copy.put(name.toLowerCase(Locale.ROOT), value));
    }
    return copy;
  }

}
