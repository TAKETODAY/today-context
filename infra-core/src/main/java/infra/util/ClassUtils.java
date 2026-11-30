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

package infra.util;

import org.jspecify.annotations.Nullable;

import java.io.Closeable;
import java.io.Externalizable;
import java.io.File;
import java.io.Serializable;
import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Proxy;
import java.math.BigDecimal;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.URI;
import java.net.URL;
import java.nio.charset.Charset;
import java.nio.file.Path;
import java.time.ZoneId;
import java.time.temporal.Temporal;
import java.util.Arrays;
import java.util.Collection;
import java.util.Collections;
import java.util.Currency;
import java.util.Date;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.StringJoiner;
import java.util.TimeZone;
import java.util.UUID;
import java.util.regex.Pattern;

import infra.core.io.ClassPathResource;
import infra.lang.Constant;
import infra.lang.Contract;

import static infra.util.StringUtils.prependLeadingSlash;

/**
 * Miscellaneous {@code java.lang.Class} utility methods.
 *
 * @author Juergen Hoeller
 * @author Keith Donald
 * @author Rob Harrop
 * @author Sam Brannen
 * @author TODAY
 * @see TypeUtils
 * @see ReflectionUtils
 * @since 1.0
 */
public abstract class ClassUtils {

  /** The CGLIB class separator: {@code "$$"}. */
  public static final String CGLIB_CLASS_SEPARATOR = "$$";

  /** The nested class separator character: {@code '$'}. */
  private static final char NESTED_CLASS_SEPARATOR = '$';

  public static final char INNER_CLASS_SEPARATOR = '$';

  /** Suffix for array class names: {@code "[]"}. */
  public static final String ARRAY_SUFFIX = "[]";

  public static final String CLASS_FILE_SUFFIX = ".class";

  /**
   * The ".package-info" suffix for package class names.
   *
   */
  public static final String PACKAGE_INFO_SUFFIX = ".package-info";

  private static final HashSet<Class<?>> primitiveTypes;

  /**
   * Map with primitive wrapper type as key and corresponding primitive
   * type as value, for example: Integer.class -> int.class.
   */
  private static final IdentityHashMap<Class<?>, Class<?>> primitiveWrapperTypeMap = new IdentityHashMap<>(9);

  /**
   * Map with primitive type as key and corresponding wrapper
   * type as value, for example: int.class -> Integer.class.
   */
  private static final IdentityHashMap<Class<?>, Class<?>> primitiveTypeToWrapperMap = new IdentityHashMap<>(9);
  /**
   * Map with primitive type name as key and corresponding primitive
   * type as value, for example: "int" -> "int.class".
   */
  private static final HashMap<String, Class<?>> primitiveTypeNameMap = new HashMap<>(32);

  /**
   * Map with common Java language class name as key and corresponding Class as value.
   * Primarily for efficient deserialization of remote invocations.
   */
  private static final HashMap<String, Class<?>> commonClassCache = new HashMap<>(64);

  /**
   * Common Java language interfaces which are supposed to be ignored
   * when searching for 'primary' user-level interfaces.
   */
  private static final Set<Class<?>> javaLanguageInterfaces;

  static {
    primitiveWrapperTypeMap.put(Boolean.class, boolean.class);
    primitiveWrapperTypeMap.put(Byte.class, byte.class);
    primitiveWrapperTypeMap.put(Character.class, char.class);
    primitiveWrapperTypeMap.put(Double.class, double.class);
    primitiveWrapperTypeMap.put(Float.class, float.class);
    primitiveWrapperTypeMap.put(Integer.class, int.class);
    primitiveWrapperTypeMap.put(Long.class, long.class);
    primitiveWrapperTypeMap.put(Short.class, short.class);
    primitiveWrapperTypeMap.put(Void.class, void.class);

    // Map entry iteration is less expensive to initialize than forEach with lambdas
    for (Map.Entry<Class<?>, Class<?>> entry : primitiveWrapperTypeMap.entrySet()) {
      primitiveTypeToWrapperMap.put(entry.getValue(), entry.getKey());
      registerCommonClasses(entry.getKey());
    }

    Set<Class<?>> primitives = new HashSet<>(32);
    primitives.addAll(primitiveWrapperTypeMap.values());
    Collections.addAll(primitives, boolean[].class, byte[].class, char[].class,
            double[].class, float[].class, int[].class, long[].class, short[].class);
    for (Class<?> primitiveType : primitives) {
      primitiveTypeNameMap.put(primitiveType.getName(), primitiveType);
    }

    registerCommonClasses(Boolean[].class, Byte[].class, Character[].class, Double[].class,
            Float[].class, Integer[].class, Long[].class, Short[].class);
    registerCommonClasses(Number.class, Number[].class, String.class, String[].class,
            Class.class, Class[].class, Object.class, Object[].class);
    registerCommonClasses(Throwable.class, Exception.class, RuntimeException.class,
            Error.class, StackTraceElement.class, StackTraceElement[].class);
    registerCommonClasses(Enum.class, Iterable.class, Iterator.class, Enumeration.class,
            Collection.class, List.class, Set.class, Map.class, Map.Entry.class, Optional.class);

    Class<?>[] javaLanguageInterfaceArray = {
            Serializable.class, Externalizable.class, Closeable.class,
            AutoCloseable.class, Cloneable.class, Comparable.class
    };
    registerCommonClasses(javaLanguageInterfaceArray);
    javaLanguageInterfaces = Set.of(javaLanguageInterfaceArray);

    // Map primitive types
    // -------------------------------------------

    primitives.add(void.class);
    primitives.add(String.class);
    primitives.add(Byte.class);
    primitives.add(Short.class);
    primitives.add(Character.class);
    primitives.add(Integer.class);
    primitives.add(Long.class);
    primitives.add(Float.class);
    primitives.add(Double.class);
    primitives.add(Boolean.class);
    primitives.add(Date.class);
    primitives.add(Class.class);
    primitives.add(BigInteger.class);
    primitives.add(BigDecimal.class);

    primitives.add(URI.class);
    primitives.add(URL.class);
    primitives.add(Enum.class);
    primitives.add(Locale.class);
    primitives.add(Number.class);
    primitives.add(Temporal.class);
    primitives.add(CharSequence.class);

    primitiveTypes = new HashSet<>(primitives);
  }

