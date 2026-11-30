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
import java.lang.reflect.AnnotatedElement;
import java.lang.reflect.Member;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.util.Arrays;
import java.util.function.Predicate;

import infra.core.BridgeMethodResolver;
import infra.core.Ordered;
import infra.core.ResolvableType;
import infra.core.annotation.MergedAnnotations.Search;
import infra.core.annotation.MergedAnnotations.SearchStrategy;
import infra.lang.Constant;
import infra.util.ConcurrentReferenceHashMap;
import infra.util.ObjectUtils;
import infra.util.ReflectionUtils;

/**
 * Scanner to search for relevant annotations in the annotation hierarchy of an
 * {@link AnnotatedElement}.
 *
 * @author Phillip Webb
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see AnnotationsProcessor
 * @since 1.0
 */
abstract class AnnotationsScanner {

  private static final ConcurrentReferenceHashMap<AnnotatedElement, Annotation[]>
          declaredAnnotationCache = new ConcurrentReferenceHashMap<>(256);

  private static final ConcurrentReferenceHashMap<Class<?>, Method[]>
          baseTypeMethodsCache = new ConcurrentReferenceHashMap<>(256);

  private AnnotationsScanner() {

  }

  /**
   * Scan the hierarchy of the specified element for relevant annotations and
   * call the processor as required.
   *
   * @param context an optional context object that will be passed back to the
   * processor
   * @param source the source element to scan
   * @param searchStrategy the search strategy to use
   * @param searchEnclosingClass a predicate which evaluates to {@code true}
   * if a search should be performed on the enclosing class of the class
   * supplied to the predicate
   * @param processor the processor that receives the annotations
   * @return the result of {@link AnnotationsProcessor#finish(Object)}
   */
  @Nullable
  static <C, R> R scan(C context, AnnotatedElement source, SearchStrategy searchStrategy,
          Predicate<Class<?>> searchEnclosingClass, AnnotationsProcessor<C, R> processor) {

    R result = process(context, source, searchStrategy, searchEnclosingClass, processor);
    return processor.finish(result);
  }

  @Nullable
  private static <C, R> R process(C context, AnnotatedElement source, SearchStrategy searchStrategy,
          Predicate<Class<?>> searchEnclosingClass, AnnotationsProcessor<C, R> processor) {

    if (source instanceof Class<?> clazz) {
      return processClass(context, clazz, searchStrategy, searchEnclosingClass, processor);
    }
    if (source instanceof Method method) {
      return processMethod(context, method, searchStrategy, processor);
    }
    return processElement(context, source, processor);
  }

  @Nullable
  private static <C, R> R processClass(C context, Class<?> source, SearchStrategy searchStrategy,
          Predicate<Class<?>> searchEnclosingClass, AnnotationsProcessor<C, R> processor) {

    return switch (searchStrategy) {
      case DIRECT -> processElement(context, source, processor);
      case INHERITED_ANNOTATIONS -> processClassInheritedAnnotations(context, source, processor);
      case SUPERCLASS -> processClassHierarchy(context, source, processor, false, Search.never);
      case TYPE_HIERARCHY -> processClassHierarchy(context, source, processor, true, searchEnclosingClass);
    };
  }

  @Nullable
  @SuppressWarnings("NullAway")
  private static <C, R> R processClassInheritedAnnotations(C context, Class<?> source, AnnotationsProcessor<C, R> processor) {
    try {
      if (isWithoutHierarchy(source, Search.never)) {
        return processElement(context, source, processor);
      }
      @Nullable Annotation[] relevant = null;
      int remaining = Integer.MAX_VALUE;
      int aggregateIndex = 0;
      Class<?> root = source;
      while (source != null && source != Object.class && remaining > 0 && !hasPlainJavaAnnotationsOnly(source)) {
        R result = processor.doWithAggregate(context, aggregateIndex);
        if (result != null) {
          return result;
        }
        @Nullable Annotation[] declaredAnns = getDeclaredAnnotations(source, true);
        if (declaredAnns.length > 0) {
          if (relevant == null) {
            relevant = root.getAnnotations();
            remaining = relevant.length;
          }
          for (int i = 0; i < declaredAnns.length; i++) {
            if (declaredAnns[i] != null) {
              boolean isRelevant = false;
              for (int relevantIndex = 0; relevantIndex < relevant.length; relevantIndex++) {
                //noinspection DataFlowIssue
                if (relevant[relevantIndex] != null &&
                        declaredAnns[i].annotationType() == relevant[relevantIndex].annotationType()) {
                  isRelevant = true;
                  relevant[relevantIndex] = null;
                  remaining--;
                  break;
                }
              }
              if (!isRelevant) {
                declaredAnns[i] = null;
              }
            }
          }
        }
        result = processor.doWithAnnotations(context, aggregateIndex, source, declaredAnns);
        if (result != null) {
          return result;
        }
        source = source.getSuperclass();
        aggregateIndex++;
      }
    }
    catch (Throwable ex) {
      AnnotationUtils.handleIntrospectionFailure(source, ex);
    }
    return null;
  }

