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

package infra.app;

import org.jspecify.annotations.Nullable;

import java.io.InputStream;
import java.io.PrintStream;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import infra.core.ansi.AnsiPropertySource;
import infra.core.env.ConfigurableEnvironment;
import infra.core.env.Environment;
import infra.core.env.MapPropertySource;
import infra.core.env.PropertyResolver;
import infra.core.env.PropertySource;
import infra.core.env.PropertySources;
import infra.core.env.PropertySourcesPropertyResolver;
import infra.core.io.Resource;
import infra.util.Assert;
import infra.lang.Version;
import infra.logging.LoggerFactory;
import infra.util.StreamUtils;

/**
 * Banner implementation that prints from a source text {@link Resource}.
 *
 * @author Phillip Webb
 * @author Vedran Pavic
 * @author Toshiaki Maki
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class ResourceBanner implements Banner {

  private final Resource resource;

  public ResourceBanner(Resource resource) {
    Assert.notNull(resource, "Resource is required");
    Assert.isTrue(resource.exists(), "Resource must exist");
    this.resource = resource;
  }

  @Override
  public void printBanner(Environment environment, @Nullable Class<?> sourceClass, PrintStream out) {
    try (InputStream in = resource.getInputStream()) {
      String banner = StreamUtils.copyToString(in,
              environment.getProperty(Banner.BANNER_CHARSET, Charset.class, StandardCharsets.UTF_8));

      ArrayList<PropertyResolver> resolvers = new ArrayList<>();
      addPropertyResolvers(resolvers, environment, sourceClass);
      for (PropertyResolver resolver : resolvers) {
        banner = resolver.resolvePlaceholders(banner);
      }
      out.println(banner);
    }
    catch (Exception ex) {
      LoggerFactory.getLogger(ResourceBanner.class)
              .warn("Banner not printable: {} ({}: '{}')", this.resource, ex.getClass(),
                      ex.getMessage(), ex);
    }
  }

  protected void addPropertyResolvers(List<PropertyResolver> resolvers, Environment environment, @Nullable Class<?> sourceClass) {
    PropertySources sources = new PropertySources();

    if (environment instanceof ConfigurableEnvironment ce) {
      for (PropertySource<?> ps : ce.getPropertySources()) {
        sources.addLast(ps);
      }
    }

    sources.addLast(getVersionPropertySource(environment));
    sources.addLast(getAnsiPropertySource());
    sources.addLast(getTitlePropertySource(sourceClass));

    resolvers.add(new PropertySourcesPropertyResolver(sources));
  }

  private MapPropertySource getVersionPropertySource(Environment environment) {
    return new MapPropertySource("version", getVersionsMap(environment));
  }

  private Map<String, Object> getVersionsMap(Environment environment) {
    String appVersion = getApplicationVersion(environment);
    String version = getInfraVersion();
    HashMap<String, Object> versions = new HashMap<>();
    versions.put("app.version", getVersionString(appVersion, false));
    versions.put("infra.version", getVersionString(version, false));
    versions.put("app.formatted-version", getVersionString(appVersion, true));
    versions.put("infra.formatted-version", getVersionString(version, true));
    return versions;
  }

  private MapPropertySource getTitlePropertySource(@Nullable Class<?> sourceClass) {
    String applicationTitle = getApplicationTitle(sourceClass);
    Map<String, Object> titleMap = Collections.singletonMap("app.title",
            (applicationTitle != null) ? applicationTitle : "");
    return new MapPropertySource("title", titleMap);
  }

  @Nullable
  private String getApplicationVersion(Environment environment) {
    return environment.getProperty("app.version");
  }

  protected String getInfraVersion() {
    return Version.instance.implementationVersion();
  }

  private String getVersionString(@Nullable String version, boolean format) {
    if (version == null) {
      return "";
    }
    return format ? " (v" + version + ")" : version;
  }

  private AnsiPropertySource getAnsiPropertySource() {
    return new AnsiPropertySource("ansi", true);
  }

  @Nullable
  protected String getApplicationTitle(@Nullable Class<?> sourceClass) {
    if (sourceClass != null) {
      return sourceClass.getPackage().getImplementationTitle();
    }
    return null;
  }

}