  /**
   * Register the given common classes with the ClassUtils cache.
   */
  private static void registerCommonClasses(Class<?>... commonClasses) {
    for (Class<?> clazz : commonClasses) {
      commonClassCache.put(clazz.getName(), clazz);
    }
  }

  /**
   * Return the default ClassLoader to use: typically the thread context
   * ClassLoader, if available; the ClassLoader that loaded the ClassUtils
   * class will be used as fallback.
   * <p>Call this method if you intend to use the thread context ClassLoader
   * in a scenario where you clearly prefer a non-null ClassLoader reference:
   * for example, for class path resource loading (but not necessarily for
   * {@code Class.forName}, which accepts a {@code null} ClassLoader
   * reference as well).
   *
   * @return the default ClassLoader (only {@code null} if even the system
   * ClassLoader isn't accessible)
   * @see Thread#getContextClassLoader()
   * @see ClassLoader#getSystemClassLoader()
   */
  public static @Nullable ClassLoader getDefaultClassLoader() {
    ClassLoader cl = null;
    try {
      cl = Thread.currentThread().getContextClassLoader();
    }
    catch (Throwable ex) {
      // Cannot access thread context ClassLoader - falling back...
    }
    if (cl == null) {
      // No thread context class loader -> use class loader of this class.
      cl = ClassUtils.class.getClassLoader();
      if (cl == null) {
        // getClassLoader() returning null indicates the bootstrap ClassLoader
        try {
          cl = ClassLoader.getSystemClassLoader();
        }
        catch (Throwable ex) {
          // Cannot access system ClassLoader - oh well, maybe the caller can live with null...
        }
      }
    }
    return cl;
  }

  /**
   * Override the thread context ClassLoader with the environment's bean ClassLoader
   * if necessary, i.e. if the bean ClassLoader is not equivalent to the thread
   * context ClassLoader already.
   *
   * @param classLoaderToUse the actual ClassLoader to use for the thread context
   * @return the original thread context ClassLoader, or {@code null} if not overridden
   */
  public static @Nullable ClassLoader overrideThreadContextClassLoader(@Nullable ClassLoader classLoaderToUse) {
    Thread currentThread = Thread.currentThread();
    ClassLoader threadContextClassLoader = currentThread.getContextClassLoader();
    if (classLoaderToUse != null && !classLoaderToUse.equals(threadContextClassLoader)) {
      currentThread.setContextClassLoader(classLoaderToUse);
      return threadContextClassLoader;
    }
    else {
      return null;
    }
  }

  /**
   * Determine whether the {@link Class} identified by the supplied name is present
   * and can be loaded. Will return {@code false} if either the class or
   * one of its dependencies is not present or cannot be loaded.
   * <p> use default class loader
   *
   * @param className the name of the class to check
   * @return whether the specified class is present (including all of its
   * superclasses and interfaces)
   * @throws IllegalStateException if the corresponding class is resolvable but
   * there was a readability mismatch in the inheritance hierarchy of the class
   * (typically a missing dependency declaration in a Jigsaw module definition
   * for a superclass or interface implemented by the class to be checked here)
   */
  public static boolean isPresent(String className) {
    return isPresent(className, (ClassLoader) null);
  }

  /**
   * Determine whether the {@link Class} identified by the supplied name is present
   * and can be loaded. Will return {@code false} if either the class or
   * one of its dependencies is not present or cannot be loaded.
   *
   * @param className the name of the class to check
   * @param classLoader the class loader to use
   * (may be {@code null} which indicates the default class loader)
   * @return whether the specified class is present (including all of its
   * superclasses and interfaces)
   * @throws IllegalStateException if the corresponding class is resolvable but
   * there was a readability mismatch in the inheritance hierarchy of the class
   * (typically a missing dependency declaration in a Jigsaw module definition
   * for a superclass or interface implemented by the class to be checked here)
   */
  public static boolean isPresent(String className, @Nullable ClassLoader classLoader) {
    try {
      forName(className, classLoader);
      return true;
    }
    catch (IllegalAccessError err) {
      throw new IllegalStateException(
              "Readability mismatch in inheritance hierarchy of class [%s]: %s".formatted(className, err.getMessage()), err);
    }
    catch (Throwable ex) {
      // Typically, ClassNotFoundException or NoClassDefFoundError...
      return false;
    }
  }

  /**
   * Determine whether the {@link Class} identified by the supplied name is present
   * and can be loaded. Will return {@code false} if either the class or
   * one of its dependencies is not present or cannot be loaded.
   *
   * @param className the name of the class to check
   * @param loaderSource use same class loader from loaderSource to use
   * (may be {@code null} which indicates the default class loader)
   * @return whether the specified class is present (including all of its
   * superclasses and interfaces)
   * @throws IllegalStateException if the corresponding class is resolvable but
   * there was a readability mismatch in the inheritance hierarchy of the class
   * (typically a missing dependency declaration in a Jigsaw module definition
   * for a superclass or interface implemented by the class to be checked here)
   */
  public static boolean isPresent(String className, Class<?> loaderSource) {
    return isPresent(className, loaderSource.getClassLoader());
  }

  /**
   * Resolve the given class name as primitive class, if appropriate,
   * according to the JVM's naming rules for primitive classes.
   * <p>Also supports the JVM's internal class names for primitive arrays.
   * Does <i>not</i> support the "[]" suffix notation for primitive arrays;
   * this is only supported by {@link #forName(String, ClassLoader)}.
   *
   * @param name the name of the potentially primitive class
   * @return the primitive class, or {@code null} if the name does not denote
   * a primitive class or primitive array class
   */
  @Contract("null -> null")
  public static @Nullable Class<?> resolvePrimitiveClassName(@Nullable String name) {
    // Most class names will be quite long, considering that they
    // SHOULD sit in a package, so a length check is worthwhile.
    if (name != null && name.length() <= 8) {
      // Could be a primitive - likely.
      return primitiveTypeNameMap.get(name);
    }
    return null;
  }

