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

package infra.web.config;

import org.jspecify.annotations.Nullable;

import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

import infra.context.properties.ConfigurationProperties;
import infra.context.properties.NestedConfigurationProperty;
import infra.format.annotation.DurationUnit;
import infra.http.CacheControl;
import infra.util.PropertyMapper;

/**
 * {@link ConfigurationProperties Configuration properties} for general web concerns.
 *
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@ConfigurationProperties("web")
public class WebProperties {

  /**
   * Locale to use. By default, this locale is overridden by the "Accept-Language"
   * header.
   */
  public @Nullable Locale locale;

  /**
   * Define how the locale should be resolved.
   */
  public LocaleResolver localeResolver = LocaleResolver.ACCEPT_HEADER;

  public final Resources resources = new Resources();

  @NestedConfigurationProperty
  public final ErrorProperties error = new ErrorProperties();

  /**
   * Forwarded request header properties shared by framework and web server support.
   */
  public final ForwardedHeaders forwardedHeaders = new ForwardedHeaders();

  /**
   * Configuration for forwarded request headers.
   */
  public static class ForwardedHeaders {

    /**
     * Strategy for processing forwarded headers. If unspecified, the web server
     * deduces its default from the cloud platform.
     */
    public @Nullable ForwardedHeaderStrategy strategy;

    /**
     * Naming of forwarded headers.
     */
    public Naming naming = Naming.X_FORWARDED;

    /**
     * Whether to use the forwarded prefix header. Disabled by default.
     */
    public boolean usePrefix;

    /**
     * Naming for forwarded headers.
     */
    public enum Naming {

      /**
       * Named using the de facto 'X-Forwarded-*' standard.
       */
      X_FORWARDED,

      /**
       * Named using the RFC-7239 standard.
       */
      RFC_7239

    }

  }

  public enum LocaleResolver {

    /**
     * Always use the configured locale.
     */
    FIXED,

    /**
     * Use the "Accept-Language" header or the configured locale if the header is not
     * set.
     */
    ACCEPT_HEADER

  }

  public static class Resources {

    private static final String[] CLASSPATH_RESOURCE_LOCATIONS = {
            "classpath:/META-INF/resources/", "classpath:/resources/", "classpath:/static/", "classpath:/public/"
    };

    /**
     * Locations of static resources. Defaults to classpath:[/META-INF/resources/,
     * /resources/, /static/, /public/].
     */
    public String[] staticLocations = CLASSPATH_RESOURCE_LOCATIONS;

    /**
     * Path pattern used for static resources.
     */
    public String staticPathPattern = "/**";

    /**
     * Path pattern used for WebJar assets.
     */
    public String webjarsPathPattern = "/webjars/**";

    /**
     * Whether to enable default resource handling.
     */
    public boolean addDefaultMappings = true;

    public final Chain chain = new Chain();

    public final Cache cache = new Cache();

    public void setStaticLocations(String[] staticLocations) {
      this.staticLocations = appendSlashIfNecessary(staticLocations);
    }

    private String[] appendSlashIfNecessary(String[] staticLocations) {
      String[] normalized = new String[staticLocations.length];
      for (int i = 0; i < staticLocations.length; i++) {
        String location = staticLocations[i];
        normalized[i] = location.endsWith("/") ? location : location + "/";
      }
      return normalized;
    }

    /**
     * Configuration for the Framework Resource Handling chain.
     */
    public static class Chain {

      /**
       * Whether to enable the Infra Resource Handling chain. By default, disabled
       * unless at least one strategy has been enabled.
       */
      private @Nullable Boolean enabled;

      /**
       * Whether to enable caching in the Resource chain.
       */
      public boolean cache = true;

      /**
       * Whether to enable resolution of already compressed resources (gzip,
       * brotli). Checks for a resource name with the '.gz' or '.br' file
       * extensions.
       */
      public boolean compressed = false;

      public final Strategy strategy = new Strategy();

      /**
       * Return whether the resource chain is enabled. Return {@code null} if no
       * specific settings are present.
       *
       * @return whether the resource chain is enabled or {@code null} if no
       * specified settings are present.
       */
      public @Nullable Boolean getEnabled() {
        return getEnabled(strategy.fixed.enabled, strategy.content.enabled, enabled);
      }

      public void setEnabled(boolean enabled) {
        this.enabled = enabled;
      }

      static @Nullable Boolean getEnabled(boolean fixedEnabled, boolean contentEnabled, @Nullable Boolean chainEnabled) {
        return (fixedEnabled || contentEnabled) ? Boolean.TRUE : chainEnabled;
      }

      /**
       * Strategies for extracting and embedding a resource version in its URL path.
       */
      public static class Strategy {

        public final Fixed fixed = new Fixed();

        public final Content content = new Content();

        /**
         * Version Strategy based on content hashing.
         */
        public static class Content {

          /**
           * Whether to enable the content Version Strategy.
           */
          public boolean enabled;

          /**
           * Comma-separated list of patterns to apply to the content Version
           * Strategy.
           */
          public String[] paths = new String[] { "/**" };

        }

        /**
         * Version Strategy based on a fixed version string.
         */
        public static class Fixed {

          /**
           * Whether to enable the fixed Version Strategy.
           */
          public boolean enabled;

          /**
           * Comma-separated list of patterns to apply to the fixed Version
           * Strategy.
           */
          public String[] paths = new String[] { "/**" };

          /**
           * Version string to use for the fixed Version Strategy.
           */
          public @Nullable String version;

        }

      }

    }

    /**
     * Cache configuration.
     */
    public static class Cache {

      /**
       * Cache period for the resources served by the resource handler. If a
       * duration suffix is not specified, seconds will be used. Can be overridden
       * by the 'web.resources.cache.cachecontrol' properties.
       */
      @DurationUnit(ChronoUnit.SECONDS)
      public @Nullable Duration period;

      /**
       * Cache control HTTP headers, only allows valid directive combinations.
       * Overrides the 'web.resources.cache.period' property.
       */
      public final Cachecontrol cachecontrol = new Cachecontrol();

      /**
       * Whether we should use the "lastModified" metadata of the files in HTTP
       * caching headers.
       */
      public boolean useLastModified = true;

      public @Nullable CacheControl asHttpCacheControl() {
        PropertyMapper map = PropertyMapper.get();
        CacheControl control = createCacheControl();
        map.from(cachecontrol.mustRevalidate).whenTrue().toCall(control::mustRevalidate);
        map.from(cachecontrol.noTransform).whenTrue().toCall(control::noTransform);
        map.from(cachecontrol.cachePublic).whenTrue().toCall(control::cachePublic);
        map.from(cachecontrol.cachePrivate).whenTrue().toCall(control::cachePrivate);
        map.from(cachecontrol.proxyRevalidate).whenTrue().toCall(control::proxyRevalidate);

        map.from(cachecontrol.sMaxAge).to(duration -> control.sMaxAge(duration.getSeconds(), TimeUnit.SECONDS));
        map.from(cachecontrol.staleIfError).to(duration -> control.staleIfError(duration.getSeconds(), TimeUnit.SECONDS));
        map.from(cachecontrol.staleWhileRevalidate).to(duration -> control.staleWhileRevalidate(duration.getSeconds(), TimeUnit.SECONDS));

        // check if cacheControl remained untouched
        if (control.getHeaderValue() == null) {
          return null;
        }
        return control;
      }

      private CacheControl createCacheControl() {
        if (Boolean.TRUE.equals(cachecontrol.noStore)) {
          return CacheControl.noStore();
        }
        if (Boolean.TRUE.equals(cachecontrol.noCache)) {
          return CacheControl.noCache();
        }
        if (cachecontrol.maxAge != null) {
          return CacheControl.maxAge(cachecontrol.maxAge.getSeconds(), TimeUnit.SECONDS);
        }
        return CacheControl.empty();
      }

      /**
       * Cache Control HTTP header configuration.
       */
      public static class Cachecontrol {

        /**
         * Maximum time the response should be cached, in seconds if no duration
         * suffix is not specified.
         */
        @DurationUnit(ChronoUnit.SECONDS)
        public @Nullable Duration maxAge;

        /**
         * Indicate that the cached response can be reused only if re-validated
         * with the server.
         */
        public @Nullable Boolean noCache;

        /**
         * Indicate to not cache the response in any case.
         */
        public @Nullable Boolean noStore;

        /**
         * Indicate that once it has become stale, a cache must not use the
         * response without re-validating it with the server.
         */
        public @Nullable Boolean mustRevalidate;

        /**
         * Indicate intermediaries (caches and others) that they should not
         * transform the response content.
         */
        public @Nullable Boolean noTransform;

        /**
         * Indicate that any cache may store the response.
         */
        public @Nullable Boolean cachePublic;

        /**
         * Indicate that the response message is intended for a single user and
         * must not be stored by a shared cache.
         */
        public @Nullable Boolean cachePrivate;

        /**
         * Same meaning as the "must-revalidate" directive, except that it does
         * not apply to private caches.
         */
        public @Nullable Boolean proxyRevalidate;

        /**
         * Maximum time the response can be served after it becomes stale, in
         * seconds if no duration suffix is not specified.
         */
        @DurationUnit(ChronoUnit.SECONDS)
        public @Nullable Duration staleWhileRevalidate;

        /**
         * Maximum time the response may be used when errors are encountered, in
         * seconds if no duration suffix is not specified.
         */
        @DurationUnit(ChronoUnit.SECONDS)
        public @Nullable Duration staleIfError;

        /**
         * Maximum time the response should be cached by shared caches, in seconds
         * if no duration suffix is not specified.
         */
        @DurationUnit(ChronoUnit.SECONDS)
        public @Nullable Duration sMaxAge;

      }

    }

  }

}
