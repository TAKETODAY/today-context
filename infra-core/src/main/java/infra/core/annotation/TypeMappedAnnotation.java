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

package infra.core.annotation;

import org.jspecify.annotations.Nullable;

import java.lang.annotation.Annotation;
import java.lang.reflect.Array;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.NoSuchElementException;
import java.util.function.Function;
import java.util.function.Predicate;

import infra.lang.Constant;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.ObjectUtils;
import infra.util.ReflectionUtils;

/**
 * {@link MergedAnnotation} that adapts attributes from a root annotation by
 * applying the mapping and mirroring rules of an {@link AnnotationTypeMapping}.
 *
 * <p>Root attribute values are extracted from a source object using a supplied
 * {@code BiFunction}. This allows various different annotation models to be
 * supported by the same class. For example, the attributes source might be an
 * actual {@link Annotation} instance where methods on the annotation instance
 * are {@linkplain ReflectionUtils#invokeMethod(Method, Object) invoked} to extract
 * values. Equally, the source could be a simple {@link Map} with values
 * extracted using {@link Map#get(Object)}.
 *
 * <p>Extracted root attribute values must be compatible with the attribute
 * return type, namely:
 *
 * <p><table border="1">
 * <tr><th>Return Type</th><th>Extracted Type</th></tr>
 * <tr><td>Class</td><td>Class or String</td></tr>
 * <tr><td>Class[]</td><td>Class[] or String[]</td></tr>
 * <tr><td>Annotation</td><td>Annotation, Map, or Object compatible with the value
 * extractor</td></tr>
 * <tr><td>Annotation[]</td><td>Annotation[], Map[], or Object[] where elements are
 * compatible with the value extractor</td></tr>
 * <tr><td>Other types</td><td>An exact match or the appropriate primitive wrapper</td></tr>
 * </table>
 *
 * @param <A> the annotation type
 * @author Phillip Webb
 * @author Juergen Hoeller
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @see TypeMappedAnnotations
 * @since 1.0
 */
final class TypeMappedAnnotation<A extends Annotation> extends AbstractMergedAnnotation<A> {

  private static final Map<Class<?>, Object> EMPTY_ARRAYS = Map.of(
          boolean.class, new boolean[0],
          byte.class, Constant.EMPTY_BYTES,
          char.class, new char[0],
          double.class, new double[0],
          float.class, new float[0],
          int.class, new int[0],
          long.class, new long[0],
          short.class, new short[0],
          String.class, Constant.EMPTY_STRING_ARRAY
  );

  private final AnnotationTypeMapping mapping;

  private final @Nullable ClassLoader classLoader;

  private final @Nullable Object source;

  private final @Nullable Object rootAttributes;

  private final ValueExtractor valueExtractor;

  private final int aggregateIndex;

  private final boolean useMergedValues;

  private final @Nullable Predicate<String> attributeFilter;

  private final int[] resolvedRootMirrors;

  private final int[] resolvedMirrors;

  private TypeMappedAnnotation(AnnotationTypeMapping mapping, @Nullable ClassLoader classLoader,
          @Nullable Object source, @Nullable Object rootAttributes, ValueExtractor valueExtractor, int aggregateIndex) {
    this(mapping, classLoader, source, rootAttributes, valueExtractor, aggregateIndex, null);
  }

  private TypeMappedAnnotation(AnnotationTypeMapping mapping, @Nullable ClassLoader classLoader,
          @Nullable Object source, @Nullable Object rootAttributes, ValueExtractor valueExtractor,
          int aggregateIndex, int @Nullable [] resolvedRootMirrors) {

    this.mapping = mapping;
    this.classLoader = classLoader;
    this.source = source;
    this.rootAttributes = rootAttributes;
    this.valueExtractor = valueExtractor;
    this.aggregateIndex = aggregateIndex;
    this.useMergedValues = true;
    this.attributeFilter = null;
    this.resolvedRootMirrors = resolvedRootMirrors != null ? resolvedRootMirrors :
            mapping.root.mirrorSets.resolve(source, rootAttributes, this.valueExtractor);
    this.resolvedMirrors = getDistance() == 0 ? this.resolvedRootMirrors :
            mapping.mirrorSets.resolve(source, this, this::getValueForMirrorResolution);
  }