  /**
   * Replacement for {@code Class.forName()} that also returns Class instances
   * for primitives (e.g. "int") and array class names (e.g. "String[]").
   * Furthermore, it is also capable of resolving nested class names in Java source
   * style (e.g. "java.lang.Thread.State" instead of "java.lang.Thread$State").
   *
   * @param name the name of the Class
   * @param classLoader the class loader to use (may be {@code null},
   * which indicates the default class loader)
   * @return a class instance for the supplied name
   * @throws ClassNotFoundException if the class was not found
   * @throws LinkageError if the class file could not be loaded
   * @see Class#forName(String, boolean, ClassLoader)
   */
  @SuppressWarnings("unchecked")
  public static <T> Class<T> forName(String name, @Nullable ClassLoader classLoader) throws ClassNotFoundException, LinkageError {
    Assert.notNull(name, "Name is required");
    return (Class<T>) doForName(name, classLoader);
  }

  private static Class<?> doForName(String name, @Nullable ClassLoader classLoader) throws ClassNotFoundException, LinkageError {
    Class<?> clazz = resolvePrimitiveClassName(name);
    if (clazz == null) {
      clazz = commonClassCache.get(name);
    }

    if (clazz != null) {
      return clazz;
    }

    // "java.lang.String[]" style arrays
    if (name.endsWith(ARRAY_SUFFIX)) {
      Class<?> elementClass = doForName(
              name.substring(0, name.length() - ARRAY_SUFFIX.length()), classLoader);
      return elementClass.arrayType();
    }

    if (classLoader == null) {
      classLoader = getDefaultClassLoader();
    }
    try {
      return Class.forName(name, false, classLoader);
    }
    catch (ClassNotFoundException ex) {
      int lastDotIndex = name.lastIndexOf(Constant.PACKAGE_SEPARATOR);
      int previousDotIndex = name.lastIndexOf(Constant.PACKAGE_SEPARATOR, lastDotIndex - 1);
      if (lastDotIndex != -1 && previousDotIndex != -1 && Character.isUpperCase(name.charAt(previousDotIndex + 1))) {
        String nestedClassName =
                name.substring(0, lastDotIndex) + NESTED_CLASS_SEPARATOR + name.substring(lastDotIndex + 1);
        try {
          return Class.forName(nestedClassName, false, classLoader);
        }
        catch (ClassNotFoundException ex2) {
          // Swallow - let original exception get through
        }
      }
      throw ex;
    }
  }

  /**
   * Replacement for {@code Class.forName()} that also returns Class instances
   * for primitives (e.g. "int") and array class names (e.g. "String[]").
   * Furthermore, it is also capable of resolving nested class names in Java source
   * style (e.g. "java.lang.Thread.State" instead of "java.lang.Thread$State").
   * <p>
   * use default class loader
   *
   * @param name the name of the Class
   * @return a class instance for the supplied name
   * @throws ClassNotFoundException when class could not be found
   */
  public static <T> Class<T> forName(String name) throws ClassNotFoundException {
    return forName(name, getDefaultClassLoader());
  }

  /**
   * Resolve the given class name into a Class instance. Supports
   * primitives (like "int") and array class names (like "String[]").
   * <p>This is effectively equivalent to the {@code forName}
   * method with the same arguments, with the only difference being
   * the exceptions thrown in case of class loading failure.
   *
   * @param className the name of the Class
   * @param classLoader the class loader to use
   * (may be {@code null}, which indicates the default class loader)
   * @return a class instance for the supplied name
   * @throws IllegalArgumentException if the class name was not resolvable
   * (that is, the class could not be found or the class file could not be loaded)
   * @throws IllegalStateException if the corresponding class is resolvable but
   * there was a readability mismatch in the inheritance hierarchy of the class
   * (typically a missing dependency declaration in a Jigsaw module definition
   * for a superclass or interface implemented by the class to be loaded here)
   * @see #forName(String, ClassLoader)
   */
  public static <T> Class<T> resolveClassName(String className, @Nullable ClassLoader classLoader) throws IllegalArgumentException {
    try {
      return forName(className, classLoader);
    }
    catch (IllegalAccessError err) {
      throw new IllegalStateException(
              "Readability mismatch in inheritance hierarchy of class [%s]: %s".formatted(className, err.getMessage()), err);
    }
    catch (LinkageError err) {
      throw new IllegalArgumentException(
              "Unresolvable class definition for class [%s]".formatted(className), err);
    }
    catch (ClassNotFoundException ex) {
      throw new IllegalArgumentException("Could not find class [%s]".formatted(className), ex);
    }
  }

  /**
   * Attempt to resolve the supplied class name using the
   * {@linkplain #getDefaultClassLoader() default ClassLoader}.
   * <p>In addition to regular class names, this method supports primitive types,
   * array class names, and nested class names in Java source style, as described
   * by {@link #forName(String, ClassLoader)}. The class is loaded without being
   * initialized.
   *
   * @param <T> the expected class type
   * @param name the name of the class to resolve
   * @return the resolved class, or {@code null} if the class cannot be found or linked
   * @see #load(String, ClassLoader)
   * @see #forName(String, ClassLoader)
   */
  public static <T> @Nullable Class<T> load(String name) {
    return load(name, getDefaultClassLoader());
  }

  /**
   * Attempt to resolve the supplied class name using the specified {@link ClassLoader}.
   * <p>In addition to regular class names, this method supports primitive types,
   * array class names, and nested class names in Java source style, as described
   * by {@link #forName(String, ClassLoader)}. The class is loaded without being
   * initialized. Unlike {@code forName}, this method returns {@code null} if the
   * class cannot be found or linked.
   *
   * @param <T> the expected class type
   * @param name the name of the class to resolve
   * @param classLoader the class loader to use (may be {@code null}, which indicates
   * the default class loader)
   * @return the resolved class, or {@code null} if the class cannot be found or linked
   * @see #forName(String, ClassLoader)
   */
  public static <T> @Nullable Class<T> load(String name, @Nullable ClassLoader classLoader) {
    try {
      return forName(name, classLoader);
    }
    catch (ClassNotFoundException | LinkageError e) {
      return null;
    }
  }

