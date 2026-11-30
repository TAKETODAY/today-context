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

package infra.http;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.util.List;

import infra.util.Assert;
import infra.util.LinkedMultiValueMap;
import infra.util.MultiValueMap;
import infra.util.ObjectUtils;
import infra.util.StringUtils;

/**
 * An {@code HttpCookie} subclass with the additional attributes allowed in
 * the "Set-Cookie" response header. To build an instance use the {@link #builder}
 * static method.
 *
 * @author Rossen Stoyanchev
 * @author Brian Clozel
 * @see <a href="https://tools.ietf.org/html/rfc6265">RFC 6265</a>
 * @since 1.0
 */
public final class ResponseCookie extends HttpCookie {

  private final Duration maxAge;

  private final @Nullable String domain;

  private final @Nullable String path;

  private final boolean secure;

  private final boolean httpOnly;

  private final boolean partitioned;

  private final @Nullable String sameSite;

  /**
   * Private constructor. See {@link #builder(String, String)}.
   */
  private ResponseCookie(String name, @Nullable String value, Duration maxAge, @Nullable String domain,
          @Nullable String path, boolean secure, boolean httpOnly, boolean partitioned, @Nullable String sameSite) {

    super(name, value);
    Assert.notNull(maxAge, "Max age is required");

    this.maxAge = maxAge;
    this.domain = domain;
    this.path = path;
    this.secure = secure;
    this.httpOnly = httpOnly;
    this.partitioned = partitioned;
    this.sameSite = sameSite;

    Rfc6265Utils.validateCookieName(name);
    Rfc6265Utils.validateCookieValue(value);
    Rfc6265Utils.validateDomain(domain);
    Rfc6265Utils.validatePath(path);
    Rfc6265Utils.validateSameSite(sameSite);
  }

  /**
   * Return the cookie "Max-Age" attribute in seconds.
   * <p>A positive value indicates when the cookie expires relative to the
   * current time. A value of 0 means the cookie should expire immediately.
   * A negative value means no "Max-Age" attribute in which case the cookie
   * is removed when the browser is closed.
   */
  public Duration getMaxAge() {
    return this.maxAge;
  }

  /**
   * Return the cookie "Domain" attribute, or {@code null} if not set.
   */
  public @Nullable String getDomain() {
    return this.domain;
  }

  /**
   * Return the cookie "Path" attribute, or {@code null} if not set.
   */
  public @Nullable String getPath() {
    return this.path;
  }

  /**
   * Return {@code true} if the cookie has the "Secure" attribute.
   */
  public boolean isSecure() {
    return this.secure;
  }

  /**
   * Return {@code true} if the cookie has the "HttpOnly" attribute.
   *
   * @see <a href="https://owasp.org/www-community/HttpOnly">https://owasp.org/www-community/HttpOnly</a>
   */
  public boolean isHttpOnly() {
    return this.httpOnly;
  }

  /**
   * Return {@code true} if the cookie has the "Partitioned" attribute.
   *
   * @see <a href="https://datatracker.ietf.org/doc/html/draft-cutler-httpbis-partitioned-cookies#section-2.1">The Partitioned attribute spec</a>
   */
  public boolean isPartitioned() {
    return this.partitioned;
  }

  /**
   * Return the cookie "SameSite" attribute, or {@code null} if not set.
   * <p>This limits the scope of the cookie such that it will only be attached to
   * same site requests if {@code "Strict"} or cross-site requests if {@code "Lax"}.
   *
   * @see <a href="https://tools.ietf.org/html/draft-ietf-httpbis-rfc6265bis#section-4.1.2.7">RFC6265 bis</a>
   */
  public @Nullable String getSameSite() {
    return this.sameSite;
  }

  /**
   * Return a builder pre-populated with values from {@code "this"} instance.
   */
  public Builder mutate() {
    return new DefaultBuilder(getName(), getValue(), false)
            .maxAge(this.maxAge)
            .domain(this.domain)
            .path(this.path)
            .secure(this.secure)
            .httpOnly(this.httpOnly)
            .partitioned(this.partitioned)
            .sameSite(this.sameSite);
  }

