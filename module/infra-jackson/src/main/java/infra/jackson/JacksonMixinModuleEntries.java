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

package infra.jackson;

import org.jspecify.annotations.Nullable;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import infra.beans.factory.config.BeanDefinition;
import infra.context.ApplicationContext;
import infra.context.annotation.ClassPathScanningCandidateComponentProvider;
import infra.core.annotation.MergedAnnotations;
import infra.core.type.AnnotationMetadata;
import infra.core.type.filter.AnnotationTypeFilter;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.ObjectUtils;
import infra.util.StringUtils;

/**
 * Provide the mapping of json mixin class to consider.
 *
 * @author Stephane Nicoll
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public final class JacksonMixinModuleEntries {

  private final Map<Object, Object> entries;

  private JacksonMixinModuleEntries(Builder builder) {
    this.entries = new LinkedHashMap<>(builder.entries);
  }

  /**
   * Create an instance using the specified {@link Builder}.
   *
   * @param mixins a consumer of the builder
   * @return an instance with the state of the customized builder.
   */
  public static JacksonMixinModuleEntries create(Consumer<Builder> mixins) {
    Builder builder = new Builder();
    mixins.accept(builder);
    return builder.build();
  }

  /**
   * Scan the classpath for {@link JacksonMixin @JacksonMixin} in the specified
   * {@code basePackages}.
   *
   * @param context the application context to use
   * @param basePackages the base packages to consider
   * @return an instance with the result of the scanning
   */
  public static JacksonMixinModuleEntries scan(ApplicationContext context, Collection<String> basePackages) {
    return JacksonMixinModuleEntries.create(builder -> {
      if (ObjectUtils.isEmpty(basePackages)) {
        return;
      }
      JacksonMixinComponentScanner scanner = new JacksonMixinComponentScanner();
      scanner.setEnvironment(context.getEnvironment());
      scanner.setResourceLoader(context);
      for (String basePackage : basePackages) {
        if (StringUtils.hasText(basePackage)) {
          for (BeanDefinition candidate : scanner.findCandidateComponents(basePackage)) {
            String beanClassName = candidate.getBeanClassName();
            Assert.state(beanClassName != null, "'beanClassName' is required");
            Class<?> mixinClass = ClassUtils.resolveClassName(beanClassName, context.getClassLoader());
            registerMixinClass(builder, mixinClass);
          }
        }
      }
    });
  }

  private static void registerMixinClass(Builder builder, Class<?> mixinClass) {
    var annotation = MergedAnnotations.from(mixinClass, MergedAnnotations.SearchStrategy.TYPE_HIERARCHY).get(JacksonMixin.class);
    Class<?>[] types = annotation.getClassArray("type");

    if (ObjectUtils.isEmpty(types)) {
      throw new IllegalStateException("@JacksonMixin annotation on class '%s' does not specify any types".formatted(mixinClass.getName()));
    }

    for (Class<?> type : types) {
      builder.and(type, mixinClass);
    }
  }

  /**
   * Perform an action on each entry defined by this instance. If a class needs to be
   * resolved from its class name, the specified {@link ClassLoader} is used.
   *
   * @param classLoader the classloader to use to resolve class name if necessary
   * @param action the action to invoke on each type to mixin class entry
   */
  public void doWithEntry(@Nullable ClassLoader classLoader, BiConsumer<Class<?>, Class<?>> action) {
    for (var entry : entries.entrySet()) {
      action.accept(resolveClassNameIfNecessary(entry.getKey(), classLoader),
              resolveClassNameIfNecessary(entry.getValue(), classLoader));
    }
  }

  private Class<?> resolveClassNameIfNecessary(Object nameOrType, @Nullable ClassLoader classLoader) {
    return nameOrType instanceof Class<?> type ? type
            : ClassUtils.resolveClassName((String) nameOrType, classLoader);
  }

  /**
   * Builder for {@link JacksonMixinModuleEntries}.
   */
  public static class Builder {

    private final Map<Object, Object> entries;

    Builder() {
      this.entries = new LinkedHashMap<>();
    }

    /**
     * Add a mapping for the specified class names.
     *
     * @param typeClassName the type class name
     * @param mixinClassName the mixin class name
     * @return {@code this}, to facilitate method chaining
     */
    public Builder and(String typeClassName, String mixinClassName) {
      this.entries.put(typeClassName, mixinClassName);
      return this;
    }

    /**
     * Add a mapping for the specified classes.
     *
     * @param type the type class
     * @param mixinClass the mixin class
     * @return {@code this}, to facilitate method chaining
     */
    public Builder and(Class<?> type, Class<?> mixinClass) {
      this.entries.put(type, mixinClass);
      return this;
    }

    JacksonMixinModuleEntries build() {
      return new JacksonMixinModuleEntries(this);
    }

  }

  static class JacksonMixinComponentScanner extends ClassPathScanningCandidateComponentProvider {

    JacksonMixinComponentScanner() {
      addIncludeFilter(new AnnotationTypeFilter(JacksonMixin.class));
    }

    @Override
    protected boolean isCandidateComponent(AnnotationMetadata metadata) {
      return true;
    }

  }

}