  /**
   * Determine whether the given interface is a common Java language interface:
   * {@link Serializable}, {@link Externalizable}, {@link Closeable}, {@link AutoCloseable},
   * {@link Cloneable}, {@link Comparable} - all of which can be ignored when looking
   * for 'primary' user-level interfaces. Common characteristics: no service-level
   * operations, no bean property methods, no default methods.
   *
   * @param ifc the interface to check
   */
  public static boolean isJavaLanguageInterface(Class<?> ifc) {
    return javaLanguageInterfaces.contains(ifc);
  }

  /**
   * Determine if the supplied class is an <em>inner class</em>,
   * i.e. a non-static member of an enclosing class.
   *
   * @return {@code true} if the supplied class is an inner class
   * @see Class#isMemberClass()
   */
  public static boolean isInnerClass(Class<?> clazz) {
    return (clazz.isMemberClass() && !Modifier.isStatic(clazz.getModifiers()));
  }

  /**
   * Determine if the supplied class is a static class.
   *
   * @return {@code true} if the supplied class is a static class
   * @see Modifier#isStatic(int)
   * @see #isInnerClass(Class)
   */
  public static boolean isStaticClass(Class<?> clazz) {
    return Modifier.isStatic(clazz.getModifiers());
  }

  /**
   * Determine if the supplied {@link Class} is a JVM-generated implementation
   * class for a lambda expression or method reference.
   * <p>This method makes a best-effort attempt at determining this, based on
   * checks that work on modern, main stream JVMs.
   *
   * @param clazz the class to check
   * @return {@code true} if the class is a lambda implementation class
   */
  public static boolean isLambdaClass(Class<?> clazz) {
    return clazz.isSynthetic() && (clazz.getSuperclass() == Object.class)
            && (clazz.getInterfaces().length > 0) && clazz.getName().contains("$$Lambda");
  }

  /**
   * If the class is dynamically generated then the user class will be extracted
   * in a specific format.
   *
   * @param synthetic Input object
   * @return The user class
   */
  @SuppressWarnings("unchecked")
  public static <T> Class<T> getUserClass(T synthetic) {
    Assert.notNull(synthetic, "synthetic is required");
    return (Class<T>) getUserClass(synthetic.getClass());
  }

  /**
   * If the class is dynamically generated then the user class will be extracted
   * in a specific format.
   *
   * @param syntheticClass input test class
   * @return The user class
   */
  @SuppressWarnings("unchecked")
  public static <T> Class<T> getUserClass(Class<T> syntheticClass) {
    Assert.notNull(syntheticClass, "syntheticClass is required");
    if (syntheticClass.getName().lastIndexOf(CGLIB_CLASS_SEPARATOR) > -1) {
      Class<?> superclass = syntheticClass.getSuperclass();
      if (superclass != null && superclass != Object.class) {
        return (Class<T>) superclass;
      }
    }
    return syntheticClass;
  }

  /**
   * If the class is dynamically generated then the user class will be extracted
   * in a specific format.
   *
   * @param name Class name
   * @return The user class
   */
  public static <T> @Nullable Class<T> getUserClass(String name) {
    Assert.notNull(name, "synthetic-name is required");
    int i = name.indexOf(CGLIB_CLASS_SEPARATOR);
    return i > 0 ? load(name.substring(0, i)) : load(name);
  }

  /**
   * Return a descriptive name for the given object's type: usually simply
   * the class name, but component type class name + "[]" for arrays,
   * and an appended list of implemented interfaces for JDK proxies.
   *
   * @param value the value to introspect
   * @return the qualified name of the class
   */
  public static @Nullable String getDescriptiveType(@Nullable Object value) {
    if (value == null) {
      return null;
    }
    Class<?> clazz = value.getClass();
    if (Proxy.isProxyClass(clazz)) {
      String prefix = clazz.getName() + " implementing ";
      StringJoiner result = new StringJoiner(",", prefix, Constant.BLANK);
      for (Class<?> ifc : clazz.getInterfaces()) {
        result.add(ifc.getName());
      }
      return result.toString();
    }
    else {
      return clazz.getTypeName();
    }
  }

  /**
   * Return the qualified name of the given method, consisting of fully qualified
   * interface/class name + "." + method name.
   *
   * @param method the method
   * @return the qualified name of the method
   */
  public static String getQualifiedMethodName(Method method) {
    return getQualifiedMethodName(method, null);
  }

  /**
   * Return the qualified name of the given method, consisting of fully qualified
   * interface/class name + "." + method name.
   *
   * @param method the method
   * @param clazz the clazz that the method is being invoked on (may be {@code null}
   * to indicate the method's declaring class)
   * @return the qualified name of the method
   */
  public static String getQualifiedMethodName(Method method, @Nullable Class<?> clazz) {
    Assert.notNull(method, "Method is required");
    return (clazz != null ? clazz : method.getDeclaringClass()).getName() + '.' + method.getName();
  }

  //

  /**
   * Tells us if the class passed in is a known common type
   *
   * @param clazz The class to check
   * @return True if the class is known
   */
  public static boolean isSimpleType(Class<?> clazz) {
    return primitiveTypes.contains(clazz)
            || (clazz.isArray() && isSimpleType(clazz.getComponentType()));
  }

  // Interfaces from spring

  /**
   * Return all interfaces that the given instance implements as an array,
   * including ones implemented by superclasses.
   *
   * @param instance the instance to analyze for interfaces
   * @return all interfaces that the given instance implements as an array
   */
  public static Class<?>[] getAllInterfaces(Object instance) {
    Assert.notNull(instance, "Instance is required");
    return getAllInterfacesForClass(instance.getClass());
  }

  /**
   * Return all interfaces that the given class implements as an array,
   * including ones implemented by superclasses.
   * <p>If the class itself is an interface, it gets returned as sole interface.
   *
   * @param clazz the class to analyze for interfaces
   * @return all interfaces that the given object implements as an array
   */
  public static Class<?>[] getAllInterfacesForClass(Class<?> clazz) {
    return getAllInterfacesForClass(clazz, null);
  }

  /**
   * Return all interfaces that the given class implements as an array,
   * including ones implemented by superclasses.
   * <p>If the class itself is an interface, it gets returned as sole interface.
   *
   * @param clazz the class to analyze for interfaces
   * @param classLoader the ClassLoader that the interfaces need to be visible in
   * (may be {@code null} when accepting all declared interfaces)
   * @return all interfaces that the given object implements as an array
   */
  public static Class<?>[] getAllInterfacesForClass(Class<?> clazz, @Nullable ClassLoader classLoader) {
    return toClassArray(getAllInterfacesForClassAsSet(clazz, classLoader));
  }

