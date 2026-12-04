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

import java.io.IOException;
import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.function.UnaryOperator;

import infra.core.type.AnnotationMetadata;
import infra.core.type.classreading.MetadataReader;
import infra.core.type.classreading.MetadataReaderFactory;
import infra.util.Assert;

/**
 * Sort {@link EnableAutoConfiguration auto-configuration} classes into priority order by
 * reading {@link AutoConfigureOrder @AutoConfigureOrder},
 * {@link AutoConfigureBefore @AutoConfigureBefore} and
 * {@link AutoConfigureAfter @AutoConfigureAfter} annotations (without loading classes).
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@SuppressWarnings("NullAway")
public class AutoConfigurationSorter {

  private final MetadataReaderFactory metadataReaderFactory;

  @Nullable
  private final AutoConfigurationMetadata autoConfigurationMetadata;

  @Nullable
  private final UnaryOperator<String> replacementMapper;

  AutoConfigurationSorter(MetadataReaderFactory metadataReaderFactory,
          @Nullable AutoConfigurationMetadata autoConfigurationMetadata, @Nullable UnaryOperator<String> replacementMapper) {
    Assert.notNull(metadataReaderFactory, "MetadataReaderFactory required");
    this.replacementMapper = replacementMapper;
    this.metadataReaderFactory = metadataReaderFactory;
    this.autoConfigurationMetadata = autoConfigurationMetadata;
  }

  /**
   * Resolve replacements and sort explicitly selected auto-configuration candidates.
   * Unlike auto-configuration imports, this operation does not use generated
   * auto-configuration metadata.
   *
   * @param classNames the candidate class names
   * @param metadataReaderFactory the factory used to read class metadata
   * @param replacementMapper an optional replacement mapping; when {@code null},
   * the standard auto-configuration replacements are used
   * @return the ordered candidate class names after replacement
   */
  public static List<String> sortCandidates(Collection<String> classNames,
          MetadataReaderFactory metadataReaderFactory, @Nullable UnaryOperator<String> replacementMapper) {
    UnaryOperator<String> mapper = replacementMapper != null ? replacementMapper
            : DefaultReplacements.INSTANCE::replace;
    List<String> names = classNames.stream().map(mapper).toList();
    return new AutoConfigurationSorter(metadataReaderFactory, null, mapper).getInPriorityOrder(names);
  }

  protected List<String> getInPriorityOrder(Collection<String> classNames) {
    // Initially sort alphabetically
    List<String> alphabeticallyOrderedClassNames = new ArrayList<>(classNames);
    Collections.sort(alphabeticallyOrderedClassNames);
    // Then sort by order
    AutoConfigurationClasses classes = new AutoConfigurationClasses(this.metadataReaderFactory,
            this.autoConfigurationMetadata, alphabeticallyOrderedClassNames);
    List<String> orderedClassNames = new ArrayList<>(classNames);
    Collections.sort(orderedClassNames);
    orderedClassNames.sort((o1, o2) -> {
      int i1 = classes.get(o1).getOrder();
      int i2 = classes.get(o2).getOrder();
      return Integer.compare(i1, i2);
    });
    // Then respect @AutoConfigureBefore @AutoConfigureAfter
    orderedClassNames = sortByAnnotation(new LinkedHashSet<>(orderedClassNames), classes);
    return orderedClassNames;
  }

  private List<String> sortByAnnotation(Set<String> classNames, AutoConfigurationClasses classes) {
    Map<String, Integer> sortOrder = new LinkedHashMap<>();
    for (String className : classNames) {
      sortOrder.putIfAbsent(className, sortOrder.size());
    }
    for (String className : classes.getAllNames()) {
      sortOrder.putIfAbsent(className, sortOrder.size());
    }
    Set<String> sorted = new LinkedHashSet<>();
    Set<String> processing = new LinkedHashSet<>();
    for (String className : sortOrder.keySet()) {
      doSortByAfterAnnotation(classes, sortOrder, sorted, processing, className);
    }
    sorted.retainAll(classNames);
    return new ArrayList<>(sorted);
  }

  private void doSortByAfterAnnotation(AutoConfigurationClasses classes, Map<String, Integer> sortOrder,
          Set<String> sorted, Set<String> processing, String current) {
    if (sorted.contains(current)) {
      return;
    }
    processing.add(current);
    TreeSet<String> afters = new TreeSet<>(Comparator.comparingInt((String name) -> sortOrder.getOrDefault(name, -1)));
    afters.addAll(classes.getClassesRequestedAfter(current));
    for (String after : afters) {
      checkForCycles(processing, current, after);
      if (sortOrder.containsKey(after)) {
        doSortByAfterAnnotation(classes, sortOrder, sorted, processing, after);
      }
    }
    processing.remove(current);
    sorted.add(current);
  }

  private void checkForCycles(Set<String> processing, String current, String after) {
    if (processing.contains(after)) {
      throw new IllegalStateException("AutoConfigure cycle detected between %s and %s".formatted(current, after));
    }
  }

  private static final class DefaultReplacements {

    private static final AutoConfigurationReplacements INSTANCE = AutoConfigurationReplacements.load(AutoConfiguration.class, null);

  }

  private class AutoConfigurationClasses {

    private final LinkedHashMap<String, AutoConfigurationClass> classes = new LinkedHashMap<>();

    private final Map<String, Set<String>> classesRequestedAfter = new LinkedHashMap<>();

    AutoConfigurationClasses(MetadataReaderFactory metadataReaderFactory,
            @Nullable AutoConfigurationMetadata autoConfigurationMetadata, Collection<String> classNames) {
      addToClasses(metadataReaderFactory, autoConfigurationMetadata, classNames, true);
    }

    Set<String> getAllNames() {
      return this.classes.keySet();
    }

    private void addToClasses(MetadataReaderFactory metadataReaderFactory,
            @Nullable AutoConfigurationMetadata autoConfigurationMetadata, Collection<String> classNames, boolean required) {
      for (String className : classNames) {
        if (!this.classes.containsKey(className)) {
          AutoConfigurationClass autoConfigurationClass = new AutoConfigurationClass(className,
                  metadataReaderFactory, autoConfigurationMetadata);
          boolean available = autoConfigurationClass.isAvailable();
          if (required || available) {
            this.classes.put(className, autoConfigurationClass);
          }
          if (available) {
            Set<String> before = autoConfigurationClass.getBefore();
            for (String name : before) {
              this.classesRequestedAfter.computeIfAbsent(name, (key) -> new LinkedHashSet<>())
                      .add(className);
            }
            addToClasses(metadataReaderFactory, autoConfigurationMetadata, before, false);
            addToClasses(metadataReaderFactory, autoConfigurationMetadata,
                    autoConfigurationClass.getAfter(), false);
          }
        }
      }
    }

    AutoConfigurationClass get(String className) {
      return this.classes.get(className);
    }

    Set<String> getClassesRequestedAfter(String className) {
      Set<String> classesRequestedAfter = new LinkedHashSet<>(get(className).getAfter());
      classesRequestedAfter.addAll(this.classesRequestedAfter.getOrDefault(className, Collections.emptySet()));
      return classesRequestedAfter;
    }

  }

  private class AutoConfigurationClass {

    private final String className;

    private final MetadataReaderFactory metadataReaderFactory;

    @Nullable
    private final AutoConfigurationMetadata autoConfigurationMetadata;

    @Nullable
    private volatile AnnotationMetadata annotationMetadata;

    @Nullable
    private volatile Set<String> before;

    @Nullable
    private volatile Set<String> after;

    AutoConfigurationClass(String className, MetadataReaderFactory metadataReaderFactory,
            @Nullable AutoConfigurationMetadata autoConfigurationMetadata) {
      this.className = className;
      this.metadataReaderFactory = metadataReaderFactory;
      this.autoConfigurationMetadata = autoConfigurationMetadata;
    }

    boolean isAvailable() {
      try {
        if (!wasProcessed()) {
          getAnnotationMetadata();
        }
        return true;
      }
      catch (Exception ex) {
        return false;
      }
    }

    Set<String> getBefore() {
      Set<String> before = this.before;
      if (before == null) {
        this.before = before = getClassNames("AutoConfigureBefore", AutoConfigureBefore.class);
      }
      return before;
    }

    Set<String> getAfter() {
      Set<String> after = this.after;
      if (after == null) {
        this.after = after = getClassNames("AutoConfigureAfter", AutoConfigureAfter.class);
      }
      return after;
    }

    @SuppressWarnings("NullAway")
    private Set<String> getClassNames(String metadataKey, Class<? extends Annotation> annotation) {
      Set<String> annotationValue = wasProcessed()
              ? this.autoConfigurationMetadata.getSet(this.className, metadataKey, Collections.emptySet())
              : getAnnotationValue(annotation);
      return applyReplacements(annotationValue);
    }

    private Set<String> applyReplacements(Set<String> values) {
      if (AutoConfigurationSorter.this.replacementMapper == null) {
        return values;
      }
      Set<String> replaced = new LinkedHashSet<>(values);
      for (String value : values) {
        replaced.add(AutoConfigurationSorter.this.replacementMapper.apply(value));
      }
      return replaced;
    }

    @SuppressWarnings("NullAway")
    private int getOrder() {
      if (wasProcessed()) {
        return this.autoConfigurationMetadata.getInteger(this.className, "AutoConfigureOrder",
                AutoConfigureOrder.DEFAULT_ORDER);
      }
      var annotation = getAnnotationMetadata().getAnnotation(AutoConfigureOrder.class);
      return annotation.isPresent() ? annotation.getIntValue() : AutoConfigureOrder.DEFAULT_ORDER;
    }

    private boolean wasProcessed() {
      return (this.autoConfigurationMetadata != null
              && this.autoConfigurationMetadata.wasProcessed(this.className));
    }

    private Set<String> getAnnotationValue(Class<? extends Annotation> annotation) {
      Map<String, Object> attributes = getAnnotationMetadata().getAnnotationAttributes(annotation, true);
      if (attributes == null) {
        return Collections.emptySet();
      }
      LinkedHashSet<String> value = new LinkedHashSet<>();
      Collections.addAll(value, (String[]) attributes.get("value"));
      Collections.addAll(value, (String[]) attributes.get("name"));
      return value;
    }

    private AnnotationMetadata getAnnotationMetadata() {
      AnnotationMetadata annotationMetadata = this.annotationMetadata;
      if (annotationMetadata == null) {
        try {
          MetadataReader metadataReader = this.metadataReaderFactory.getMetadataReader(this.className);
          this.annotationMetadata = annotationMetadata = metadataReader.getAnnotationMetadata();
        }
        catch (IOException ex) {
          throw new IllegalStateException("Unable to read meta-data for class " + this.className, ex);
        }
      }
      return annotationMetadata;
    }

  }

}