  @Nullable
  private static <C, R> R processClassHierarchy(C context, Class<?> source,
          AnnotationsProcessor<C, R> processor, boolean includeInterfaces, Predicate<Class<?>> searchEnclosingClass) {

    return processClassHierarchy(context, new int[] { 0 }, source, processor, includeInterfaces, searchEnclosingClass);
  }

  @Nullable
  @SuppressWarnings("NullAway")
  private static <C, R> R processClassHierarchy(C context, int[] aggregateIndex, Class<?> source,
          AnnotationsProcessor<C, R> processor, boolean includeInterfaces, Predicate<Class<?>> searchEnclosingClass) {

    try {
      R result = processor.doWithAggregate(context, aggregateIndex[0]);
      if (result != null) {
        return result;
      }
      if (hasPlainJavaAnnotationsOnly(source)) {
        return null;
      }
      @Nullable Annotation[] annotations = getDeclaredAnnotations(source, false);
      result = processor.doWithAnnotations(context, aggregateIndex[0], source, annotations);
      if (result != null) {
        return result;
      }
      aggregateIndex[0]++;
      if (includeInterfaces) {
        for (Class<?> interfaceType : source.getInterfaces()) {
          R interfacesResult = processClassHierarchy(context, aggregateIndex,
                  interfaceType, processor, true, searchEnclosingClass);
          if (interfacesResult != null) {
            return interfacesResult;
          }
        }
      }
      Class<?> superclass = source.getSuperclass();
      if (superclass != Object.class && superclass != null) {
        R superclassResult = processClassHierarchy(context, aggregateIndex,
                superclass, processor, includeInterfaces, searchEnclosingClass);
        if (superclassResult != null) {
          return superclassResult;
        }
      }
      if (searchEnclosingClass.test(source)) {
        // Since merely attempting to load the enclosing class may result in
        // automatic loading of sibling nested classes that in turn results
        // in an exception such as NoClassDefFoundError, we wrap the following
        // in its own dedicated try-catch block in order not to preemptively
        // halt the annotation scanning process.
        try {
          Class<?> enclosingClass = source.getEnclosingClass();
          if (enclosingClass != null) {
            R enclosingResult = processClassHierarchy(context, aggregateIndex,
                    enclosingClass, processor, includeInterfaces, searchEnclosingClass);
            if (enclosingResult != null) {
              return enclosingResult;
            }
          }
        }
        catch (Throwable ex) {
          AnnotationUtils.handleIntrospectionFailure(source, ex);
        }
      }
    }
    catch (Throwable ex) {
      AnnotationUtils.handleIntrospectionFailure(source, ex);
    }
    return null;
  }

  @Nullable
  private static <C, R> R processMethod(C context, Method source,
          SearchStrategy searchStrategy, AnnotationsProcessor<C, R> processor) {

    return switch (searchStrategy) {
      case DIRECT, INHERITED_ANNOTATIONS -> processMethodInheritedAnnotations(context, source, processor);
      case SUPERCLASS -> processMethodHierarchy(context, new int[] { 0 }, source.getDeclaringClass(),
              processor, source, false);
      case TYPE_HIERARCHY -> processMethodHierarchy(context, new int[] { 0 }, source.getDeclaringClass(),
              processor, source, true);
    };
  }