  /**
   * Copy the given {@code Collection} into a {@code Class} array.
   * <p>The {@code Collection} must contain {@code Class} elements only.
   *
   * @param collection the {@code Collection} to copy
   * @return the {@code Class} array
   * @see StringUtils#toStringArray(Collection)
   */
  public static Class<?>[] toClassArray(Collection<Class<?>> collection) {
    return CollectionUtils.isEmpty(collection)
            ? Constant.EMPTY_CLASSES
            : collection.toArray(Constant.EMPTY_CLASSES);
  }

  /**
   * Return all interfaces that the given instance implements as a Set,
   * including ones implemented by superclasses.
   *
   * @param instance the instance to analyze for interfaces
   * @return all interfaces that the given instance implements as a Set
   */
  public static Set<Class<?>> getAllInterfacesAsSet(Object instance) {
    Assert.notNull(instance, "Instance is required");
    return getAllInterfacesForClassAsSet(instance.getClass());
  }

  /**
   * Return all interfaces that the given class implements as a Set,
   * including ones implemented by superclasses.
   * <p>If the class itself is an interface, it gets returned as sole interface.
   *
   * @param clazz the class to analyze for interfaces
   * @return all interfaces that the given object implements as a Set
   */
  public static Set<Class<?>> getAllInterfacesForClassAsSet(Class<?> clazz) {
    return getAllInterfacesForClassAsSet(clazz, null);
  }

  /**
   * Return all interfaces that the given class implements as a Set,
   * including ones implemented by superclasses.
   * <p>If the class itself is an interface, it gets returned as sole interface.
   *
   * @param clazz the class to analyze for interfaces
   * @param classLoader the ClassLoader that the interfaces need to be visible in
   * (may be {@code null} when accepting all declared interfaces)
   * @return all interfaces that the given object implements as a Set
   */
  public static Set<Class<?>> getAllInterfacesForClassAsSet(Class<?> clazz, @Nullable ClassLoader classLoader) {
    Assert.notNull(clazz, "Class is required");
    if (clazz.isInterface() && isVisible(clazz, classLoader)) {
      return Collections.singleton(clazz);
    }
    LinkedHashSet<Class<?>> interfaces = new LinkedHashSet<>();
    Class<?> current = clazz;
    while (current != null) {
      Class<?>[] ifcs = current.getInterfaces();
      for (Class<?> ifc : ifcs) {
        if (isVisible(ifc, classLoader)) {
          interfaces.add(ifc);
        }
      }
      current = current.getSuperclass();
    }
    return interfaces;
  }

  /**
   * Create a composite interface Class for the given interfaces,
   * implementing the given interfaces in one single Class.
   * <p>This implementation builds a JDK proxy class for the given interfaces.
   *
   * @param interfaces the interfaces to merge
   * @param classLoader the ClassLoader to create the composite Class in
   * @return the merged interface as Class
   * @throws IllegalArgumentException if the specified interfaces expose
   * conflicting method signatures (or a similar constraint is violated)
   * @see java.lang.reflect.Proxy#getProxyClass
   */
  @SuppressWarnings("deprecation")
  public static Class<?> createCompositeInterface(Class<?>[] interfaces, @Nullable ClassLoader classLoader) {
    Assert.notEmpty(interfaces, "Interface array must not be empty");
    return Proxy.getProxyClass(classLoader, interfaces);
  }

  /**
   * Determine the common ancestor of the given classes, if any.
   *
   * @param clazz1 the class to introspect
   * @param clazz2 the other class to introspect
   * @return the common ancestor (i.e. common superclass, one interface
   * extending the other), or {@code null} if none found. If any of the
   * given classes is {@code null}, the other class will be returned.
   */
  public static @Nullable Class<?> determineCommonAncestor(@Nullable Class<?> clazz1, @Nullable Class<?> clazz2) {
    if (clazz1 == null) {
      return clazz2;
    }
    if (clazz2 == null) {
      return clazz1;
    }
    if (clazz1.isAssignableFrom(clazz2)) {
      return clazz1;
    }
    if (clazz2.isAssignableFrom(clazz1)) {
      return clazz2;
    }
    Class<?> ancestor = clazz1;
    do {
      ancestor = ancestor.getSuperclass();
      if (ancestor == null || Object.class == ancestor) {
        return null;
      }
    }
    while (!ancestor.isAssignableFrom(clazz2));
    return ancestor;
  }

  /**
   * Check whether the given class is cache-safe in the given context,
   * i.e. whether it is loaded by the given ClassLoader or a parent of it.
   *
   * @param clazz the class to analyze
   * @param classLoader the ClassLoader to potentially cache metadata in
   * (may be {@code null} which indicates the system class loader)
   */
  public static boolean isCacheSafe(Class<?> clazz, @Nullable ClassLoader classLoader) {
    Assert.notNull(clazz, "Class is required");
    try {
      ClassLoader target = clazz.getClassLoader();
      // Common cases
      if (target == classLoader || target == null) {
        return true;
      }
      if (classLoader == null) {
        return false;
      }
      // Check for match in ancestors -> positive
      ClassLoader current = classLoader;
      while (current != null) {
        current = current.getParent();
        if (current == target) {
          return true;
        }
      }
      // Check for match in children -> negative
      while (target != null) {
        target = target.getParent();
        if (target == classLoader) {
          return false;
        }
      }
    }
    catch (SecurityException ex) {
      // Fall through to loadable check below
    }

    // Fallback for ClassLoaders without parent/child relationship:
    // safe if same Class can be loaded from given ClassLoader
    return classLoader != null && isLoadable(clazz, classLoader);
  }

