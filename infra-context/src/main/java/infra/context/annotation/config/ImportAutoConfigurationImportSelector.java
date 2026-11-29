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

package infra.context.annotation.config;

import org.jspecify.annotations.Nullable;

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import infra.core.annotation.AnnotationAttributes;
import infra.core.annotation.AnnotationUtils;
import infra.core.annotation.MergedAnnotation;
import infra.core.annotation.MergedAnnotations;
import infra.core.io.ClassPathResource;
import infra.core.type.AnnotationMetadata;
import infra.util.InfraStrategies;
import infra.util.ClassUtils;
import infra.util.CollectionUtils;
import infra.util.MultiValueMap;
import infra.util.ObjectUtils;

/**
 * Variant of {@link AutoConfigurationImportSelector} for
 * {@link ImportAutoConfiguration @ImportAutoConfiguration}.
 *
 * @author Phillip Webb
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class ImportAutoConfigurationImportSelector extends AutoConfigurationImportSelector implements DeterminableImports {

  private static final String OPTIONAL_PREFIX = "optional:";

  @Override
  public Set<Object> determineImports(AnnotationMetadata metadata) {
    List<String> candidateConfigurations = getCandidateConfigurations(metadata, null);
    LinkedHashSet<String> result = new LinkedHashSet<>(candidateConfigurations);
    result.removeAll(getExclusions(metadata, null));
    return Collections.unmodifiableSet(result);
  }

  @Override
  protected @Nullable AnnotationAttributes getAttributes(AnnotationMetadata metadata) {
    return null;
  }

  @Override
  protected List<String> getCandidateConfigurations(AnnotationMetadata metadata, @Nullable AnnotationAttributes attributes) {
    Map<Class<?>, List<Annotation>> annotations = getAnnotations(metadata);
    ArrayList<String> candidates = new ArrayList<>(annotations.size());

    for (Map.Entry<Class<?>, List<Annotation>> entry : annotations.entrySet()) {
      Class<?> source = entry.getKey();
      List<Annotation> sourceAnnotations = entry.getValue();
      collectCandidateConfigurations(source, sourceAnnotations, candidates);
    }
    return candidates;
  }

  private void collectCandidateConfigurations(Class<?> source, List<Annotation> annotations, List<String> candidates) {
    for (Annotation annotation : annotations) {
      candidates.addAll(getConfigurationsForAnnotation(source, annotation));
    }
  }

  private Collection<String> getConfigurationsForAnnotation(Class<?> source, Annotation annotation) {
    String[] classes = MergedAnnotation.from(annotation).getStringArray("classes");
    if (classes.length > 0) {
      return Arrays.asList(classes);
    }
    Collection<String> strategiesNames = getStrategiesNames(source);
    return strategiesNames.stream()
            .map((name) -> {
              if (name.startsWith(OPTIONAL_PREFIX)) {
                name = name.substring(OPTIONAL_PREFIX.length());
                if (!present(name)) {
                  return null;
                }
              }
              return name;
            })
            .filter(Objects::nonNull)
            .toList();
  }

  protected Collection<String> getStrategiesNames(Class<?> source) {
    ClassLoader beanClassLoader = getBeanClassLoader();
    ArrayList<String> strategies = ImportCandidates.load(source, beanClassLoader).getCandidates();
    strategies.addAll(InfraStrategies.findNames(source.getName(), beanClassLoader));
    return strategies;
  }

  private boolean present(String className) {
    String resourcePath = ClassUtils.convertClassNameToResourcePath(className) + ".class";
    return new ClassPathResource(resourcePath).exists();
  }

  @Override
  protected Set<String> getExclusions(AnnotationMetadata metadata, @Nullable AnnotationAttributes attributes) {
    LinkedHashSet<String> exclusions = new LinkedHashSet<>();
    Class<?> source = ClassUtils.resolveClassName(metadata.getClassName(), null);

    var merged = MergedAnnotations.from(source).get(ImportAutoConfiguration.class);
    if (merged.isPresent()) {
      Class<?>[] exclude = merged.getClassArray("exclude");
      for (Class<?> excludeClass : exclude) {
        exclusions.add(excludeClass.getName());
      }
    }

    for (List<Annotation> annotations : getAnnotations(metadata).values()) {
      for (Annotation annotation : annotations) {
        String[] excludes = MergedAnnotation.from(annotation).getStringArray("exclude");
        if (ObjectUtils.isNotEmpty(excludes)) {
          CollectionUtils.addAll(exclusions, excludes);
        }
      }
    }

    CollectionUtils.addAll(exclusions, getExcludeAutoConfigurationsProperty());
    return exclusions;
  }

  protected final Map<Class<?>, List<Annotation>> getAnnotations(AnnotationMetadata metadata) {
    MultiValueMap<Class<?>, Annotation> annotations = MultiValueMap.forLinkedHashMap();
    Class<?> source = ClassUtils.resolveClassName(metadata.getClassName(), null);
    collectAnnotations(source, annotations, new HashSet<>());
    return Collections.unmodifiableMap(annotations);
  }

  private void collectAnnotations(@Nullable Class<?> source, MultiValueMap<Class<?>, Annotation> annotations, HashSet<Class<?>> seen) {
    if (source != null && seen.add(source)) {
      for (Annotation annotation : source.getDeclaredAnnotations()) {
        if (!AnnotationUtils.isInJavaLangAnnotationPackage(annotation)) {
          if (ImportAutoConfiguration.class == annotation.annotationType()) {
            annotations.add(source, annotation);
          }
          collectAnnotations(annotation.annotationType(), annotations, seen);
        }
      }
      collectAnnotations(source.getSuperclass(), annotations, seen);
    }
  }

  @Override
  public int getOrder() {
    return super.getOrder() - 1;
  }

  @Override
  protected void handleInvalidExcludes(List<String> invalidExcludes) {
    // Ignore for test
  }

}