  @Nullable
  private static <C, R> R processMethodInheritedAnnotations(C context, Method source, AnnotationsProcessor<C, R> processor) {

    try {
      R result = processor.doWithAggregate(context, 0);
      return (result != null ? result :
              processMethodAnnotations(context, 0, source, processor));
    }
    catch (Throwable ex) {
      AnnotationUtils.handleIntrospectionFailure(source, ex);
    }
    return null;
  }

  @Nullable
  private static <C, R> R processMethodHierarchy(C context, int[] aggregateIndex,
          Class<?> sourceClass, AnnotationsProcessor<C, R> processor, Method rootMethod, boolean includeInterfaces) {

    try {
      R result = processor.doWithAggregate(context, aggregateIndex[0]);
      if (result != null) {
        return result;
      }
      if (hasPlainJavaAnnotationsOnly(sourceClass)) {
        return null;
      }
      boolean calledProcessor = false;
      if (sourceClass == rootMethod.getDeclaringClass()) {
        result = processMethodAnnotations(context, aggregateIndex[0], rootMethod, processor);
        calledProcessor = true;
        if (result != null) {
          return result;
        }
      }
      else {
        for (Method candidateMethod : getBaseTypeMethods(sourceClass)) {
          if (candidateMethod != null && isOverride(rootMethod, candidateMethod)) {
            result = processMethodAnnotations(context, aggregateIndex[0], candidateMethod, processor);
            calledProcessor = true;
            if (result != null) {
              return result;
            }
          }
        }
      }
      if (Modifier.isPrivate(rootMethod.getModifiers()) || Modifier.isStatic(rootMethod.getModifiers())) {
        return null;
      }
      if (calledProcessor) {
        aggregateIndex[0]++;
      }
      if (includeInterfaces) {
        for (Class<?> interfaceType : sourceClass.getInterfaces()) {
          R interfacesResult = processMethodHierarchy(context, aggregateIndex,
                  interfaceType, processor, rootMethod, true);
          if (interfacesResult != null) {
            return interfacesResult;
          }
        }
      }
      Class<?> superclass = sourceClass.getSuperclass();
      if (superclass != Object.class && superclass != null) {
        R superclassResult = processMethodHierarchy(context, aggregateIndex,
                superclass, processor, rootMethod, includeInterfaces);
        if (superclassResult != null) {
          return superclassResult;
        }
      }
    }
    catch (Throwable ex) {
      AnnotationUtils.handleIntrospectionFailure(rootMethod, ex);
    }
    return null;
  }

  @Nullable
  @SuppressWarnings("NullAway")
  private static Method[] getBaseTypeMethods(Class<?> baseType) {
    if (baseType == Object.class || hasPlainJavaAnnotationsOnly(baseType)) {
      return Constant.EMPTY_METHODS;
    }

    @Nullable Method[] methods = baseTypeMethodsCache.get(baseType);
    if (methods == null) {
      methods = ReflectionUtils.getDeclaredMethods(baseType);
      int cleared = 0;
      for (int i = 0; i < methods.length; i++) {
        //noinspection DataFlowIssue
        if (Modifier.isPrivate(methods[i].getModifiers())
                || hasPlainJavaAnnotationsOnly(methods[i])
                || getDeclaredAnnotations(methods[i], false).length == 0) {
          methods[i] = null;
          cleared++;
        }
      }
      if (cleared == methods.length) {
        methods = Constant.EMPTY_METHODS;
      }
      baseTypeMethodsCache.put(baseType, methods);
    }
    return methods;
  }