  /**
   * Check whether the given class is visible in the given ClassLoader.
   *
   * @param clazz the class to check (typically an interface)
   * @param classLoader the ClassLoader to check against
   * (may be {@code null} in which case this method will always return {@code true})
   */
  public static boolean isVisible(Class<?> clazz, @Nullable ClassLoader classLoader) {
    if (classLoader == null) {
      return true;
    }
    try {
      if (clazz.getClassLoader() == classLoader) {
        return true;
      }
    }
    catch (SecurityException ex) {
      // Fall through to loadable check below
    }

    // Visible if same Class can be loaded from given ClassLoader
    return isLoadable(clazz, classLoader);
  }

  /**
   * Check whether the given class is loadable in the given ClassLoader.
   *
   * @param clazz the class to check (typically an interface)
   * @param classLoader the ClassLoader to check against
   */
  private static boolean isLoadable(Class<?> clazz, ClassLoader classLoader) {
    try {
      return (clazz == classLoader.loadClass(clazz.getName()));
      // Else: different class with same name found
    }
    catch (ClassNotFoundException ex) {
      // No corresponding class found at all
      return false;
    }
  }

  /**
   * Build a String that consists of the names of the classes/interfaces
   * in the given array.
   * <p>Basically like {@code AbstractCollection.toString()}, but stripping
   * the "class "/"interface " prefix before every class name.
   *
   * @param classes an array of Class objects
   * @return a String of form "[com.foo.Bar, com.foo.Baz]"
   * @see java.util.AbstractCollection#toString()
   */
  public static String classNamesToString(Class<?>... classes) {
    return classNamesToString(Arrays.asList(classes));
  }

  /**
   * Build a String that consists of the names of the classes/interfaces
   * in the given collection.
   * <p>Basically like {@code AbstractCollection.toString()}, but stripping
   * the "class "/"interface " prefix before every class name.
   *
   * @param classes a Collection of Class objects (may be {@code null})
   * @return a String of form "[com.foo.Bar, com.foo.Baz]"
   * @see java.util.AbstractCollection#toString()
   */
  public static String classNamesToString(Collection<Class<?>> classes) {
    if (CollectionUtils.isEmpty(classes)) {
      return "[]";
    }
    StringJoiner stringJoiner = new StringJoiner(", ", "[", "]");
    for (Class<?> clazz : classes) {
      stringJoiner.add(clazz.getName());
    }
    return stringJoiner.toString();
  }

  //

  /**
   * Determine the name of the package of the given class,
   * e.g. "java.lang" for the {@code java.lang.String} class.
   *
   * @param clazz the class
   * @return the package name, or the empty String if the class
   * is defined in the default package
   */
  public static String getPackageName(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    return getPackageName(clazz.getName());
  }

  /**
   * Determine the name of the package of the given fully-qualified class name,
   * e.g. "java.lang" for the {@code java.lang.String} class name.
   *
   * @param fqClassName the fully-qualified class name
   * @return the package name, or the empty String if the class
   * is defined in the default package
   */
  public static String getPackageName(String fqClassName) {
    Assert.notNull(fqClassName, "Class name is required");
    int lastDotIndex = fqClassName.lastIndexOf(Constant.PACKAGE_SEPARATOR);
    return lastDotIndex != -1 ? fqClassName.substring(0, lastDotIndex) : Constant.BLANK;
  }

  /**
   * Adapt the given arguments to the target signature in the given method,
   * if necessary: in particular, if a given vararg argument array does not
   * match the array type of the declared vararg parameter in the method.
   *
   * @param method the target method
   * @param arguments the given arguments
   * @return a cloned argument array, or the original if no adaptation is needed
   */
  public static @Nullable Object[] adaptArgumentsIfNecessary(Method method, @Nullable Object @Nullable [] arguments) {
    if (ObjectUtils.isEmpty(arguments)) {
      return Constant.EMPTY_OBJECTS;
    }
    if (method.isVarArgs() && method.getParameterCount() == arguments.length) {

      Class<?>[] paramTypes = method.getParameterTypes();
      int varargIndex = paramTypes.length - 1;
      Class<?> varargType = paramTypes[varargIndex];
      if (varargType.isArray()) {
        Object varargArray = arguments[varargIndex];
        if (varargArray instanceof Object[] && !varargType.isInstance(varargArray)) {
          Object[] newArguments = new Object[arguments.length];
          System.arraycopy(arguments, 0, newArguments, 0, varargIndex);
          Class<?> targetElementType = varargType.getComponentType();
          int varargLength = Array.getLength(varargArray);
          Object newVarargArray = Array.newInstance(targetElementType, varargLength);
          System.arraycopy(varargArray, 0, newVarargArray, 0, varargLength);
          newArguments[varargIndex] = newVarargArray;
          return newArguments;
        }
      }
    }
    return arguments;
  }

  /**
   * Return the {@linkplain Class#getCanonicalName() canonical name} of the given
   * class, or the {@linkplain Class#getTypeName() type name} of the class if the
   * canonical name does not exist.
   *
   * @param clazz the class
   * @return the canonical name of the class, or the type name as a fallback
   */
  public static String getCanonicalName(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    String canonicalName = clazz.getCanonicalName();
    return canonicalName != null ? canonicalName : clazz.getTypeName();
  }

  /**
   * Return the qualified name of the given class: usually simply
   * the class name, but component type class name + "[]" for arrays.
   *
   * @param clazz the class
   * @return the qualified name of the class
   */
  public static String getQualifiedName(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    return clazz.getTypeName();
  }

  /**
   * Get the class name without the qualified package name.
   *
   * @param className the className to get the short name for
   * @return the class name of the class without the package name
   * @throws IllegalArgumentException if the className is empty
   */
  public static String getShortName(String className) {
    Assert.hasLength(className, "Class name must not be empty");
    int lastDotIndex = className.lastIndexOf(Constant.PACKAGE_SEPARATOR);
    int nameEndIndex = className.indexOf(CGLIB_CLASS_SEPARATOR);
    if (nameEndIndex == -1) {
      nameEndIndex = className.length();
    }
    String shortName = className.substring(lastDotIndex + 1, nameEndIndex);
    shortName = shortName.replace(INNER_CLASS_SEPARATOR, Constant.PACKAGE_SEPARATOR);
    return shortName;
  }

  public static String getSimpleName(String className) {
    String simpleName = getShortName(className);
    int innerIndex = simpleName.indexOf(Constant.PACKAGE_SEPARATOR);
    if (innerIndex > -1) {
      simpleName = simpleName.substring(innerIndex + 1);
    }
    return simpleName;
  }

