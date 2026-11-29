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

package infra.http.client;

import org.jspecify.annotations.Nullable;

import java.time.Duration;

import infra.core.ssl.SslBundle;

/**
 * Settings that can be applied when creating an imperative or reactive HTTP client.
 *
 * @param cookieHandling the cookie handling strategy to use or null to use the underlying
 * library's default
 * @param redirects the follow redirect strategy to use or null to redirect whenever the
 * underlying library allows it
 * @param connectTimeout the connect timeout
 * @param readTimeout the read timeout
 * @param sslBundle the SSL bundle providing SSL configuration
 * @param inetAddressFilter the optional filter restricting allowed remote addresses
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public record HttpClientSettings(@Nullable HttpCookieHandling cookieHandling, @Nullable HttpRedirects redirects,
        @Nullable Duration connectTimeout, @Nullable Duration readTimeout, @Nullable SslBundle sslBundle,
        @Nullable InetAddressFilter inetAddressFilter) {

  private static final HttpClientSettings defaults = new HttpClientSettings(
          null, null, null, null, null, null);

  /**
   * Create settings without an address filter.
   *
   * @param cookieHandling the cookie handling strategy
   * @param redirects the redirect strategy
   * @param connectTimeout the connect timeout
   * @param readTimeout the read timeout
   * @param sslBundle the SSL bundle
   */
  public HttpClientSettings(@Nullable HttpCookieHandling cookieHandling, @Nullable HttpRedirects redirects,
          @Nullable Duration connectTimeout, @Nullable Duration readTimeout, @Nullable SslBundle sslBundle) {
    this(cookieHandling, redirects, connectTimeout, readTimeout, sslBundle, null);
  }

  /**
   * Return a new {@link HttpClientSettings} instance with an updated connect timeout
   * setting.
   *
   * @param connectTimeout the new connect timeout setting
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings withConnectTimeout(@Nullable Duration connectTimeout) {
    return new HttpClientSettings(cookieHandling, this.redirects, connectTimeout, this.readTimeout, this.sslBundle,
            this.inetAddressFilter);
  }

  /**
   * Return a new {@link HttpClientSettings} instance with an updated read timeout
   * setting.
   *
   * @param readTimeout the new read timeout setting
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings withReadTimeout(@Nullable Duration readTimeout) {
    return new HttpClientSettings(cookieHandling, this.redirects, this.connectTimeout, readTimeout, this.sslBundle,
            this.inetAddressFilter);
  }

  /**
   * Return a new {@link HttpClientSettings} instance with an updated connect and read
   * timeout setting.
   *
   * @param connectTimeout the new connect timeout setting
   * @param readTimeout the new read timeout setting
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings withTimeouts(@Nullable Duration connectTimeout, @Nullable Duration readTimeout) {
    return new HttpClientSettings(cookieHandling, this.redirects, connectTimeout, readTimeout, this.sslBundle,
            this.inetAddressFilter);
  }

  /**
   * Return a new {@link HttpClientSettings} instance with an updated SSL bundle
   * setting.
   *
   * @param sslBundle the new SSL bundle setting
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings withSslBundle(@Nullable SslBundle sslBundle) {
    return new HttpClientSettings(cookieHandling, this.redirects, this.connectTimeout, this.readTimeout, sslBundle,
            this.inetAddressFilter);
  }

  /**
   * Return a new {@link HttpClientSettings} instance with an updated redirect setting.
   *
   * @param redirects the new redirects setting
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings withRedirects(@Nullable HttpRedirects redirects) {
    return new HttpClientSettings(cookieHandling, redirects, this.connectTimeout, this.readTimeout, this.sslBundle,
            this.inetAddressFilter);
  }

  /**
   * Return a new {@link HttpClientSettings} instance with an updated cookie handling
   * setting.
   *
   * @param cookieHandling the new cookie handling setting
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings withCookieHandling(@Nullable HttpCookieHandling cookieHandling) {
    return new HttpClientSettings(cookieHandling, this.redirects, this.connectTimeout, this.readTimeout,
            this.sslBundle, this.inetAddressFilter);
  }

  /**
   * Return a new {@link HttpClientSettings} instance with an updated address filter.
   *
   * @param inetAddressFilter the filter to use or {@code null} for no filtering
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings withInetAddressFilter(@Nullable InetAddressFilter inetAddressFilter) {
    return new HttpClientSettings(this.cookieHandling, this.redirects, this.connectTimeout, this.readTimeout,
            this.sslBundle, inetAddressFilter);
  }

  /**
   * Return a new {@link HttpClientSettings} instance using values from this instance
   * when they are present, or otherwise using values from {@code other}.
   *
   * @param other the settings to be used to obtain values not present in this instance
   * @return a new {@link HttpClientSettings} instance
   */
  public HttpClientSettings orElse(@Nullable HttpClientSettings other) {
    if (other == null) {
      return this;
    }
    HttpCookieHandling cookieHandling = cookieHandling() != null ? cookieHandling() : other.cookieHandling();
    HttpRedirects redirects = redirects() != null ? redirects() : other.redirects();
    Duration connectTimeout = connectTimeout() != null ? connectTimeout() : other.connectTimeout();
    Duration readTimeout = readTimeout() != null ? readTimeout() : other.readTimeout();
    SslBundle sslBundle = sslBundle() != null ? sslBundle() : other.sslBundle();
    InetAddressFilter filter = this.inetAddressFilter != null ? this.inetAddressFilter : other.inetAddressFilter();
    return new HttpClientSettings(cookieHandling, redirects, connectTimeout, readTimeout, sslBundle, filter);
  }

  /**
   * Return a new {@link HttpClientSettings} using defaults for all settings other than
   * the provided SSL bundle.
   *
   * @param sslBundle the SSL bundle setting
   * @return a new {@link HttpClientSettings} instance
   */
  public static HttpClientSettings ofSslBundle(@Nullable SslBundle sslBundle) {
    return defaults().withSslBundle(sslBundle);
  }

  /**
   * Use defaults settings, which can differ depending on the implementation.
   *
   * @return default settings
   */
  public static HttpClientSettings defaults() {
    return defaults;
  }

}