  /**
   * Determine if the supplied root method overrides the supplied candidate
   * method declared in a supertype of the root method's declaring class.
   * <p>Static methods never override or get overridden, and private candidate
   * methods cannot be overridden. A package-private candidate method can only
   * be overridden by a method declared in the same package or transitively via
   * a {@code public} or {@code protected} overriding method declared in an
   * intermediate superclass in that package (see JLS §8.4.8.1). Generic
   * parameter types of the candidate method are resolved against the root
   * method's declaring class.
   *
   * @param rootMethod the potentially overriding method
   * @param candidateMethod the potentially overridden method
   * @return {@code true} if the root method overrides the candidate method
   */
  static boolean isOverride(Method rootMethod, Method candidateMethod) {
    return !Modifier.isPrivate(candidateMethod.getModifiers())
            && !Modifier.isStatic(rootMethod.getModifiers())
            && !Modifier.isStatic(candidateMethod.getModifiers())
            && candidateMethod.getParameterCount() == rootMethod.getParameterCount()
            && candidateMethod.getName().equals(rootMethod.getName())
            && hasSameParameterTypes(rootMethod, candidateMethod)
            && isOverridable(rootMethod, candidateMethod);
  }

  private static boolean isOverridable(Method rootMethod, Method candidateMethod) {
    if (Modifier.isPublic(candidateMethod.getModifiers()) || Modifier.isProtected(candidateMethod.getModifiers())) {
      return true;
    }
    Class<?> rootClass = rootMethod.getDeclaringClass();
    Class<?> candidateClass = candidateMethod.getDeclaringClass();
    String packageName = candidateClass.getPackageName();
    if (rootClass.getPackageName().equals(packageName)) {
      return true;
    }
    for (Class<?> type = rootClass.getSuperclass(); type != null && type != candidateClass;
         type = type.getSuperclass()) {
      if (type.getPackageName().equals(packageName)) {
        for (Method method : type.getDeclaredMethods()) {
          int modifiers = method.getModifiers();
          if ((Modifier.isPublic(modifiers) || Modifier.isProtected(modifiers))
                  && !Modifier.isStatic(modifiers)
                  && method.getParameterCount() == rootMethod.getParameterCount()
                  && method.getName().equals(rootMethod.getName())
                  && hasSameParameterTypes(rootMethod, method)) {
            return true;
          }
        }
      }
    }
    return false;
  }

  private static boolean hasSameParameterTypes(Method rootMethod, Method candidateMethod) {
    Class<?>[] rootParameterTypes = rootMethod.getParameterTypes();
    Class<?>[] candidateParameterTypes = candidateMethod.getParameterTypes();
    if (Arrays.equals(candidateParameterTypes, rootParameterTypes)) {
      return true;
    }
    return hasSameGenericTypeParameters(rootMethod, candidateMethod, rootParameterTypes);
  }

  private static boolean hasSameGenericTypeParameters(Method rootMethod, Method candidateMethod, Class<?>[] rootParameterTypes) {
    Class<?> rootDeclaringClass = rootMethod.getDeclaringClass();
    Class<?> candidateDeclaringClass = candidateMethod.getDeclaringClass();
    if (!candidateDeclaringClass.isAssignableFrom(rootDeclaringClass)) {
      return false;
    }
    for (int i = 0; i < rootParameterTypes.length; i++) {
      Class<?> resolvedParameterType = ResolvableType.forMethodParameter(candidateMethod, i, rootDeclaringClass).toClass();
      if (rootParameterTypes[i] != resolvedParameterType) {
        return false;
      }
    }
    return true;
  }

  @Nullable
  @SuppressWarnings("NullAway")
  private static <C, R> R processMethodAnnotations(C context, int aggregateIndex, Method source, AnnotationsProcessor<C, R> processor) {

    @Nullable Annotation[] annotations = getDeclaredAnnotations(source, false);
    R result = processor.doWithAnnotations(context, aggregateIndex, source, annotations);
    if (result != null) {
      return result;
    }
    Method bridgedMethod = BridgeMethodResolver.findBridgedMethod(source);
    if (bridgedMethod != source) {
      @Nullable Annotation[] bridgedAnnotations = getDeclaredAnnotations(bridgedMethod, true);
      for (int i = 0; i < bridgedAnnotations.length; i++) {
        if (ObjectUtils.containsElement(annotations, bridgedAnnotations[i])) {
          bridgedAnnotations[i] = null;
        }
      }
      return processor.doWithAnnotations(context, aggregateIndex, source, bridgedAnnotations);
    }
    return null;
  }