  @Override
  public boolean equals(@Nullable Object other) {
    return (this == other || (other instanceof ResponseCookie that &&
            getName().equalsIgnoreCase(that.getName()) &&
            ObjectUtils.nullSafeEquals(this.path, that.getPath()) &&
            ObjectUtils.nullSafeEquals(this.domain, that.getDomain())));
  }

  @Override
  public int hashCode() {
    int result = super.hashCode();
    result = 31 * result + ObjectUtils.nullSafeHashCode(this.domain);
    result = 31 * result + ObjectUtils.nullSafeHashCode(this.path);
    return result;
  }

  @Override
  public String toString() {
    StringBuilder sb = new StringBuilder();
    sb.append(getName()).append('=').append(getValue());
    if (StringUtils.hasText(getPath())) {
      sb.append("; Path=").append(getPath());
    }
    if (StringUtils.hasText(this.domain)) {
      sb.append("; Domain=").append(this.domain);
    }
    if (!this.maxAge.isNegative()) {
      sb.append("; Max-Age=").append(this.maxAge.getSeconds());
      sb.append("; Expires=");
      long millis = (this.maxAge.getSeconds() > 0 ? System.currentTimeMillis() + this.maxAge.toMillis() : 0);
      sb.append(HttpHeaders.formatDate(millis));
    }
    if (this.secure) {
      sb.append("; Secure");
    }
    if (this.httpOnly) {
      sb.append("; HttpOnly");
    }
    if (this.partitioned) {
      sb.append("; Partitioned");
    }
    if (StringUtils.hasText(this.sameSite)) {
      sb.append("; SameSite=").append(this.sameSite);
    }
    return sb.toString();
  }

  /**
   * Creates a simple response cookie with the specified name and value.
   *
   * @param name the cookie name
   * @param value the cookie value
   * @return a ResponseCookie instance built with the provided name and value
   */
  public static ResponseCookie forSimple(String name, @Nullable String value) {
    return ResponseCookie.builder(name, value).build();
  }

  /**
   * Factory method to obtain a builder for a server-defined cookie. Unlike
   * {@link #builder(String, String)} this option assumes input from a remote
   * server, which can be handled more leniently, e.g. ignoring an empty domain
   * name with double quotes.
   *
   * @param name the cookie name
   * @param value the cookie value
   * @return a builder to create the cookie with
   */
  public static Builder forClientResponse(final String name, final @Nullable String value) {
    return new DefaultBuilder(name, value, true);
  }

  /**
   * Factory method to obtain a builder that copies from {@link java.net.HttpCookie}.
   *
   * @param cookie the source cookie to copy from
   * @return a builder to create the cookie with
   */
  public static Builder builder(java.net.HttpCookie cookie) {
    return ResponseCookie.builder(cookie.getName(), cookie.getValue())
            .domain(cookie.getDomain())
            .httpOnly(cookie.isHttpOnly())
            .maxAge(cookie.getMaxAge())
            .path(cookie.getPath())
            .secure(cookie.getSecure());
  }

  /**
   * Factory method to obtain a builder for a server-defined cookie, given its
   * name only, and where the value as well as other attributes can be set
   * later via builder methods.
   *
   * @param name the cookie name
   * @return a builder to create the cookie with
   */
  public static Builder builder(final String name) {
    return new DefaultBuilder(name, null, false);
  }

  /**
   * Factory method to obtain a builder for a server-defined cookie that starts
   * with a name-value pair and may also include attributes.
   *
   * @param name the cookie name
   * @param value the cookie value
   * @return a builder to create the cookie with
   */
  public static Builder builder(final String name, final @Nullable String value) {
    return new DefaultBuilder(name, value, false);
  }

  /**
   * A builder for a server-defined HttpCookie with attributes.
   */
  public interface Builder {

    /**
     * Set the cookie value.
     */
    Builder value(@Nullable String value);

    /**
     * Set the cookie "Max-Age" attribute.
     *
     * <p>A positive value indicates when the cookie should expire relative
     * to the current time. A value of 0 means the cookie should expire
     * immediately. A negative value results in no "Max-Age" attribute in
     * which case the cookie is removed when the browser is closed.
     */
    Builder maxAge(Duration maxAge);