  /**
   * Check whether the given class matches the user-specified type name.
   *
   * @param clazz the class to check
   * @param typeName the type name to match
   */
  public static boolean matchesTypeName(Class<?> clazz, @Nullable String typeName) {
    return (typeName != null
            && (typeName.equals(clazz.getTypeName()) || typeName.equals(clazz.getSimpleName())));
  }

  /**
   * Get the class name without the qualified package name.
   *
   * @param clazz the class to get the short name for
   * @return the class name of the class without the package name
   */
  public static String getShortName(Class<?> clazz) {
    return getShortName(getQualifiedName(clazz));
  }

  /**
   * Return the short string name of a Java class in uncapitalized JavaBeans
   * property format. Strips the outer class name in case of a nested class.
   *
   * @param clazz the class
   * @return the short name rendered in a standard JavaBeans property format
   * @see StringUtils#uncapitalizeAsProperty(String)
   */
  public static String getShortNameAsProperty(Class<?> clazz) {
    String shortName = getShortName(clazz);
    int dotIndex = shortName.lastIndexOf(Constant.PACKAGE_SEPARATOR);
    if (dotIndex != -1) {
      shortName = shortName.substring(dotIndex + 1);
    }
    return StringUtils.uncapitalizeAsProperty(shortName);
  }

  /**
   * Determine the name of the class file, relative to the containing
   * package: e.g. "String.class"
   *
   * @param clazz the class
   * @return the file name of the ".class" file
   */
  public static String getClassFileName(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    String className = clazz.getName();
    int lastDotIndex = className.lastIndexOf(Constant.PACKAGE_SEPARATOR);
    return className.substring(lastDotIndex + 1) + CLASS_FILE_SUFFIX;
  }

  /**
   * Determine the name of the class file, relative to the containing
   * package: e.g. "java/lang/String.class"
   *
   * @param clazz the class
   * @return the file name of the ".class" file
   */
  public static String getFullyClassFileName(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    String className = clazz.getName();
    return className.replace(Constant.PACKAGE_SEPARATOR, Constant.PATH_SEPARATOR) + CLASS_FILE_SUFFIX;
  }

  /**
   * Given an input class object, return a string which consists of the
   * class's package name as a pathname, i.e., all dots ('.') are replaced by
   * slashes ('/'). Neither a leading nor trailing slash is added. The result
   * could be concatenated with a slash and the name of a resource and fed
   * directly to {@code ClassLoader.getResource()}. For it to be fed to
   * {@code Class.getResource} instead, a leading slash would also have
   * to be prepended to the returned value.
   *
   * @param clazz the input class. A {@code null} value or the default
   * (empty) package will result in an empty string ("") being returned.
   * @return a path which represents the package name
   * @see ClassLoader#getResource
   * @see Class#getResource
   */
  public static String classPackageAsResourcePath(@Nullable Class<?> clazz) {
    if (clazz == null) {
      return Constant.BLANK;
    }
    String className = clazz.getName();
    int packageEndIndex = className.lastIndexOf(Constant.PACKAGE_SEPARATOR);
    if (packageEndIndex == -1) {
      return Constant.BLANK;
    }
    String packageName = className.substring(0, packageEndIndex);
    return packageName.replace(Constant.PACKAGE_SEPARATOR, Constant.PATH_SEPARATOR);
  }

  /**
   * Convert a "/"-based resource path to a "."-based fully qualified class name.
   *
   * @param resourcePath the resource path pointing to a class
   * @return the corresponding fully qualified class name
   */
  public static String convertResourcePathToClassName(String resourcePath) {
    Assert.notNull(resourcePath, "Resource path is required");
    return resourcePath.replace(Constant.PATH_SEPARATOR, Constant.PACKAGE_SEPARATOR);
  }

  /**
   * Convert a "."-based fully qualified class name to a "/"-based resource path.
   *
   * @param className the fully qualified class name
   * @return the corresponding resource path, pointing to the class
   */
  public static String convertClassNameToResourcePath(String className) {
    Assert.notNull(className, "Class name is required");
    return className.replace(Constant.PACKAGE_SEPARATOR, Constant.PATH_SEPARATOR);
  }

  /**
   * Return a path suitable for use with {@code ClassLoader.getResource}
   * (also suitable for use with {@code Class.getResource} by prepending a
   * slash ('/') to the return value). Built by taking the package of the specified
   * class file, converting all dots ('.') to slashes ('/'), adding a trailing slash
   * if necessary, and concatenating the specified resource name to this.
   * <br/>As such, this function may be used to build a path suitable for
   * loading a resource file that is in the same package as a class file,
   * although {@link ClassPathResource} is usually
   * even more convenient.
   *
   * @param clazz the Class whose package will be used as the base
   * @param resourceName the resource name to append. A leading slash is optional.
   * @return the built-up resource path
   * @see ClassLoader#getResource
   * @see Class#getResource
   */
  public static String addResourcePathToPackagePath(Class<?> clazz, String resourceName) {
    Assert.notNull(resourceName, "Resource name is required");
    return classPackageAsResourcePath(clazz) + prependLeadingSlash(resourceName);
  }

  /**
   * @throws IllegalArgumentException target is not a enum
   */
  public static Class<?> getEnumType(Class<?> targetType) {
    Class<?> enumType = targetType;
    while (enumType != null && !enumType.isEnum()) {
      enumType = enumType.getSuperclass();
    }
    if (enumType == null) {
      throw new IllegalArgumentException(
              "The target %s does not refer to an enum".formatted(targetType));
    }
    return enumType;
  }

  /**
   * Check if the given class represents a primitive wrapper,
   * i.e. Boolean, Byte, Character, Short, Integer, Long, Float, Double, or
   * Void.
   *
   * @param clazz the class to check
   * @return whether the given class is a primitive wrapper class
   */
  public static boolean isPrimitiveWrapper(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    return primitiveWrapperTypeMap.containsKey(clazz);
  }