  private TypeMappedAnnotation(AnnotationTypeMapping mapping, @Nullable ClassLoader classLoader,
          @Nullable Object source, @Nullable Object rootAnnotation, ValueExtractor valueExtractor,
          int aggregateIndex, boolean useMergedValues, @Nullable Predicate<String> attributeFilter,
          int[] resolvedRootMirrors, int[] resolvedMirrors) {

    this.classLoader = classLoader;
    this.source = source;
    this.rootAttributes = rootAnnotation;
    this.valueExtractor = valueExtractor;
    this.mapping = mapping;
    this.aggregateIndex = aggregateIndex;
    this.useMergedValues = useMergedValues;
    this.attributeFilter = attributeFilter;
    this.resolvedRootMirrors = resolvedRootMirrors;
    this.resolvedMirrors = resolvedMirrors;
  }

  @Override
  @SuppressWarnings("unchecked")
  public Class<A> getType() {
    return (Class<A>) mapping.annotationType;
  }

  @Override
  public List<Class<? extends Annotation>> getMetaTypes() {
    return mapping.metaTypes;
  }

  @Override
  public boolean isPresent() {
    return true;
  }

  @Override
  public int getDistance() {
    return mapping.distance;
  }

  @Override
  public int getAggregateIndex() {
    return aggregateIndex;
  }

  @Override
  @Nullable
  public Object getSource() {
    return source;
  }

  @Override
  public @Nullable MergedAnnotation<?> getMetaSource() {
    AnnotationTypeMapping metaSourceMapping = mapping.source;
    if (metaSourceMapping == null) {
      return null;
    }
    return new TypeMappedAnnotation<>(
            metaSourceMapping, classLoader, source,
            rootAttributes, valueExtractor, aggregateIndex, resolvedRootMirrors);
  }

  @Override
  public MergedAnnotation<?> getRoot() {
    if (getDistance() == 0) {
      return this;
    }
    return new TypeMappedAnnotation<>(
            mapping.root, classLoader, source,
            rootAttributes, valueExtractor, aggregateIndex, resolvedRootMirrors);
  }