    /**
     * Variant of {@link #maxAge(Duration)} accepting a value in seconds.
     */
    Builder maxAge(long maxAgeSeconds);

    /**
     * Set the cookie "Path" attribute.
     */
    Builder path(@Nullable String path);

    /**
     * Set the cookie "Domain" attribute.
     */
    Builder domain(@Nullable String domain);

    /**
     * Add the "Secure" attribute to the cookie.
     */
    Builder secure(boolean secure);

    /**
     * Add the "HttpOnly" attribute to the cookie.
     *
     * @see <a href="https://owasp.org/www-community/HttpOnly">https://owasp.org/www-community/HttpOnly</a>
     */
    Builder httpOnly(boolean httpOnly);

    /**
     * Add the "Partitioned" attribute to the cookie.
     *
     * @see <a href="https://datatracker.ietf.org/doc/html/draft-cutler-httpbis-partitioned-cookies#section-2.1">The Partitioned attribute spec</a>
     */
    Builder partitioned(boolean partitioned);

    /**
     * Add the "SameSite" attribute to the cookie.
     * <p>This limits the scope of the cookie such that it will only be
     * attached to same site requests if {@code "Strict"} or cross-site
     * requests if {@code "Lax"}.
     *
     * @see <a href="https://tools.ietf.org/html/draft-ietf-httpbis-rfc6265bis#section-4.1.2.7">RFC6265 bis</a>
     */
    Builder sameSite(@Nullable String sameSite);

    /**
     * Create the HttpCookie.
     */
    ResponseCookie build();
  }

  /**
   * Contract to parse {@code "Set-Cookie"} headers.
   *
   * @since 1.0
   */
  public interface Parser {

    /**
     * Parse the given header.
     */
    List<ResponseCookie> parse(String header);

    /**
     * Convenience method to parse a list of headers into a {@link MultiValueMap}.
     */
    default MultiValueMap<String, ResponseCookie> parse(List<String> headers) {
      MultiValueMap<String, ResponseCookie> result = new LinkedMultiValueMap<>();
      for (String header : headers) {
        for (ResponseCookie cookie : parse(header)) {
          result.add(cookie.getName(), cookie);
        }
      }
      return result;
    }
  }

  private static final class Rfc6265Utils {

    private static final String SEPARATOR_CHARS = new String(new char[] {
            '(', ')', '<', '>', '@', ',', ';', ':', '\\', '"', '/', '[', ']', '?', '=', '{', '}', ' '
    });

    private static final String DOMAIN_CHARS =
            "0123456789abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ.-";

    private Rfc6265Utils() {
    }

    public static void validateCookieName(String name) {
      for (int i = 0; i < name.length(); i++) {
        char c = name.charAt(i);
        // CTL = <US-ASCII control chars (octets 0 - 31) and DEL (127)>
        if (c <= 0x1F || c == 0x7F) {
          throw new IllegalArgumentException(
                  name + ": RFC2616 token cannot have control chars");
        }
        if (SEPARATOR_CHARS.indexOf(c) >= 0) {
          throw new IllegalArgumentException(
                  name + ": RFC2616 token cannot have separator chars such as '" + c + "'");
        }
        if (c >= 0x80) {
          throw new IllegalArgumentException(
                  name + ": RFC2616 token can only have US-ASCII: 0x" + Integer.toHexString(c));
        }
      }
    }

    public static void validateCookieValue(@Nullable String value) {
      if (value == null) {
        return;
      }
      int start = 0;
      int end = value.length();
      if (end > 1 && value.charAt(0) == '"' && value.charAt(end - 1) == '"') {
        start = 1;
        end--;
      }
      for (int i = start; i < end; i++) {
        char c = value.charAt(i);
        if (c < 0x21 || c == 0x22 || c == 0x2c || c == 0x3b || c == 0x5c || c == 0x7f) {
          throw new IllegalArgumentException(
                  "RFC2616 cookie value cannot have '" + c + "'");
        }
        if (c >= 0x80) {
          throw new IllegalArgumentException(
                  "RFC2616 cookie value can only have US-ASCII chars: 0x" + Integer.toHexString(c));
        }
      }
    }

