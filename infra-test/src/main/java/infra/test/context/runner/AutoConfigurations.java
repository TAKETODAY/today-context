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

package infra.test.context.runner;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

import infra.context.annotation.config.AutoConfigurationImportSelector;
import infra.context.annotation.config.AutoConfigurationSorter;
import infra.core.Ordered;
import infra.core.type.classreading.MetadataReaderFactory;
import infra.util.ClassUtils;

/**
 * {@link Configurations} representing auto-configuration {@code @Configuration} classes.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class AutoConfigurations extends Configurations implements Ordered {

  private static final MetadataReaderFactory metadataReaderFactory = MetadataReaderFactory.create();

  private static final int ORDER = AutoConfigurationImportSelector.ORDER;

  @Nullable
  private final UnaryOperator<String> replacementMapper;

  protected AutoConfigurations(Collection<Class<?>> classes) {
    this(null, classes);
  }

  AutoConfigurations(@Nullable UnaryOperator<String> replacementMapper, Collection<Class<?>> classes) {
    super(sorter(replacementMapper), classes, Class::getName);
    this.replacementMapper = replacementMapper;
  }

  private static UnaryOperator<Collection<Class<?>>> sorter(@Nullable UnaryOperator<String> replacementMapper) {
    return classes -> {
      List<String> names = classes.stream().map(Class::getName).toList();
      List<String> sorted = AutoConfigurationSorter.sortCandidates(names, metadataReaderFactory, replacementMapper);
      return sorted.stream()
              .map((className) -> ClassUtils.resolveClassName(className, null))
              .collect(Collectors.toCollection(ArrayList::new));
    };
  }

  @Override
  public int getOrder() {
    return ORDER;
  }

  @Override
  protected AutoConfigurations merge(Set<Class<?>> mergedClasses) {
    return new AutoConfigurations(this.replacementMapper, mergedClasses);
  }

  public static AutoConfigurations of(Class<?>... classes) {
    return new AutoConfigurations(Arrays.asList(classes));
  }

}