  @Override
  public boolean hasDefaultValue(String attributeName) {
    int attributeIndex = getAttributeIndex(attributeName, true);
    Object value = getValue(attributeIndex, true, false);
    return (value == null || mapping.isEquivalentToDefaultValue(attributeIndex, value, valueExtractor));
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends Annotation> MergedAnnotation<T> getAnnotation(
          String attributeName, Class<T> type) throws NoSuchElementException {
    Assert.notNull(type, "Type is required");
    int attributeIndex = getAttributeIndex(attributeName, true);
    Method attribute = mapping.methods.get(attributeIndex);
    if (!type.isAssignableFrom(attribute.getReturnType())) {
      throw new IllegalArgumentException("Attribute %s type mismatch:".formatted(attributeName));
    }
    return (MergedAnnotation<T>) getRequiredValue(attributeIndex, attributeName);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T extends Annotation> MergedAnnotation<T>[] getAnnotationArray(String attributeName, Class<T> type) throws NoSuchElementException {
    Assert.notNull(type, "Type is required");
    int attributeIndex = getAttributeIndex(attributeName, true);
    Method attribute = mapping.methods.get(attributeIndex);
    Class<?> componentType = attribute.getReturnType().getComponentType();
    if (componentType == null) {
      throw new IllegalArgumentException("Attribute %s is not an array".formatted(attributeName));
    }
    if (!type.isAssignableFrom(componentType)) {
      throw new IllegalArgumentException("Attribute %s component type mismatch:".formatted(attributeName));
    }
    return (MergedAnnotation<T>[]) getRequiredValue(attributeIndex, attributeName);
  }

  @Override
  public <T> @Nullable T getDefaultValue(String attributeName, Class<T> type) {
    int attributeIndex = getAttributeIndex(attributeName, false);
    if (attributeIndex == -1) {
      return null;
    }
    Method attribute = mapping.methods.get(attributeIndex);
    return adapt(attribute, attribute.getDefaultValue(), type);
  }

  @Override
  public MergedAnnotation<A> filterAttributes(Predicate<String> predicate) {
    if (attributeFilter != null) {
      predicate = attributeFilter.and(predicate);
    }
    return new TypeMappedAnnotation<>(
            mapping, classLoader, source, rootAttributes,
            valueExtractor, aggregateIndex, useMergedValues, predicate,
            resolvedRootMirrors, resolvedMirrors);
  }

  @Override
  public MergedAnnotation<A> withNonMergedAttributes() {
    return new TypeMappedAnnotation<>(
            mapping, classLoader, source, rootAttributes,
            valueExtractor, aggregateIndex, false, attributeFilter,
            resolvedRootMirrors, resolvedMirrors);
  }

  @Override
  public Map<String, Object> asMap(Adapt... adaptations) {
    return Collections.unmodifiableMap(asMap(mergedAnnotation -> new LinkedHashMap<>(), adaptations));
  }

  @Override
  public <T extends Map<String, Object>> T asMap(Function<MergedAnnotation<?>, T> factory, Adapt... adaptations) {
    T map = factory.apply(this);
    Assert.state(map != null, "Factory used to create MergedAnnotation Map must not return null");
    Method[] attributes = mapping.methods.attributes;
    for (int i = 0; i < attributes.length; i++) {
      Method attribute = attributes[i];
      Object value = isFiltered(attribute.getName())
              ? null : getValue(i, getTypeForMapOptions(attribute, adaptations));
      if (value != null) {
        map.put(attribute.getName(), adaptValueForMapOptions(
                attribute, value, map.getClass(), factory, adaptations));
      }
    }
    return map;
  }

  private Class<?> getTypeForMapOptions(Method attribute, Adapt[] adaptations) {
    Class<?> attributeType = attribute.getReturnType();
    Class<?> componentType = attributeType.isArray() ? attributeType.getComponentType() : attributeType;
    if (Adapt.CLASS_TO_STRING.containsIn(adaptations) && componentType == Class.class) {
      return attributeType.isArray() ? String[].class : String.class;
    }
    return Object.class;
  }

  private <T extends Map<String, Object>> Object adaptValueForMapOptions(
          Method attribute, Object value, Class<?> mapType, Function<MergedAnnotation<?>, T> factory, Adapt[] adaptations) {

    if (value instanceof MergedAnnotation<?> annotation) {
      return Adapt.ANNOTATION_TO_MAP.containsIn(adaptations)
              ? annotation.asMap(factory, adaptations)
              : annotation.synthesize();
    }
    if (value instanceof MergedAnnotation<?>[] annotations) {
      if (Adapt.ANNOTATION_TO_MAP.containsIn(adaptations)) {
        Object result = Array.newInstance(mapType, annotations.length);
        for (int i = 0; i < annotations.length; i++) {
          Array.set(result, i, annotations[i].asMap(factory, adaptations));
        }
        return result;
      }
      Object result = Array.newInstance(
              attribute.getReturnType().getComponentType(), annotations.length);
      for (int i = 0; i < annotations.length; i++) {
        Array.set(result, i, annotations[i].synthesize());
      }
      return result;
    }
    return value;
  }

  @Override
  @SuppressWarnings("unchecked")
  protected A createSynthesizedAnnotation() {
    // Check root annotation
    if (this.rootAttributes instanceof Annotation ann && isTargetAnnotation(ann) && isNotSynthesizable(ann)) {
      return (A) ann;
    }
    // Check meta-annotation
    Annotation meta = this.mapping.annotation;
    if (meta != null && isTargetAnnotation(meta) && isNotSynthesizable(meta)) {
      return (A) meta;
    }
    return SynthesizedMergedAnnotationInvocationHandler.createProxy(this, getType());
  }

  /**
   * Determine if the supplied object is an annotation of the required
   * {@linkplain #getType() type}.
   *
   * @param obj the object to check
   */
  private boolean isTargetAnnotation(Object obj) {
    return getType().isInstance(obj);
  }

  /**
   * Determine if the supplied annotation has not already been synthesized
   * <strong>and</strong> whether the mapped annotation is
   * {@linkplain AnnotationTypeMapping#synthesizable synthesizable} in general.
   *
   * @param annotation the annotation to check
   */
  private boolean isNotSynthesizable(Annotation annotation) {
    // Already synthesized?
    if (AnnotationUtils.isSynthesizedAnnotation(annotation)) {
      return true;
    }
    // Is the mapped annotation itself synthesizable?
    return !this.mapping.synthesizable;
  }

  @Override
  protected <T> @Nullable T getAttributeValue(String attributeName, Class<T> type) {
    int attributeIndex = getAttributeIndex(attributeName, false);
    return (attributeIndex != -1 ? getValue(attributeIndex, type) : null);
  }

  private Object getRequiredValue(int attributeIndex, String attributeName) {
    Object value = getValue(attributeIndex, Object.class);
    if (value == null) {
      throw new NoSuchElementException(
              "No element at attribute index %d for name %s".formatted(attributeIndex, attributeName));
    }
    return value;
  }

  private <T> @Nullable T getValue(int attributeIndex, Class<T> type) {
    Method attribute = mapping.methods.get(attributeIndex);
    Object value = getValue(attributeIndex, true, false);
    if (value == null) {
      value = attribute.getDefaultValue();
    }
    return adapt(attribute, value, type);
  }

  private @Nullable Object getValue(int attributeIndex, boolean useConventionMapping, boolean forMirrorResolution) {
    AnnotationTypeMapping mapping = this.mapping;
    if (useMergedValues) {
      int mappedIndex = mapping.getAliasMapping(attributeIndex);
      if (mappedIndex == -1 && useConventionMapping) {
        mappedIndex = mapping.getConventionMapping(attributeIndex);
      }
      if (mappedIndex != -1) {
        mapping = mapping.root;
        attributeIndex = mappedIndex;
      }
    }
    if (!forMirrorResolution) {
      attributeIndex = (mapping.distance != 0 ? resolvedMirrors : resolvedRootMirrors)[attributeIndex];
    }
    if (attributeIndex == -1) {
      return null;
    }
    if (mapping.distance == 0) {
      Method attribute = mapping.methods.get(attributeIndex);
      Object result = valueExtractor.extract(attribute, rootAttributes);
      return result != null ? result : attribute.getDefaultValue();
    }
    return getValueFromMetaAnnotation(attributeIndex, forMirrorResolution);
  }

  private @Nullable Object getValueFromMetaAnnotation(int attributeIndex, boolean forMirrorResolution) {
    Object value = null;
    if (useMergedValues || forMirrorResolution) {
      value = mapping.getMappedAnnotationValue(attributeIndex, forMirrorResolution);
    }
    if (value == null) {
      Method attribute = mapping.methods.get(attributeIndex);
      value = AnnotationUtils.invokeAnnotationMethod(attribute, mapping.annotation);
    }
    return value;
  }

  private @Nullable Object getValueForMirrorResolution(Method attribute, @Nullable Object annotation) {
    int attributeIndex = mapping.methods.indexOf(attribute);
    boolean valueAttribute = VALUE.equals(attribute.getName());
    return getValue(attributeIndex, !valueAttribute, true);
  }

  @SuppressWarnings("unchecked")
  private <T> @Nullable T adapt(Method attribute, @Nullable Object value, Class<T> type) {
    if (value == null) {
      return null;
    }
    value = adaptForAttribute(attribute, value);
    type = getAdaptType(attribute, type);
    if (value instanceof Class && type == String.class) {
      value = ((Class<?>) value).getName();
    }
    else if (value instanceof String && type == Class.class) {
      try {
        value = ClassUtils.forName((String) value, getClassLoader());
      }
      catch (ClassNotFoundException | LinkageError ex) {
        throw new TypeNotPresentException((String) value, ex);
      }
    }
    else if (value instanceof Class[] && type == String[].class) {
      Class<?>[] classes = (Class<?>[]) value;
      String[] names = new String[classes.length];
      for (int i = 0; i < classes.length; i++) {
        names[i] = classes[i].getName();
      }
      value = names;
    }
    else if (value instanceof String[] names && type == Class[].class) {
      Class<?>[] classes = new Class<?>[names.length];
      ClassLoader classLoader = getClassLoader();
      for (int i = 0; i < names.length; i++) {
        try {
          classes[i] = ClassUtils.forName(names[i], classLoader);
        }
        catch (ClassNotFoundException | LinkageError ex) {
          throw new TypeNotPresentException(names[i], ex);
        }
      }
      value = classes;
    }
    else if (value instanceof MergedAnnotation<?> annotation && type.isAnnotation()) {
      value = annotation.synthesize();
    }
    else if (value instanceof MergedAnnotation<?>[] annotations
            && type.isArray() && type.getComponentType().isAnnotation()) {
      Object array = Array.newInstance(type.getComponentType(), annotations.length);
      for (int i = 0; i < annotations.length; i++) {
        Array.set(array, i, annotations[i].synthesize());
      }
      value = array;
    }

    // adapt array to single value
    if (ObjectUtils.isArray(value) && !type.isArray() && type == value.getClass().getComponentType()) {
      int length = Array.getLength(value);
      if (length == 1) {
        value = Array.get(value, 0);
      }
      else if (length == 0) {
        return null;
      }
      else {
        throw new IllegalArgumentException(
                "Unable to adapt value of type %s to %s cause incorrect array length: %d"
                        .formatted(ClassUtils.getCanonicalName(value.getClass()), ClassUtils.getCanonicalName(type), length));
      }
    }

    if (!ClassUtils.isAssignableValue(type, value)) {
      throw new IllegalArgumentException("Unable to adapt value of type %s to %s"
              .formatted(ClassUtils.getCanonicalName(value.getClass()), ClassUtils.getCanonicalName(type)));
    }
    return (T) value;
  }

  @SuppressWarnings("unchecked")
  private Object adaptForAttribute(Method attribute, Object value) {
    Class<?> attributeType = ClassUtils.resolvePrimitiveIfNecessary(attribute.getReturnType());
    if (attributeType.isArray() && !value.getClass().isArray()) {
      // adapt array to single value
      Object array = ClassUtils.isAssignable(attributeType.getComponentType(), value.getClass()) ?
              Array.newInstance(attributeType.getComponentType(), 1) :
              Array.newInstance(value.getClass(), 1);
      Array.set(array, 0, value);
      return adaptForAttribute(attribute, array);
    }
    if (attributeType.isAnnotation()) {
      return adaptToMergedAnnotation(value, (Class<? extends Annotation>) attributeType);
    }
    if (attributeType.isArray() && attributeType.getComponentType().isAnnotation()) {
      MergedAnnotation<?>[] result = new MergedAnnotation<?>[Array.getLength(value)];
      for (int i = 0; i < result.length; i++) {
        result[i] = adaptToMergedAnnotation(
                Array.get(value, i), (Class<? extends Annotation>) attributeType.getComponentType());
      }
      return result;
    }
    if ((attributeType == Class.class && value instanceof String)
            || (attributeType == Class[].class && value instanceof String[])
            || (attributeType == String.class && value instanceof Class)
            || (attributeType == String[].class && value instanceof Class[])) {
      return value;
    }
    if (attributeType.isArray() && isEmptyObjectArray(value)) {
      return emptyArray(attributeType.getComponentType());
    }
    if (!attributeType.isInstance(value)) {
      throw new IllegalStateException("Attribute '%s' in annotation %s should be compatible with %s but a %s value was returned"
              .formatted(attribute.getName(), ClassUtils.getCanonicalName(getType()),
                      ClassUtils.getCanonicalName(attributeType), ClassUtils.getCanonicalName(value.getClass())));
    }
    return value;
  }

  private boolean isEmptyObjectArray(Object value) {
    return value instanceof Object[] && ((Object[]) value).length == 0;
  }

  private Object emptyArray(Class<?> componentType) {
    Object result = EMPTY_ARRAYS.get(componentType);
    if (result == null) {
      result = Array.newInstance(componentType, 0);
    }
    return result;
  }

  private MergedAnnotation<?> adaptToMergedAnnotation(Object value, Class<? extends Annotation> annotationType) {
    if (value instanceof MergedAnnotation) {
      return (MergedAnnotation<?>) value;
    }
    AnnotationTypeMapping mapping = AnnotationTypeMappings.forAnnotationType(annotationType).get(0);
    return new TypeMappedAnnotation<>(
            mapping, null, source, value, getValueExtractor(value), aggregateIndex);
  }

  private ValueExtractor getValueExtractor(Object value) {
    if (value instanceof Annotation) {
      return AnnotationUtils::invokeAnnotationMethod;
    }
    if (value instanceof Map) {
      return TypeMappedAnnotation::extractFromMap;
    }
    return valueExtractor;
  }

  @SuppressWarnings("unchecked")
  private <T> Class<T> getAdaptType(Method attribute, Class<T> type) {
    if (type != Object.class) {
      return type;
    }
    Class<?> attributeType = attribute.getReturnType();
    if (attributeType.isAnnotation()) {
      return (Class<T>) MergedAnnotation.class;
    }
    if (attributeType.isArray() && attributeType.getComponentType().isAnnotation()) {
      return (Class<T>) MergedAnnotation[].class;
    }
    return (Class<T>) ClassUtils.resolvePrimitiveIfNecessary(attributeType);
  }

  private int getAttributeIndex(String attributeName, boolean required) {
    Assert.hasText(attributeName, "Attribute name is required");
    int attributeIndex = isFiltered(attributeName) ? -1 : mapping.methods.indexOf(attributeName);
    if (attributeIndex == -1 && required) {
      throw new NoSuchElementException("No attribute named '%s' present in merged annotation %s"
              .formatted(attributeName, ClassUtils.getCanonicalName(getType())));
    }
    return attributeIndex;
  }

  private boolean isFiltered(String attributeName) {
    if (attributeFilter != null) {
      return !attributeFilter.test(attributeName);
    }
    return false;
  }

  private @Nullable ClassLoader getClassLoader() {
    if (classLoader != null) {
      return classLoader;
    }
    if (source != null) {
      if (source instanceof Class) {
        return ((Class<?>) source).getClassLoader();
      }
      if (source instanceof Member) {
        return ((Member) source).getDeclaringClass().getClassLoader();
      }
    }
    return null;
  }

  static <A extends Annotation> TypeMappedAnnotation<A> from(@Nullable Object source, A annotation) {
    Assert.notNull(annotation, "Annotation is required");
    AnnotationTypeMappings mappings = AnnotationTypeMappings.forAnnotationType(annotation.annotationType());
    return new TypeMappedAnnotation<>(mappings.get(0), null, source,
            annotation, AnnotationUtils::invokeAnnotationMethod, 0);
  }

  static <A extends Annotation> MergedAnnotation<A> of(
          @Nullable ClassLoader classLoader, @Nullable Object source,
          Class<A> annotationType, @Nullable Map<String, ?> attributes) {

    Assert.notNull(annotationType, "Annotation type is required");
    AnnotationTypeMappings mappings = AnnotationTypeMappings.forAnnotationType(annotationType);
    return new TypeMappedAnnotation<>(
            mappings.get(0), classLoader, source, attributes, TypeMappedAnnotation::extractFromMap, 0);
  }

  static <A extends Annotation> @Nullable TypeMappedAnnotation<A> createIfPossible(
          AnnotationTypeMapping mapping, MergedAnnotation<?> annotation, IntrospectionFailureLogger logger) {

    if (annotation instanceof TypeMappedAnnotation<?> typeMapped) {
      return createIfPossible(
              mapping, typeMapped.source, typeMapped.rootAttributes,
              typeMapped.valueExtractor, typeMapped.aggregateIndex, logger);
    }
    return createIfPossible(
            mapping, annotation.getSource(), annotation.synthesize(), annotation.getAggregateIndex(), logger);
  }

  static <A extends Annotation> @Nullable TypeMappedAnnotation<A> createIfPossible(
          AnnotationTypeMapping mapping, @Nullable Object source, Annotation annotation,
          int aggregateIndex, IntrospectionFailureLogger logger) {

    return createIfPossible(
            mapping, source, annotation, AnnotationUtils::invokeAnnotationMethod, aggregateIndex, logger);
  }

  private static <A extends Annotation> @Nullable TypeMappedAnnotation<A> createIfPossible(
          AnnotationTypeMapping mapping, @Nullable Object source, @Nullable Object rootAttribute,
          ValueExtractor valueExtractor, int aggregateIndex, IntrospectionFailureLogger logger) {

    try {
      return new TypeMappedAnnotation<>(
              mapping, null, source, rootAttribute, valueExtractor, aggregateIndex);
    }
    catch (Exception ex) {
      AnnotationUtils.rethrowAnnotationConfigurationException(ex);
      if (logger.isEnabled()) {
        String type = ClassUtils.getCanonicalName(mapping.annotationType);
        String item = (mapping.distance == 0 ? "annotation " + type :
                "meta-annotation %s from %s".formatted(type, ClassUtils.getCanonicalName(mapping.root.annotationType)));
        logger.log("Failed to introspect " + item, source, ex);
      }
      return null;
    }
  }

  @SuppressWarnings("unchecked")
  static @Nullable Object extractFromMap(Method attribute, @Nullable Object map) {
    return map != null ? ((Map<String, ?>) map).get(attribute.getName()) : null;
  }

}