    public static void validateDomain(@Nullable String domain) {
      if (StringUtils.isEmpty(domain)) {
        return;
      }
      int char1 = domain.charAt(0);
      int length = domain.length();
      int charN = domain.charAt(length - 1);
      if (char1 == '-' || charN == '.' || charN == '-') {
        throw new IllegalArgumentException("Invalid first/last char in cookie domain: " + domain);
      }
      for (int i = 0, c = -1; i < length; i++) {
        int p = c;
        c = domain.charAt(i);
        if (DOMAIN_CHARS.indexOf(c) == -1 || (p == '.' && (c == '.' || c == '-')) || (p == '-' && c == '.')) {
          throw new IllegalArgumentException(domain + ": invalid cookie domain char '" + c + "'");
        }
      }
    }

    public static void validatePath(@Nullable String path) {
      if (path == null) {
        return;
      }
      for (int i = 0; i < path.length(); i++) {
        char c = path.charAt(i);
        if (c < 0x20 || c > 0x7E || c == ';') {
          throw new IllegalArgumentException("%s: Invalid cookie path char '%s'".formatted(path, c));
        }
      }
    }

    public static void validateSameSite(@Nullable String sameSite) {
      if (sameSite == null) {
        return;
      }
      for (int i = 0; i < sameSite.length(); i++) {
        char c = sameSite.charAt(i);
        if (c < 0x20 || c > 0x7E || c == ';') {
          throw new IllegalArgumentException(sameSite + ": Invalid cookie SameSite char '" + c + "'");
        }
      }
    }
  }

  /**
   * Default implementation of {@link Builder}.
   */
  private static class DefaultBuilder implements Builder {

    private final String name;

    private @Nullable String value;

    private final boolean lenient;

    private Duration maxAge = Duration.ofSeconds(-1);

    private @Nullable String domain;

    private @Nullable String path;

    private boolean secure;

    private boolean httpOnly;

    private boolean partitioned;

    private @Nullable String sameSite;

    public DefaultBuilder(String name, @Nullable String value, boolean lenient) {
      this.name = name;
      this.value = value;
      this.lenient = lenient;
    }

    @Override
    public Builder value(@Nullable String value) {
      this.value = value;
      return this;
    }

    @Override
    public Builder maxAge(Duration maxAge) {
      this.maxAge = maxAge;
      return this;
    }

    @Override
    public Builder maxAge(long maxAgeSeconds) {
      this.maxAge = (maxAgeSeconds >= 0 ? Duration.ofSeconds(maxAgeSeconds) : Duration.ofSeconds(-1));
      return this;
    }

    @Override
    public Builder domain(@Nullable String domain) {
      this.domain = initDomain(domain);
      return this;
    }

    private @Nullable String initDomain(@Nullable String domain) {
      if (lenient && StringUtils.isNotEmpty(domain)) {
        String str = domain.trim();
        if (str.startsWith("\"") && str.endsWith("\"")) {
          if (str.substring(1, str.length() - 1).trim().isEmpty()) {
            return null;
          }
        }
      }
      return domain;
    }

    @Override
    public Builder path(@Nullable String path) {
      this.path = path;
      return this;
    }

    @Override
    public Builder secure(boolean secure) {
      this.secure = secure;
      return this;
    }

    @Override
    public Builder httpOnly(boolean httpOnly) {
      this.httpOnly = httpOnly;
      return this;
    }

    @Override
    public Builder partitioned(boolean partitioned) {
      this.partitioned = partitioned;
      return this;
    }

    @Override
    public Builder sameSite(@Nullable String sameSite) {
      this.sameSite = sameSite;
      return this;
    }

    @Override
    public ResponseCookie build() {
      return new ResponseCookie(this.name, this.value, this.maxAge,
              this.domain, this.path, this.secure, this.httpOnly, this.partitioned, this.sameSite);
    }
  }

}