  /**
   * Check if the given class represents a primitive (i.e. boolean, byte,
   * char, short, int, long, float, or double), {@code void}, or a wrapper for
   * those types (i.e. Boolean, Byte, Character, Short, Integer, Long, Float,
   * Double, or Void).
   *
   * @param clazz the class to check
   * @return {@code true} if the given class represents a primitive, void, or
   * a wrapper class
   */
  public static boolean isPrimitiveOrWrapper(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    return clazz.isPrimitive() || isPrimitiveWrapper(clazz);
  }

  /**
   * Check if the given class represents an array of primitives,
   * i.e. boolean, byte, char, short, int, long, float, or double.
   *
   * @param clazz the class to check
   * @return whether the given class is a primitive array class
   */
  public static boolean isPrimitiveArray(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    return clazz.isArray() && clazz.getComponentType().isPrimitive();
  }

  /**
   * Check if the given class represents an array of primitive wrappers,
   * i.e. Boolean, Byte, Character, Short, Integer, Long, Float, or Double.
   *
   * @param clazz the class to check
   * @return whether the given class is a primitive wrapper array class
   */
  public static boolean isPrimitiveWrapperArray(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    return clazz.isArray() && isPrimitiveWrapper(clazz.getComponentType());
  }

  /**
   * Resolve the given class if it is a primitive class,
   * returning the corresponding primitive wrapper type instead.
   *
   * @param clazz the class to check
   * @return the original class, or a primitive wrapper for the original primitive type
   */
  public static Class<?> resolvePrimitiveIfNecessary(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    return clazz.isPrimitive() && clazz != void.class
            ? primitiveTypeToWrapperMap.get(clazz)
            : clazz;
  }

  /**
   * Determine if the given type represents either {@code Void} or {@code void}.
   *
   * @param type the type to check
   * @return {@code true} if the type represents {@code Void} or {@code void}
   * @see Void
   * @see Void#TYPE
   */
  public static boolean isVoidType(Class<?> type) {
    return (type == void.class || type == Void.class);
  }

  /**
   * Delegate for {@link infra.beans.BeanUtils#isSimpleValueType}.
   * Also used by {@link ObjectUtils#nullSafeConciseToString}.
   * <p>Check if the given type represents a common "simple" value type:
   * a primitive or primitive wrapper, an {@code Enum}, a {@code String}
   * or other {@code CharSequence}, a {@code Number}, a {@code Date},
   * a {@code Temporal}, a {@code UUID}, a {@code URI}, a {@code URL},
   * a {@code Locale}, or a {@code Class}.
   * <p>{@code Void} and {@code void} are not considered simple value types.
   *
   * @param type the type to check
   * @return whether the given type represents a "simple" value type,
   * suggesting value-based data binding and {@code toString} output
   */
  public static boolean isSimpleValueType(Class<?> type) {
    return !isVoidType(type)
            && (
            isPrimitiveOrWrapper(type)
                    || URI.class == type
                    || URL.class == type
                    || UUID.class == type
                    || Class.class == type
                    || Locale.class == type
                    || Pattern.class == type
                    || Date.class.isAssignableFrom(type)
                    || Enum.class.isAssignableFrom(type)
                    || File.class.isAssignableFrom(type)
                    || Path.class.isAssignableFrom(type)
                    || Number.class.isAssignableFrom(type)
                    || ZoneId.class.isAssignableFrom(type)
                    || Charset.class.isAssignableFrom(type)
                    || TimeZone.class.isAssignableFrom(type)
                    || Temporal.class.isAssignableFrom(type)
                    || Currency.class.isAssignableFrom(type)
                    || InetAddress.class.isAssignableFrom(type)
                    || CharSequence.class.isAssignableFrom(type)
    );
  }

  /**
   * Check if the right-hand side type may be assigned to the left-hand side
   * type, assuming setting by reflection. Considers primitive wrapper
   * classes as assignable to the corresponding primitive types.
   *
   * @param lhsType the target type (left-hand side (LHS) type)
   * @param rhsType the value type (right-hand side (RHS) type) that should
   * @return if the target type is assignable from the value type
   * @see TypeUtils#isAssignable(java.lang.reflect.Type, java.lang.reflect.Type)
   */
  public static boolean isAssignable(Class<?> lhsType, Class<?> rhsType) {
    Assert.notNull(lhsType, "Left-hand side type is required");
    Assert.notNull(rhsType, "Right-hand side type is required");
    if (lhsType.isAssignableFrom(rhsType)) {
      return true;
    }
    if (lhsType.isPrimitive()) {
      Class<?> resolvedPrimitive = primitiveWrapperTypeMap.get(rhsType);
      return lhsType == resolvedPrimitive;
    }
    else if (rhsType.isPrimitive()) {
      Class<?> resolvedWrapper = primitiveTypeToWrapperMap.get(rhsType);
      return resolvedWrapper != null && lhsType.isAssignableFrom(resolvedWrapper);
    }
    return false;
  }

  /**
   * Determine if the given type is assignable from the given value,
   * assuming setting by reflection. Considers primitive wrapper classes
   * as assignable to the corresponding primitive types.
   *
   * @param type the target type
   * @param value the value that should be assigned to the type
   * @return if the type is assignable from the value
   */
  public static boolean isAssignableValue(Class<?> type, @Nullable Object value) {
    Assert.notNull(type, "Type is required");
    return value != null ? isAssignable(type, value.getClass()) : !type.isPrimitive();
  }

  /**
   * Determine whether the given method is declared by the user or at least pointing to
   * a user-declared method.
   * <p>Checks {@link Method#isSynthetic()} (for implementation methods) as well as the
   * {@code GroovyObject} interface (for interface methods; on an implementation class,
   * implementations of the {@code GroovyObject} methods will be marked as synthetic anyway).
   * Note that, despite being synthetic, bridge methods ({@link Method#isBridge()}) are considered
   * as user-level methods since they are eventually pointing to a user-declared generic method.
   *
   * @param method the method to check
   * @return {@code true} if the method can be considered as user-declared; {@code false} otherwise
   */
  public static boolean isUserLevelMethod(Method method) {
    Assert.notNull(method, "Method is required");
    return method.isBridge() || (!method.isSynthetic() && !isGroovyObjectMethod(method));
  }

  private static boolean isGroovyObjectMethod(Method method) {
    return method.getDeclaringClass().getName().equals("groovy.lang.GroovyObject");
  }

}