  @Nullable
  @SuppressWarnings("NullAway")
  private static <C, R> R processElement(C context, AnnotatedElement source, AnnotationsProcessor<C, R> processor) {

    try {
      R result = processor.doWithAggregate(context, 0);
      return (result != null ? result : processor.doWithAnnotations(
              context, 0, source, getDeclaredAnnotations(source, false)));
    }
    catch (Throwable ex) {
      AnnotationUtils.handleIntrospectionFailure(source, ex);
    }
    return null;
  }

  @SuppressWarnings("unchecked")
  @Nullable
  static <A extends Annotation> A getDeclaredAnnotation(AnnotatedElement source, Class<A> annotationType) {
    @Nullable Annotation[] annotations = getDeclaredAnnotations(source, false);
    for (Annotation annotation : annotations) {
      if (annotation != null && annotationType == annotation.annotationType()) {
        return (A) annotation;
      }
    }
    return null;
  }

  @SuppressWarnings("NullAway") // Dataflow analysis limitation
  static @Nullable Annotation[] getDeclaredAnnotations(AnnotatedElement source, boolean defensive) {
    boolean cached = false;
    @Nullable Annotation[] annotations = declaredAnnotationCache.get(source);
    if (annotations != null) {
      cached = true;
    }
    else {
      annotations = source.getDeclaredAnnotations();
      if (annotations.length != 0) {
        boolean allIgnored = true;
        for (int i = 0; i < annotations.length; i++) {
          Annotation annotation = annotations[i];
          //noinspection DataFlowIssue
          if (isIgnorable(annotation.annotationType()) ||
                  !AttributeMethods.forAnnotationType(annotation.annotationType()).canLoad(annotation, source)) {
            annotations[i] = null;
          }
          else {
            allIgnored = false;
          }
        }
        annotations = allIgnored ? Constant.EMPTY_ANNOTATIONS : annotations;
        if (source instanceof Class || source instanceof Member) {
          //noinspection NullableProblems
          declaredAnnotationCache.put(source, annotations);
          cached = true;
        }
      }
    }
    if (!defensive || annotations.length == 0 || !cached) {
      return annotations;
    }
    return annotations.clone();
  }

  private static boolean isIgnorable(Class<?> annotationType) {
    return AnnotationFilter.PLAIN.matches(annotationType);
  }

  static boolean isKnownEmpty(AnnotatedElement source, SearchStrategy searchStrategy, Predicate<Class<?>> searchEnclosingClass) {
    if (hasPlainJavaAnnotationsOnly(source)) {
      return true;
    }
    if (searchStrategy == SearchStrategy.DIRECT || isWithoutHierarchy(source, searchEnclosingClass)) {
      if (source instanceof Method method && method.isBridge()) {
        return false;
      }
      return getDeclaredAnnotations(source, false).length == 0;
    }
    return false;
  }

  static boolean hasPlainJavaAnnotationsOnly(@Nullable Object annotatedElement) {
    if (annotatedElement instanceof Class<?> clazz) {
      return hasPlainJavaAnnotationsOnly(clazz);
    }
    else if (annotatedElement instanceof Member member) {
      return hasPlainJavaAnnotationsOnly(member.getDeclaringClass());
    }
    else {
      return false;
    }
  }

  static boolean hasPlainJavaAnnotationsOnly(Class<?> type) {
    return type.getName().startsWith("java.") || type == Ordered.class;
  }

  private static boolean isWithoutHierarchy(AnnotatedElement source, Predicate<Class<?>> searchEnclosingClass) {
    if (source == Object.class) {
      return true;
    }

    if (source instanceof Class<?> sourceClass) {
      boolean noSuperTypes = sourceClass.getSuperclass() == Object.class && sourceClass.getInterfaces().length == 0;
      return searchEnclosingClass.test(sourceClass)
              ? noSuperTypes && sourceClass.getEnclosingClass() == null
              : noSuperTypes;
    }
    if (source instanceof Method sourceMethod) {
      return Modifier.isPrivate(sourceMethod.getModifiers())
              || isWithoutHierarchy(sourceMethod.getDeclaringClass(), searchEnclosingClass);
    }
    return true;
  }

  static void clearCache() {
    declaredAnnotationCache.clear();
    baseTypeMethodsCache.clear();
  }

}
