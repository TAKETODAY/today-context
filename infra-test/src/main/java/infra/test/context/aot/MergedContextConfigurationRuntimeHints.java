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

package infra.test.context.aot;

import java.util.Arrays;
import java.util.List;

import infra.aot.hint.ResourceHints;
import infra.aot.hint.RuntimeHints;
import infra.core.io.ClassPathResource;
import infra.core.io.DefaultResourceLoader;
import infra.core.io.PropertySourceDescriptor;
import infra.core.io.Resource;
import infra.logging.Logger;
import infra.logging.LoggerFactory;
import infra.test.context.ContextLoader;
import infra.test.context.MergedContextConfiguration;
import infra.util.ClassUtils;

import static infra.aot.hint.MemberCategory.INVOKE_DECLARED_CONSTRUCTORS;
import static infra.core.io.PatternResourceLoader.CLASSPATH_ALL_URL_PREFIX;
import static infra.util.ResourceUtils.CLASSPATH_URL_PREFIX;

/**
 * {@code MergedContextConfigurationRuntimeHints} registers run-time hints for
 * standard functionality in the <em>Infra TestContext Framework</em> based on
 * {@link MergedContextConfiguration}.
 *
 * <p>This class interacts with {@code infra.test.context.web.WebMergedContextConfiguration}
 * via reflection to avoid a package cycle.
 *
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class MergedContextConfigurationRuntimeHints {

  private static final String SLASH = "/";

  private static final String WEB_MERGED_CONTEXT_CONFIGURATION_CLASS_NAME =
          "infra.test.context.web.WebMergedContextConfiguration";

  private static final Class<?> webMergedContextConfigurationClass = loadWebMergedContextConfigurationClass();

  private final Logger logger = LoggerFactory.getLogger(getClass());

  public void registerHints(RuntimeHints runtimeHints, MergedContextConfiguration mergedConfig, ClassLoader classLoader) {
    // @ContextConfiguration(loader = ...)
    ContextLoader contextLoader = mergedConfig.getContextLoader();
    if (contextLoader != null) {
      registerDeclaredConstructors(contextLoader.getClass(), runtimeHints);
    }

    // @ContextConfiguration(initializers = ...)
    mergedConfig.getContextInitializerClasses()
            .forEach(clazz -> registerDeclaredConstructors(clazz, runtimeHints));

    // @ContextConfiguration(locations = ...)
    registerClasspathResources("@ContextConfiguration", mergedConfig.getLocations(), runtimeHints, classLoader);

    for (PropertySourceDescriptor descriptor : mergedConfig.getPropertySourceDescriptors()) {
      // @TestPropertySource(locations = ...)
      registerClasspathResources("@TestPropertySource", descriptor.locations(), runtimeHints, classLoader);

      // @TestPropertySource(factory = ...)
      Class<?> factoryClass = descriptor.propertySourceFactory();
      if (factoryClass != null) {
        registerDeclaredConstructors(factoryClass, runtimeHints);
      }
    }
  }

  private void registerDeclaredConstructors(Class<?> type, RuntimeHints runtimeHints) {
    runtimeHints.reflection().registerType(type, INVOKE_DECLARED_CONSTRUCTORS);
  }

  private void registerClasspathResources(String annotation, String[] locations, RuntimeHints runtimeHints, ClassLoader classLoader) {
    registerClasspathResources(annotation, Arrays.asList(locations), runtimeHints, classLoader);
  }

  private void registerClasspathResources(String annotation, List<String> locations, RuntimeHints runtimeHints, ClassLoader classLoader) {
    DefaultResourceLoader resourceLoader = new DefaultResourceLoader(classLoader);
    ResourceHints resourceHints = runtimeHints.resources();
    for (String location : locations) {
      if (location.startsWith(CLASSPATH_ALL_URL_PREFIX) ||
              (location.startsWith(CLASSPATH_URL_PREFIX) && (location.contains("*") || location.contains("?")))) {

        if (logger.isWarnEnabled()) {
          logger.warn("""
                  Runtime hint registration is not supported for the 'classpath*:' \
                  prefix or wildcards in %s locations. Please manually register a \
                  resource hint for each location represented by '%s'."""
                  .formatted(annotation, location));
        }
      }
      else {
        Resource resource = resourceLoader.getResource(location);
        if (resource instanceof ClassPathResource classPathResource && classPathResource.exists()) {
          resourceHints.registerPattern(classPathResource.getPath());
        }
      }
    }
  }

  private static Class<?> loadWebMergedContextConfigurationClass() {
    try {
      return ClassUtils.forName(WEB_MERGED_CONTEXT_CONFIGURATION_CLASS_NAME,
              MergedContextConfigurationRuntimeHints.class.getClassLoader());
    }
    catch (ClassNotFoundException | LinkageError ex) {
      throw new IllegalStateException(
              "Failed to load class " + WEB_MERGED_CONTEXT_CONFIGURATION_CLASS_NAME, ex);
    }
  }

}
