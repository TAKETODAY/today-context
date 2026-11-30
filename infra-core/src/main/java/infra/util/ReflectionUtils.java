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

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.lang.reflect.UndeclaredThrowableException;
import java.security.ProtectionDomain;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import infra.core.BridgeMethodResolver;
import infra.lang.Constant;
import infra.lang.Contract;

/**
 * Simple utility class for working with the reflection API and handling
 * reflection exceptions.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@SuppressWarnings("rawtypes")
public abstract class ReflectionUtils {

  /**
   * Pre-built MethodFilter that matches all non-bridge non-synthetic methods
   * which are not declared on {@code java.lang.Object}.
   */
  public static final MethodFilter USER_DECLARED_METHODS =
          method -> !method.isBridge() && !method.isSynthetic() && (method.getDeclaringClass() != Object.class);

  /**
   * Pre-built FieldFilter that matches all non-static, non-final fields.
   */
  public static final FieldFilter COPYABLE_FIELDS =
          field -> !(Modifier.isStatic(field.getModifiers()) || Modifier.isFinal(field.getModifiers()));

  /**
   * Naming prefix for CGLIB-renamed methods.
   *
   * @see #isCglibRenamedMethod
   */
  public static final String CGLIB_RENAMED_METHOD_PREFIX = "today$";

  private static final Field[] EMPTY_FIELD_ARRAY = Constant.EMPTY_FIELDS;
  private static final Method[] EMPTY_METHOD_ARRAY = Constant.EMPTY_METHODS;
  private static final Object[] EMPTY_OBJECT_ARRAY = Constant.EMPTY_OBJECTS;

  /**
   * Cache for {@link Class#getDeclaredFields()}, allowing for fast iteration.
   */
  private static final ConcurrentReferenceHashMap<Class<?>, Field[]>
          DECLARED_FIELDS_CACHE = new ConcurrentReferenceHashMap<>(256);
  /**
   * Cache for {@link Class#getDeclaredMethods()} plus equivalent default methods
   * from Java 8 based interfaces, allowing for fast iteration.
   */
  private static final ConcurrentReferenceHashMap<Class<?>, Method[]>
          DECLARED_METHODS_CACHE = new ConcurrentReferenceHashMap<>(256);

  /**
   * Cache for equivalent methods on an interface implemented by the declaring class.
   *
   */
  private static final ConcurrentReferenceHashMap<Method, Method>
          interfaceMethodCache = new ConcurrentReferenceHashMap<>(256);

  /**
   * Cache for equivalent methods on a public interface implemented by the declaring class.
   * <p>A {@code null} value signals that no public interface method was found for the key.
   *
   */
  private static final ConcurrentReferenceHashMap<Method, Method> publicInterfaceMethodCache
          = new ConcurrentReferenceHashMap<>(256);

  /**
   * Cache for equivalent public methods in a public declaring type within the type hierarchy
   * of the method's declaring class.
   * <p>A {@code null} value signals that no publicly accessible method was found for the key.
   *
   */
  private static final ConcurrentReferenceHashMap<Method, Method> publiclyAccessibleMethodCache
          = new ConcurrentReferenceHashMap<>(256);

  /** Precomputed value for the combination of private, static and final modifiers. */
  private static final int NON_OVERRIDABLE_MODIFIER = Modifier.PRIVATE | Modifier.STATIC | Modifier.FINAL;

  /** Precomputed value for the combination of public and protected modifiers. */
  private static final int OVERRIDABLE_MODIFIER = Modifier.PUBLIC | Modifier.PROTECTED;

  // Exception handling

  /**
   * Handle the given reflection exception.
   * <p>
   * Should only be called if no checked exception is expected to be thrown by a
   * target method, or if an error occurs while accessing a method or field.
   * <p>
   * Throws the underlying RuntimeException or Error in case of an
   * InvocationTargetException with such a root cause. Throws an
   * IllegalStateException with an appropriate message or
   * UndeclaredThrowableException otherwise.
   *
   * @param ex the reflection exception to handle
   */
  public static void handleReflectionException(Exception ex) {
    if (ex instanceof NoSuchMethodException) {
      throw new IllegalStateException("Method not found: " + ex.getMessage());
    }
    if (ex instanceof IllegalAccessException) {
      throw new IllegalStateException("Could not access method or field: " + ex.getMessage());
    }
    if (ex instanceof InvocationTargetException) {
      handleInvocationTargetException((InvocationTargetException) ex);
    }
    if (ex instanceof RuntimeException) {
      throw (RuntimeException) ex;
    }
    throw new UndeclaredThrowableException(ex);
  }

  /**
   * Handle the given invocation target exception. Should only be called if no
   * checked exception is expected to be thrown by the target method.
   * <p>
   * Throws the underlying RuntimeException or Error in case of such a root cause.
   * Throws an UndeclaredThrowableException otherwise.
   *
   * @param ex the invocation target exception to handle
   */
  public static void handleInvocationTargetException(InvocationTargetException ex) {
    rethrowRuntimeException(ex.getTargetException());
  }

  /**
   * Rethrow the given {@link Throwable exception}, which is presumably the
   * <em>target exception</em> of an {@link InvocationTargetException}. Should
   * only be called if no checked exception is expected to be thrown by the target
   * method.
   * <p>
   * Rethrows the underlying exception cast to a {@link RuntimeException} or
   * {@link Error} if appropriate; otherwise, throws an
   * {@link UndeclaredThrowableException}.
   *
   * @param ex the exception to rethrow
   * @throws RuntimeException the rethrown exception
   */
  public static void rethrowRuntimeException(@Nullable Throwable ex) {
    if (ex instanceof RuntimeException) {
      throw (RuntimeException) ex;
    }
    if (ex instanceof Error) {
      throw (Error) ex;
    }
    throw new UndeclaredThrowableException(ex);
  }

  /**
   * Rethrow the given {@link Throwable exception}, which is presumably the
   * <em>target exception</em> of an {@link InvocationTargetException}. Should
   * only be called if no checked exception is expected to be thrown by the target
   * method.
   * <p>
   * Rethrows the underlying exception cast to an {@link Exception} or
   * {@link Error} if appropriate; otherwise, throws an
   * {@link UndeclaredThrowableException}.
   *
   * @param ex the exception to rethrow
   * @throws Exception the rethrown exception (in case of a checked exception)
   */
  public static Exception rethrowException(Throwable ex) throws Exception {
    if (ex instanceof Exception) {
      throw (Exception) ex;
    }
    if (ex instanceof Error) {
      throw (Error) ex;
    }
    throw new UndeclaredThrowableException(ex);
  }

  // Method handling

  /**
   * Determine whether the given class has a public method with the given signature.
   * <p>Essentially translates {@code NoSuchMethodException} to "false".
   *
   * @param clazz the clazz to analyze
   * @param methodName the name of the method
   * @param paramTypes the parameter types of the method
   * @return whether the class has a corresponding method
   * @see Class#getMethod
   */
  public static boolean hasMethod(Class<?> clazz, String methodName, Class<?>... paramTypes) {
    return (getMethodIfAvailable(clazz, methodName, paramTypes) != null);
  }

  /**
   * Determine whether the given class has a public method with the given signature,
   * and return it if available (else throws an {@code IllegalStateException}).
   * <p>In case of any signature specified, only returns the method if there is a
   * unique candidate, i.e. a single public method with the specified name.
   * <p>Essentially translates {@code NoSuchMethodException} to {@code IllegalStateException}.
   *
   * @param clazz the clazz to analyze
   * @param methodName the name of the method
   * @param paramTypes the parameter types of the method
   * (may be {@code null} to indicate any signature)
   * @return the method (never {@code null})
   * @throws IllegalStateException if the method has not been found
   * @see Class#getMethod
   */
  public static Method getMethod(Class<?> clazz, String methodName, Class<?> @Nullable ... paramTypes) {
    Assert.notNull(clazz, "Class is required");
    Assert.notNull(methodName, "Method name is required");
    if (paramTypes != null) {
      try {
        return clazz.getMethod(methodName, paramTypes);
      }
      catch (NoSuchMethodException ex) {
        throw new IllegalStateException("Expected method not found: " + ex);
      }
    }
    else {
      Set<Method> candidates = findMethodCandidatesByName(clazz, methodName);
      if (candidates.size() == 1) {
        return candidates.iterator().next();
      }
      else if (candidates.isEmpty()) {
        throw new IllegalStateException("Expected method not found: " + clazz.getName() + '.' + methodName);
      }
      else {
        throw new IllegalStateException("No unique method found: " + clazz.getName() + '.' + methodName);
      }
    }
  }

  /**
   * Determine whether the given class has a public method with the given signature,
   * and return it if available (else return {@code null}).
   * <p>In case of any signature specified, only returns the method if there is a
   * unique candidate, i.e. a single public method with the specified name.
   * <p>Essentially translates {@code NoSuchMethodException} to {@code null}.
   *
   * @param clazz the clazz to analyze
   * @param methodName the name of the method
   * @param paramTypes the parameter types of the method
   * (may be {@code null} to indicate any signature)
   * @return the method, or {@code null} if not found
   * @see Class#getMethod
   */
  @Nullable
  public static Method getMethodIfAvailable(Class<?> clazz, String methodName, Class<?> @Nullable ... paramTypes) {
    Assert.notNull(clazz, "Class is required");
    Assert.notNull(methodName, "Method name is required");
    if (paramTypes != null) {
      return getMethodOrNull(clazz, methodName, paramTypes);
    }
    else {
      Set<Method> candidates = findMethodCandidatesByName(clazz, methodName);
      if (candidates.size() == 1) {
        return candidates.iterator().next();
      }
      return null;
    }
  }

  /**
   * Return the number of methods with a given name (with any argument types),
   * for the given class and/or its superclasses. Includes non-public methods.
   *
   * @param clazz the clazz to check
   * @param methodName the name of the method
   * @return the number of methods with the given name
   */
  public static int getMethodCountForName(Class<?> clazz, String methodName) {
    Assert.notNull(clazz, "Class is required");
    Assert.notNull(methodName, "Method name is required");
    int count = 0;
    Method[] declaredMethods = clazz.getDeclaredMethods();
    for (Method method : declaredMethods) {
      if (methodName.equals(method.getName())) {
        count++;
      }
    }
    Class<?>[] ifcs = clazz.getInterfaces();
    for (Class<?> ifc : ifcs) {
      count += getMethodCountForName(ifc, methodName);
    }
    if (clazz.getSuperclass() != null) {
      count += getMethodCountForName(clazz.getSuperclass(), methodName);
    }
    return count;
  }

  /**
   * Return a public static method of a class.
   *
   * @param clazz the class which defines the method
   * @param methodName the static method name
   * @param args the parameter types to the method
   * @return the static method, or {@code null} if no static method was found
   * @throws IllegalArgumentException if the method name is blank or the clazz is null
   */
  @Nullable
  public static Method getStaticMethod(Class<?> clazz, String methodName, Class<?>... args) {
    Assert.notNull(clazz, "Class is required");
    Assert.notNull(methodName, "Method name is required");
    try {
      Method method = clazz.getMethod(methodName, args);
      return Modifier.isStatic(method.getModifiers()) ? method : null;
    }
    catch (NoSuchMethodException ex) {
      return null;
    }
  }

  @Nullable
  static Method getMethodOrNull(Class<?> clazz, String methodName, Class<?>[] paramTypes) {
    try {
      return clazz.getMethod(methodName, paramTypes);
    }
    catch (NoSuchMethodException ex) {
      return null;
    }
  }

  private static Set<Method> findMethodCandidatesByName(Class<?> clazz, String methodName) {
    HashSet<Method> candidates = new HashSet<>(1);
    Method[] methods = clazz.getMethods();
    for (Method method : methods) {
      if (methodName.equals(method.getName())) {
        candidates.add(method);
      }
    }
    return candidates;
  }

  /**
   * Determine whether the given class has a public method with the given signature.
   *
   * @param clazz the clazz to analyze
   * @param method the method to look for
   * @return whether the class has a corresponding method
   */
  public static boolean hasMethod(Class<?> clazz, Method method) {
    Assert.notNull(clazz, "Class is required");
    Assert.notNull(method, "Method is required");
    if (clazz == method.getDeclaringClass()) {
      return true;
    }
    String methodName = method.getName();
    Class<?>[] paramTypes = method.getParameterTypes();
    return getMethodOrNull(clazz, methodName, paramTypes) != null;
  }

  /**
   * Given a method, which may come from an interface, and a target class used
   * in the current reflective invocation, find the corresponding target method
   * if there is one. E.g. the method may be {@code IFoo.bar()} and the
   * target class may be {@code DefaultFoo}. In this case, the method may be
   * {@code DefaultFoo.bar()}. This enables attributes on that method to be found.
   * <p><b>NOTE:</b> In contrast to {@link infra.aop.support.AopUtils#getMostSpecificMethod},
   * this method does <i>not</i> resolve Java 5 bridge methods automatically.
   * Call {@link BridgeMethodResolver#findBridgedMethod}
   * if bridge method resolution is desirable (e.g. for obtaining metadata from
   * the original method definition).
   *
   * @param method the method to be invoked, which may come from an interface
   * @param targetClass the target class for the current invocation
   * (may be {@code null} or may not even implement the method)
   * @return the specific target method, or the original method if the
   * {@code targetClass} does not implement it
   */
  public static Method getMostSpecificMethod(Method method, @Nullable Class<?> targetClass) {
    if (targetClass != null && targetClass != method.getDeclaringClass()
            && (isOverridable(method, targetClass) || !method.getDeclaringClass().isAssignableFrom(targetClass))) {
      try {
        if (Modifier.isPublic(method.getModifiers())) {
          try {
            return targetClass.getMethod(method.getName(), method.getParameterTypes());
          }
          catch (NoSuchMethodException ex) {
            return method;
          }
        }
        else {
          Method specificMethod =
                  ReflectionUtils.findMethod(targetClass, method.getName(), method.getParameterTypes());
          return (specificMethod != null ? specificMethod : method);
        }
      }
      catch (SecurityException ex) {
        // Security settings are disallowing reflective access; fall back to 'method' below.
      }
    }
    return method;
  }

  /**
   * Determine a corresponding interface method for the given method handle, if possible.
   * <p>This is particularly useful for arriving at a public exported type on the Java
   * Module System which allows the method to be invoked via reflection without an illegal
   * access warning.
   *
   * @param method the method to be invoked, potentially from an implementation class
   * @param targetClass the target class to invoke the method on, or {@code null} if unknown
   * @return the corresponding interface method, or the original method if none found
   * @see #getPubliclyAccessibleMethodIfPossible(Method, Class)
   * @see #getMostSpecificMethod
   */
  public static Method getInterfaceMethodIfPossible(Method method, @Nullable Class<?> targetClass) {
    return getInterfaceMethodIfPossible(method, targetClass, false);
  }

  private static Method getInterfaceMethodIfPossible(Method method, @Nullable Class<?> targetClass,
          boolean requirePublicInterface) {

    Class<?> declaringClass = method.getDeclaringClass();
    if (!Modifier.isPublic(method.getModifiers()) || (declaringClass.isInterface() &&
            (!requirePublicInterface || Modifier.isPublic(declaringClass.getModifiers())))) {
      return method;
    }
    String methodName = method.getName();
    Class<?>[] parameterTypes = method.getParameterTypes();

    Map<Method, Method> methodCache = requirePublicInterface ? publicInterfaceMethodCache : interfaceMethodCache;
    // Try cached version of method in its declaring class
    Method result = methodCache.computeIfAbsent(method, key -> findInterfaceMethodIfPossible(
            methodName, parameterTypes, declaringClass, Object.class, requirePublicInterface));
    if (result == null && targetClass != null) {
      // No interface method found yet -> try given target class (possibly a subclass of the
      // declaring class, late-binding a base class method to a subclass-declared interface:
      // see e.g. HashMap.HashIterator.hasNext)
      result = findInterfaceMethodIfPossible(
              methodName, parameterTypes, targetClass, declaringClass, requirePublicInterface);
    }
    return (result != null ? result : method);
  }

  @Nullable
  private static Method findInterfaceMethodIfPossible(String methodName, Class<?>[] parameterTypes,
          Class<?> startClass, Class<?> endClass, boolean requirePublicInterface) {

    Class<?> current = startClass;
    while (current != null && current != endClass) {
      for (Class<?> ifc : current.getInterfaces()) {
        try {
          if (!requirePublicInterface || Modifier.isPublic(ifc.getModifiers())) {
            return ifc.getMethod(methodName, parameterTypes);
          }
        }
        catch (NoSuchMethodException ex) {
          // ignore
        }
      }
      current = current.getSuperclass();
    }
    return null;
  }

  /**
   * Get the closest publicly accessible method in the supplied method's type hierarchy that
   * has a method signature equivalent to the supplied method, if possible.
   * <p>This method recursively searches the class hierarchy and implemented interfaces for
   * an equivalent method that is {@code public}, declared in a {@code public} type, and
   * {@linkplain Module#isExported(String, Module) exported} to {@code infra-core}.
   * <p>If the supplied method is not {@code public} or is {@code static}, or if a publicly
   * accessible equivalent method cannot be found, the supplied method will be returned,
   * indicating that no such equivalent method exists. Consequently, callers of this method
   * must manually validate the accessibility of the returned method if public access is a
   * requirement.
   * <p>This is particularly useful for arriving at a public exported type on the Java
   * Module System which allows the method to be invoked via reflection without an illegal
   * access warning. This is also useful for invoking methods via a public API in bytecode
   * &mdash; for example, for use with the (SpEL) compiler.
   * For example, if a non-public class overrides {@code toString()}, this method will
   * traverse up the type hierarchy to find the first public type that declares the method
   * (if there is one). For {@code toString()}, it may traverse as far as {@link Object}.
   *
   * @param method the method to be invoked, potentially from an implementation class
   * @param targetClass the target class to invoke the method on, or {@code null} if unknown
   * @return the corresponding publicly accessible method, or the original method if none found
   * @see #getInterfaceMethodIfPossible(Method, Class)
   * @see #getMostSpecificMethod(Method, Class)
   */
  @SuppressWarnings("NullAway")
  public static Method getPubliclyAccessibleMethodIfPossible(Method method, @Nullable Class<?> targetClass) {
    Class<?> declaringClass = method.getDeclaringClass();
    // If the method is not public, or it's static, or its declaring class is public and exported
    // already, we can abort the search immediately (avoiding reflection as well as cache access).
    if (!Modifier.isPublic(method.getModifiers()) || Modifier.isStatic(method.getModifiers())
            || (Modifier.isPublic(declaringClass.getModifiers())
            && declaringClass.getModule().isExported(declaringClass.getPackageName(), ClassUtils.class.getModule()))) {
      return method;
    }

    Method interfaceMethod = getInterfaceMethodIfPossible(method, targetClass, true);
    // If we found a method in a public interface, return the interface method.
    if (interfaceMethod != method && interfaceMethod.getDeclaringClass().getModule().isExported(
            interfaceMethod.getDeclaringClass().getPackageName(), ClassUtils.class.getModule())) {
      return interfaceMethod;
    }

    // Bypass cache for java.lang.Object unless it is actually an overridable method declared there.
    if (declaringClass.getSuperclass() == Object.class && !ReflectionUtils.isObjectMethod(method)) {
      return method;
    }

    Method result = publiclyAccessibleMethodCache.computeIfAbsent(method,
            key -> findPubliclyAccessibleMethodIfPossible(key.getName(), key.getParameterTypes(), declaringClass));
    return result != null ? result : method;
  }

  private static @Nullable Method findPubliclyAccessibleMethodIfPossible(
          String methodName, Class<?>[] parameterTypes, Class<?> declaringClass) {

    Class<?> current = declaringClass.getSuperclass();
    while (current != null) {
      Method method = getMethodOrNull(current, methodName, parameterTypes);
      if (method == null) {
        break;
      }
      if (Modifier.isPublic(method.getDeclaringClass().getModifiers())
              && method.getDeclaringClass().getModule().isExported(
              method.getDeclaringClass().getPackageName(), ClassUtils.class.getModule())) {
        return method;
      }
      current = method.getDeclaringClass().getSuperclass();
    }
    return null;
  }

  /**
   * Determine whether the given method is overridable in the given target class.
   *
   * @param method the method to check
   * @param targetClass the target class to check against
   */
  private static boolean isOverridable(Method method, @Nullable Class<?> targetClass) {
    if ((method.getModifiers() & NON_OVERRIDABLE_MODIFIER) != 0) {
      return false;
    }
    if ((method.getModifiers() & OVERRIDABLE_MODIFIER) != 0) {
      return true;
    }
    return targetClass == null
            || ClassUtils.getPackageName(method.getDeclaringClass()).equals(ClassUtils.getPackageName(targetClass));
  }

  /**
   * Attempt to find a {@link Method} on the supplied class with the supplied name
   * and no parameters. Searches all superclasses up to {@code Object}.
   * <p>
   * Returns {@code null} if no {@link Method} can be found.
   *
   * @param clazz the class to introspect
   * @param name the name of the method
   * @return the Method object, or {@code null} if none found
   */
  @Nullable
  public static Method findMethod(Class<?> clazz, String name) {
    return findMethod(clazz, name, (Class<?>[]) null);
  }

  /**
   * Attempt to find a {@link Method} on the supplied class with the supplied name
   * and parameter types. Searches all superclasses up to {@code Object}.
   * <p>
   * Returns {@code null} if no {@link Method} can be found.
   *
   * @param clazz the class to introspect
   * @param name the name of the method
   * @param paramTypes the parameter types of the method (may be {@code null} to indicate
   * any signature)
   * @return the Method object, or {@code null} if none found
   */
  @Nullable
  public static Method findMethod(Class<?> clazz, String name, Class<?> @Nullable ... paramTypes) {
    Assert.notNull(clazz, "Class is required");
    Assert.notNull(name, "Method name is required");
    Class<?> searchType = clazz;
    while (searchType != null) {
      Method[] methods = searchType.isInterface() ? searchType.getMethods() : getDeclaredMethods(searchType, false);
      for (Method method : methods) {
        if (name.equals(method.getName())
                && (paramTypes == null || hasSameParams(method, paramTypes))) {
          return method;
        }
      }
      searchType = searchType.getSuperclass();
    }
    return null;
  }

  private static boolean hasSameParams(Method method, Class<?>[] paramTypes) {
    return paramTypes.length == method.getParameterCount()
            && Arrays.equals(paramTypes, method.getParameterTypes());
  }

  /**
   * Find the method from FunctionalInterface
   *
   * @throws IllegalArgumentException if given class is not a FunctionalInterface
   * @see FunctionalInterface
   */
  @SuppressWarnings("NullAway")
  public static Method findFunctionalInterfaceMethod(Class clazz) {
    if (clazz.isInterface()) {
      Method found = null;
      for (Method method : clazz.getDeclaredMethods()) {
        if (!method.isDefault()) {
          if (found != null) {
            throw new IllegalArgumentException("expecting exactly 1 method in " + clazz);
          }
          found = method;
        }
      }
      return found;
    }
    throw new IllegalArgumentException(clazz + " is not an interface");
  }

  /**
   * Invoke the specified {@link Method} against the supplied target object with
   * no arguments. The target object can be {@code null} when invoking a static
   * {@link Method}.
   * <p>
   * Thrown exceptions are handled via a call to
   * {@link #handleReflectionException}.
   *
   * @param method the method to invoke
   * @param target the target object to invoke the method on
   * @return the invocation result, if any
   * @see #invokeMethod(java.lang.reflect.Method, Object, Object[])
   */
  @Nullable
  public static Object invokeMethod(Method method, @Nullable Object target) {
    return invokeMethod(method, target, EMPTY_OBJECT_ARRAY);
  }

  /**
   * Invoke the specified {@link Method} against the supplied target object with
   * the supplied arguments. The target object can be {@code null} when invoking a
   * static {@link Method}.
   * <p>
   * Thrown exceptions are handled via a call to
   * {@link #handleReflectionException}.
   *
   * @param method the method to invoke
   * @param target the target object to invoke the method on
   * @param args the invocation arguments (may be {@code null})
   * @return the invocation result, if any
   */
  @Nullable
  public static Object invokeMethod(Method method, @Nullable Object target, @Nullable Object @Nullable ... args) {
    try {
      return method.invoke(target, args);
    }
    catch (Exception ex) {
      handleReflectionException(ex);
    }
    throw new IllegalStateException("Should never get here");
  }

  /**
   * Determine whether the given method explicitly declares the given exception or
   * one of its superclasses, which means that an exception of that type can be
   * propagated as-is within a reflective invocation.
   *
   * @param method the declaring method
   * @param exceptionType the exception to throw
   * @return {@code true} if the exception can be thrown as-is; {@code false} if
   * it needs to be wrapped
   */
  public static boolean declaresException(Method method, Class<?> exceptionType) {
    Assert.notNull(method, "Method is required");
    Class<?>[] declaredExceptions = method.getExceptionTypes();
    for (Class<?> declaredException : declaredExceptions) {
      if (declaredException.isAssignableFrom(exceptionType)) {
        return true;
      }
    }
    return false;
  }

  /**
   * Perform the given callback operation on all matching methods of the given
   * class, as locally declared or equivalent thereof (such as default methods on
   * Java 8 based interfaces that the given class implements).
   *
   * @param clazz the class to introspect
   * @param mc the callback to invoke for each method
   * @throws IllegalStateException if introspection fails
   * @see #doWithMethods
   */
  public static void doWithLocalMethods(Class<?> clazz, MethodCallback mc) {
    Method[] methods = getDeclaredMethods(clazz, false);
    for (Method method : methods) {
      try {
        mc.doWith(method);
      }
      catch (IllegalAccessException ex) {
        throw new IllegalStateException("Not allowed to access method '%s': %s".formatted(method.getName(), ex));
      }
    }
  }

  /**
   * Perform the given callback operation on all matching methods of the given
   * class and superclasses.
   * <p>
   * The same named method occurring on subclass and superclass will appear twice,
   * unless excluded by a {@link MethodFilter}.
   *
   * @param clazz the class to introspect
   * @param mc the callback to invoke for each method
   * @throws IllegalStateException if introspection fails
   * @see #doWithMethods(Class, MethodCallback, MethodFilter)
   */
  public static void doWithMethods(Class<?> clazz, MethodCallback mc) {
    doWithMethods(clazz, mc, null);
  }

  /**
   * Perform the given callback operation on all matching methods of the given
   * class and superclasses (or given interface and super-interfaces).
   * <p>
   * The same named method occurring on subclass and superclass will appear twice,
   * unless excluded by the specified {@link MethodFilter}.
   *
   * @param clazz the class to introspect
   * @param mc the callback to invoke for each method
   * @param mf the filter that determines the methods to apply the callback to
   * @throws IllegalStateException if introspection fails
   */
  public static void doWithMethods(Class<?> clazz, MethodCallback mc, @Nullable MethodFilter mf) {
    if (mf == USER_DECLARED_METHODS && clazz == Object.class) {
      // nothing to introspect
      return;
    }
    Method[] methods = getDeclaredMethods(clazz, false);
    for (Method method : methods) {
      if (mf != null && !mf.matches(method)) {
        continue;
      }
      try {
        mc.doWith(method);
      }
      catch (IllegalAccessException ex) {
        throw new IllegalStateException("Not allowed to access method '%s': %s".formatted(method.getName(), ex));
      }
    }
    // Keep backing up the inheritance hierarchy.
    if (clazz.getSuperclass() != null
            && (mf != USER_DECLARED_METHODS || clazz.getSuperclass() != Object.class)) {
      doWithMethods(clazz.getSuperclass(), mc, mf);
    }
    else if (clazz.isInterface()) {
      for (Class<?> superIfc : clazz.getInterfaces()) {
        doWithMethods(superIfc, mc, mf);
      }
    }
  }

  /**
   * Get all declared methods on the leaf class and all superclasses. Leaf class
   * methods are included first.
   *
   * @param leafClass the class to introspect
   * @throws IllegalStateException if introspection fails
   */
  public static Method[] getAllDeclaredMethods(Class<?> leafClass) {
    ArrayList<Method> methods = new ArrayList<>(32);
    doWithMethods(leafClass, methods::add);
    return toMethodArray(methods);
  }

  /**
   * Variant of {@link Class#getDeclaredMethods()} that uses a local cache in
   * order to avoid the JVM's SecurityManager check and new Method instances. In
   * addition, it also includes Java 8 default methods from locally implemented
   * interfaces, since those are effectively to be treated just like declared
   * methods.
   *
   * @param targetClass the class to introspect
   * @return the cached array of methods
   * @throws IllegalStateException if introspection fails
   * @see Class#getDeclaredMethods()
   */
  public static Method[] getDeclaredMethods(Class<?> targetClass) {
    return getDeclaredMethods(targetClass, true);
  }

  private static Method[] getDeclaredMethods(Class<?> targetClass, boolean defensive) {
    Assert.notNull(targetClass, "targetClass is required");
    Method[] result = DECLARED_METHODS_CACHE.get(targetClass);
    if (result == null) {
      try {
        Method[] declaredMethods = targetClass.getDeclaredMethods();
        List<Method> defaultMethods = findDefaultMethodsOnInterfaces(targetClass);
        if (defaultMethods != null) {
          result = new Method[declaredMethods.length + defaultMethods.size()];
          System.arraycopy(declaredMethods, 0, result, 0, declaredMethods.length);
          int index = declaredMethods.length;
          for (Method defaultMethod : defaultMethods) {
            result[index] = defaultMethod;
            index++;
          }
        }
        else {
          result = declaredMethods;
        }
        DECLARED_METHODS_CACHE.put(targetClass, (result.length == 0 ? EMPTY_METHOD_ARRAY : result));
      }
      catch (Throwable ex) {
        throw new IllegalStateException("Failed to introspect Class [%s] from ClassLoader [%s]"
                .formatted(targetClass.getName(), targetClass.getClassLoader()), ex);
      }
    }
    return (result.length == 0 || !defensive) ? result : result.clone();
  }

  @Nullable
  private static List<Method> findDefaultMethodsOnInterfaces(Class<?> clazz) {
    ArrayList<Method> result = null;
    for (Class<?> ifc : clazz.getInterfaces()) {
      for (Method ifcMethod : ifc.getMethods()) {
        if (ifcMethod.isDefault()) {
          if (result == null) {
            result = new ArrayList<>();
          }
          result.add(ifcMethod);
        }
      }
    }
    return result;
  }

  /**
   * Get the unique set of declared methods on the leaf class and all
   * superclasses. Leaf class methods are included first and while traversing the
   * superclass hierarchy any methods found with signatures matching a method
   * already included are filtered out.
   *
   * @param leafClass the class to introspect
   * @throws IllegalStateException if introspection fails
   */
  public static Method[] getUniqueDeclaredMethods(Class<?> leafClass) {
    return getUniqueDeclaredMethods(leafClass, null);
  }

  /**
   * Get the unique set of declared methods on the leaf class and all
   * superclasses. Leaf class methods are included first and while traversing the
   * superclass hierarchy any methods found with signatures matching a method
   * already included are filtered out.
   *
   * @param leafClass the class to introspect
   * @param mf the filter that determines the methods to take into account
   * @throws IllegalStateException if introspection fails
   */
  public static Method[] getUniqueDeclaredMethods(Class<?> leafClass, @Nullable MethodFilter mf) {
    ArrayList<Method> methods = new ArrayList<>(32);
    doWithMethods(leafClass, method -> {
      boolean knownSignature = false;
      Method methodBeingOverriddenWithCovariantReturnType = null;
      for (Method existingMethod : methods) {
        if (method.getName().equals(existingMethod.getName())
                && method.getParameterCount() == existingMethod.getParameterCount()
                && Arrays.equals(method.getParameterTypes(), existingMethod.getParameterTypes())) {
          // Is this a covariant return type situation?
          if (existingMethod.getReturnType() != method.getReturnType()
                  && existingMethod.getReturnType().isAssignableFrom(method.getReturnType())) {
            methodBeingOverriddenWithCovariantReturnType = existingMethod;
          }
          else {
            knownSignature = true;
          }
          break;
        }
      }
      if (methodBeingOverriddenWithCovariantReturnType != null) {
        methods.remove(methodBeingOverriddenWithCovariantReturnType);
      }
      if (!knownSignature && !isCglibRenamedMethod(method)) {
        methods.add(method);
      }
    }, mf);
    return toMethodArray(methods);
  }

  /**
   * Determine whether the given method is an "equals" method.
   *
   * @see java.lang.Object#equals(Object)
   */
  public static boolean isEqualsMethod(@Nullable Method method) {
    if (method == null || !method.getName().equals("equals")) {
      return false;
    }
    if (method.getParameterCount() != 1) {
      return false;
    }
    return method.getParameterTypes()[0] == Object.class;
  }

  /**
   * Determine whether the given method is a "hashCode" method.
   *
   * @see java.lang.Object#hashCode()
   */
  public static boolean isHashCodeMethod(@Nullable Method method) {
    return (method != null && method.getName().equals("hashCode") && method.getParameterCount() == 0);
  }

  /**
   * Determine whether the given method is a "toString" method.
   *
   * @see java.lang.Object#toString()
   */
  public static boolean isToStringMethod(@Nullable Method method) {
    return (method != null && method.getName().equals("toString") && method.getParameterCount() == 0);
  }

  /**
   * Determine whether the given method is originally declared by
   * {@link java.lang.Object}.
   */
  public static boolean isObjectMethod(@Nullable Method method) {
    return (method != null
            && (
            method.getDeclaringClass() == Object.class
                    || isEqualsMethod(method)
                    || isHashCodeMethod(method)
                    || isToStringMethod(method))
    );
  }

  /**
   * Determine whether the given method is a "finalize" method.
   *
   * @see java.lang.Object#finalize()
   */
  public static boolean isFinalizeMethod(@Nullable Method method) {
    return method != null
            && method.getName().equals("finalize")
            && method.getParameterCount() == 0;
  }

  /**
   * Determine whether the given method is a CGLIB 'renamed' method, following the
   * pattern "CGLIB$methodName$0".
   *
   * @param renamedMethod the method to check
   */
  public static boolean isCglibRenamedMethod(Method renamedMethod) {
    String name = renamedMethod.getName();
    if (name.startsWith(CGLIB_RENAMED_METHOD_PREFIX)) {
      int i = name.length() - 1;
      while (i >= 0 && Character.isDigit(name.charAt(i))) {
        i--;
      }
      return (i > CGLIB_RENAMED_METHOD_PREFIX.length() && (i < name.length() - 1) && name.charAt(i) == '$');
    }
    return false;
  }

  /**
   * Make the given method accessible, explicitly setting it accessible if
   * necessary. The {@code setAccessible(true)} method is only called when
   * actually necessary, to avoid unnecessary conflicts with a JVM SecurityManager
   * (if active).
   *
   * @param method the method to make accessible
   * @see java.lang.reflect.Method#setAccessible
   */
  @Nullable
  @Contract("null -> null")
  @SuppressWarnings("deprecation")
  public static Method makeAccessible(@Nullable Method method) {
    if (method != null && (!Modifier.isPublic(method.getModifiers()) ||
            !Modifier.isPublic(method.getDeclaringClass().getModifiers())) && !method.isAccessible()) {
      method.setAccessible(true);
    }
    return method;
  }

  /**
   * Copy the given {@code Collection} into a {@code Method} array.
   * <p>The {@code Collection} must contain {@code Method} elements only.
   *
   * @param collection the {@code Collection} to copy
   * @return the {@code Method} array
   * @see StringUtils#toStringArray(Collection)
   * @see ClassUtils#toClassArray(Collection)
   */
  public static Method[] toMethodArray(Collection<Method> collection) {
    return CollectionUtils.isEmpty(collection)
            ? EMPTY_METHOD_ARRAY
            : collection.toArray(new Method[collection.size()]);
  }

  // Field handling

  /**
   * Attempt to find a {@link Field field} on the supplied {@link Class} with the
   * supplied {@code name}. Searches all superclasses up to {@link Object}.
   *
   * @param clazz the class to introspect
   * @param name the name of the field
   * @return the corresponding Field object, or {@code null} if not found
   */
  @Nullable
  public static Field findField(Class<?> clazz, String name) {
    return findField(clazz, name, null);
  }

  /**
   * Attempt to find a {@link Field field} on the supplied {@link Class} with the
   * supplied {@code name} and/or {@link Class type}. Searches all superclasses up
   * to {@link Object}.
   *
   * @param clazz the class to introspect
   * @param name the name of the field (may be {@code null} if type is specified)
   * @param type the type of the field (may be {@code null} if name is specified)
   * @return the corresponding Field object, or {@code null} if not found
   */
  @Nullable
  public static Field findField(Class<?> clazz, @Nullable String name, @Nullable Class<?> type) {
    Assert.notNull(clazz, "Class is required");
    Assert.isTrue(name != null || type != null, "Either name or type of the field must be specified");
    Class<?> searchType = clazz;
    while (Object.class != searchType && searchType != null) {
      Field[] fields = getDeclaredFields(searchType);
      for (Field field : fields) {
        if ((name == null || name.equals(field.getName()))
                && (type == null || type.equals(field.getType()))) {
          return field;
        }
      }
      searchType = searchType.getSuperclass();
    }
    return null;
  }

  /**
   * Attempt to find a {@link Field field} on the supplied {@link Class} with the
   * supplied {@code name}. Searches all superclasses up to {@link Object}.
   *
   * @param clazz the class to introspect
   * @param name the name of the field (with upper/lower case to be ignored)
   * @return the corresponding Field object, or {@code null} if not found
   */
  @Nullable
  public static Field findFieldIgnoreCase(Class<?> clazz, String name) {
    Assert.notNull(clazz, "Class is required");
    Assert.notNull(name, "Name is required");
    Class<?> searchType = clazz;
    while (Object.class != searchType && searchType != null) {
      Field[] fields = getDeclaredFields(searchType);
      for (Field field : fields) {
        if (name.equalsIgnoreCase(field.getName())) {
          return field;
        }
      }
      searchType = searchType.getSuperclass();
    }
    return null;
  }

  /**
   * Set the field represented by the supplied {@linkplain Field field object} on
   * the specified {@linkplain Object target object} to the specified
   * {@code value}.
   * <p>
   * In accordance with {@link Field#set(Object, Object)} semantics, the new value
   * is automatically unwrapped if the underlying field has a primitive type.
   * <p>
   * This method does not support setting {@code static final} fields.
   * <p>
   * Thrown exceptions are handled via a call to
   * {@link #handleReflectionException(Exception)}.
   *
   * @param field the field to set
   * @param target the target object on which to set the field
   * @param value the value to set (may be {@code null})
   */
  public static void setField(Field field, Object target, @Nullable Object value) {
    try {
      field.set(target, value);
    }
    catch (IllegalAccessException ex) {
      handleReflectionException(ex);
    }
  }

  /**
   * Get the field represented by the supplied {@link Field field object} on the
   * specified {@link Object target object}. In accordance with
   * {@link Field#get(Object)} semantics, the returned value is automatically
   * wrapped if the underlying field has a primitive type.
   * <p>
   * Thrown exceptions are handled via a call to
   * {@link #handleReflectionException(Exception)}.
   *
   * @param field the field to get
   * @param target the target object from which to get the field
   * @return the field's current value
   */
  @Nullable
  public static Object getField(Field field, @Nullable Object target) {
    try {
      return field.get(target);
    }
    catch (IllegalAccessException ex) {
      handleReflectionException(ex);
    }
    throw new IllegalStateException("Should never get here");
  }

  /**
   * Invoke the given callback on all locally declared fields in the given class.
   *
   * @param clazz the target class to analyze
   * @param fc the callback to invoke for each field
   * @throws IllegalStateException if introspection fails
   * @see #doWithFields
   */
  public static void doWithLocalFields(Class<?> clazz, FieldCallback fc) {
    for (Field field : getDeclaredFields(clazz)) {
      try {
        fc.doWith(field);
      }
      catch (IllegalAccessException ex) {
        throw new IllegalStateException("Not allowed to access field '%s': %s".formatted(field.getName(), ex));
      }
    }
  }

  /**
   * Invoke the given callback on all fields in the target class, going up the
   * class hierarchy to get all declared fields.
   *
   * @param clazz the target class to analyze
   * @param fc the callback to invoke for each field
   * @throws IllegalStateException if introspection fails
   */
  public static void doWithFields(Class<?> clazz, FieldCallback fc) {
    doWithFields(clazz, fc, null);
  }

  /**
   * Invoke the given callback on all fields in the target class, going up the
   * class hierarchy to get all declared fields.
   *
   * @param clazz the target class to analyze
   * @param fc the callback to invoke for each field
   * @param ff the filter that determines the fields to apply the callback to
   * @throws IllegalStateException if introspection fails
   */
  public static void doWithFields(Class<?> clazz, FieldCallback fc, @Nullable FieldFilter ff) {
    // Keep backing up the inheritance hierarchy.
    Class<?> targetClass = clazz;
    do {
      Field[] fields = getDeclaredFields(targetClass);
      for (Field field : fields) {
        if (ff != null && !ff.matches(field)) {
          continue;
        }
        try {
          fc.doWith(field);
        }
        catch (IllegalAccessException ex) {
          throw new IllegalStateException("Not allowed to access field '%s': %s".formatted(field.getName(), ex));
        }
      }
      targetClass = targetClass.getSuperclass();
    }
    while (targetClass != null && targetClass != Object.class);
  }

  /**
   * This variant retrieves {@link Class#getDeclaredFields()} from a local cache
   * in order to avoid the JVM's SecurityManager check and defensive array
   * copying.
   *
   * @param clazz the class to introspect
   * @return the cached array of fields
   * @throws IllegalStateException if introspection fails
   * @see Class#getDeclaredFields()
   */
  public static Field[] getDeclaredFields(Class<?> clazz) {
    Assert.notNull(clazz, "Class is required");
    Field[] result = DECLARED_FIELDS_CACHE.get(clazz);
    if (result == null) {
      try {
        result = clazz.getDeclaredFields();
        DECLARED_FIELDS_CACHE.put(clazz, (result.length == 0 ? EMPTY_FIELD_ARRAY : result));
      }
      catch (Throwable ex) {
        throw new IllegalStateException("Failed to introspect Class [%s] from ClassLoader [%s]"
                .formatted(clazz.getName(), clazz.getClassLoader()), ex);
      }
    }
    return result;
  }

  /**
   * Given the source object and the destination, which must be the same class or
   * a subclass, copy all fields, including inherited fields. Designed to work on
   * objects with public no-arg constructors.
   *
   * @throws IllegalStateException if introspection fails
   */
  public static void shallowCopyFieldState(Object src, Object dest) {
    Assert.notNull(src, "Source for field copy cannot be null");
    Assert.notNull(dest, "Destination for field copy cannot be null");
    if (!src.getClass().isInstance(dest)) {
      throw new IllegalArgumentException("Destination class [%s] must be same or subclass as source class [%s]"
              .formatted(dest.getClass().getName(), src.getClass().getName()));
    }

    doWithFields(src.getClass(), field -> copyField(field, src, dest), COPYABLE_FIELDS);
  }

  /**
   * Copy a given field from the source object to the destination
   *
   * @param field target field property
   */
  public static void copyField(Field field, Object src, Object dest) {
    makeAccessible(field);
    setField(field, dest, getField(field, src));
  }

  /**
   * Make the given field accessible, explicitly setting it accessible if
   * necessary. The {@code setAccessible(true)} method is only called when
   * actually necessary, to avoid unnecessary conflicts with a JVM SecurityManager
   * (if active).
   *
   * @param field the field to make accessible
   * @see java.lang.reflect.Field#setAccessible
   */
  @Nullable
  @SuppressWarnings("deprecation")
  @Contract("null -> null")
  public static Field makeAccessible(@Nullable Field field) {
    if (field != null && (!Modifier.isPublic(field.getModifiers())
            || !Modifier.isPublic(field.getDeclaringClass().getModifiers())
            || Modifier.isFinal(field.getModifiers())) && !field.isAccessible()) {
      field.setAccessible(true);
    }
    return field;
  }

  /**
   * Determine whether the given field is a "public static final" constant.
   *
   * @param field the field to check
   */
  public static boolean isPublicStaticFinal(Field field) {
    int modifiers = field.getModifiers();
    return (Modifier.isPublic(modifiers) && Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers));
  }

  // Constructor handling

  /**
   * Obtain an accessible constructor for the given class and parameters.
   *
   * @param type the clazz to check
   * @param parameterTypes the parameter types of the desired constructor
   * @return the constructor reference
   * @throws NoSuchMethodException if no such constructor exists
   */
  public static <T> Constructor<T> accessibleConstructor(Class<T> type, Class<?>... parameterTypes) throws NoSuchMethodException {
    Constructor<T> ctor = type.getDeclaredConstructor(parameterTypes);
    makeAccessible(ctor);
    return ctor;
  }

  @Nullable
  @Contract("null -> null")
  @SuppressWarnings("deprecation")
  public static <T> Constructor<T> makeAccessible(@Nullable Constructor<T> constructor) {
    if (constructor != null && ((!Modifier.isPublic(constructor.getModifiers())
            || !Modifier.isPublic(constructor.getDeclaringClass().getModifiers()))
            && !constructor.isAccessible())) {
      constructor.setAccessible(true);
    }
    return constructor;
  }

  /**
   * Determine whether the given class has a declared constructor with the given signature.
   * <p>Essentially translates {@code NoSuchMethodException} to "false".
   *
   * @param clazz the clazz to analyze
   * @param paramTypes the parameter types of the method
   * @return whether the class has a corresponding constructor
   * @see Class#getDeclaredConstructor
   */
  public static boolean hasConstructor(Class<?> clazz, Class<?>... paramTypes) {
    return getConstructorIfAvailable(clazz, paramTypes) != null;
  }

  /**
   * Determine whether the given class has a declared constructor with the given signature,
   * and return it if available (else return {@code null}).
   * <p>Essentially translates {@code NoSuchMethodException} to {@code null}.
   *
   * @param clazz the clazz to analyze
   * @param paramTypes the parameter types of the method
   * @return the constructor, or {@code null} if not found
   * @see Class#getDeclaredConstructor
   */
  public static <T> @Nullable Constructor<T> getConstructorIfAvailable(Class<T> clazz, Class<?>... paramTypes) {
    Assert.notNull(clazz, "Class is required");
    try {
      return clazz.getDeclaredConstructor(paramTypes);
    }
    catch (NoSuchMethodException ex) {
      return null;
    }
  }

  /**
   * Obtain a declared constructor for the given class and parameters.
   * <p>Throws an {@link IllegalStateException} if no such constructor exists.
   *
   * @param type the class to check
   * @param parameterTypes the parameter types of the desired constructor
   * @return the constructor reference
   * @throws IllegalStateException if no suitable constructor is found
   * @see Class#getDeclaredConstructor
   */
  public static <T> Constructor<T> getConstructor(Class<T> type, Class<?> @Nullable ... parameterTypes) {
    Assert.notNull(type, "Class is required");
    try {
      return type.getDeclaredConstructor(parameterTypes);
    }
    catch (NoSuchMethodException e) {
      throw new IllegalStateException("No suitable constructor in " + type, e);
    }
  }

  public static <T> T invokeConstructor(Constructor<T> constructor, @Nullable Object @Nullable ... args) {
    try {
      return constructor.newInstance(args);
    }
    catch (Exception ex) {
      handleReflectionException(ex);
    }
    throw new IllegalStateException("Should never get here");
  }

  // Cache handling

  /**
   * Clear the internal method/field cache.
   */
  public static void clearCache() {
    DECLARED_FIELDS_CACHE.clear();
    DECLARED_METHODS_CACHE.clear();
  }

  /**
   * Find a method with the given method name and minimal parameters (best case: none),
   * declared on the given class or one of its superclasses. Prefers public methods,
   * but will return a protected, package access, or private method too.
   * <p>Checks {@code Class.getMethods} first, falling back to
   * {@code findDeclaredMethodWithMinimalParameters}. This allows for finding public
   * methods without issues even in environments with restricted Java security settings.
   *
   * @param clazz the class to check
   * @param methodName the name of the method to find
   * @return the Method object, or {@code null} if not found
   * @throws IllegalArgumentException if methods of the given name were found but
   * could not be resolved to a unique method with minimal parameters
   * @see Class#getMethods
   * @see #findDeclaredMethodWithMinimalParameters
   */
  @Nullable
  public static Method findMethodWithMinimalParameters(Class<?> clazz, String methodName)
          throws IllegalArgumentException {

    Method targetMethod = findMethodWithMinimalParameters(clazz.getMethods(), methodName);
    if (targetMethod == null) {
      targetMethod = findDeclaredMethodWithMinimalParameters(clazz, methodName);
    }
    return targetMethod;
  }

  /**
   * Find a method with the given method name and minimal parameters (best case: none),
   * declared on the given class or one of its superclasses. Will return a public,
   * protected, package access, or private method.
   * <p>Checks {@code Class.getDeclaredMethods}, cascading upwards to all superclasses.
   *
   * @param clazz the class to check
   * @param methodName the name of the method to find
   * @return the Method object, or {@code null} if not found
   * @throws IllegalArgumentException if methods of the given name were found but
   * could not be resolved to a unique method with minimal parameters
   * @see Class#getDeclaredMethods
   */
  @Nullable
  public static Method findDeclaredMethodWithMinimalParameters(Class<?> clazz, String methodName)
          throws IllegalArgumentException {

    Method targetMethod = findMethodWithMinimalParameters(clazz.getDeclaredMethods(), methodName);
    if (targetMethod == null && clazz.getSuperclass() != null) {
      targetMethod = findDeclaredMethodWithMinimalParameters(clazz.getSuperclass(), methodName);
    }
    return targetMethod;
  }

  /**
   * Find a method with the given method name and minimal parameters (best case: none)
   * in the given list of methods.
   *
   * @param methods the methods to check
   * @param methodName the name of the method to find
   * @return the Method object, or {@code null} if not found
   * @throws IllegalArgumentException if methods of the given name were found but
   * could not be resolved to a unique method with minimal parameters
   */
  @Nullable
  public static Method findMethodWithMinimalParameters(Method[] methods, String methodName)
          throws IllegalArgumentException {

    Method targetMethod = null;
    int numMethodsFoundWithCurrentMinimumArgs = 0;
    for (Method method : methods) {
      if (method.getName().equals(methodName)) {
        int numParams = method.getParameterCount();
        if (targetMethod == null || numParams < targetMethod.getParameterCount()) {
          targetMethod = method;
          numMethodsFoundWithCurrentMinimumArgs = 1;
        }
        else if (!method.isBridge() && targetMethod.getParameterCount() == numParams) {
          if (targetMethod.isBridge()) {
            // Prefer regular method over bridge...
            targetMethod = method;
          }
          else {
            // Additional candidate with same length
            numMethodsFoundWithCurrentMinimumArgs++;
          }
        }
      }
    }
    if (numMethodsFoundWithCurrentMinimumArgs > 1) {
      throw new IllegalArgumentException("""
              Cannot resolve method '%s' to a unique method. Attempted to resolve to overloaded method with the least \
              number of parameters but there were %d candidates.""".formatted(methodName, numMethodsFoundWithCurrentMinimumArgs));
    }
    return targetMethod;
  }

  // Accessor
  // --------------------------------

  /**
   * find getter method
   *
   */
  @Nullable
  public static Method getReadMethod(Field field) {
    Assert.notNull(field, "field is required");
    Class<?> type = field.getType();
    String propertyName = field.getName();
    return getReadMethod(field.getDeclaringClass(), type, propertyName);
  }

  /**
   * find getter method
   *
   */
  @Nullable
  public static Method getReadMethod(Class<?> declaredClass, @Nullable Class<?> type, String name) {
    String getterName = getterPropertyName(name, type);
    return findMethod(declaredClass, getterName, Constant.EMPTY_CLASSES);
  }

  /**
   * Returns the write method (setter) for the given field, if available.
   * This method is useful for reflective operations where property accessors
   * need to be dynamically resolved.
   *
   * <p>For example, given a class with a field and its corresponding setter:
   * <pre>{@code
   * public class Example {
   *   private String name;
   *
   *   public void setName(String name) {
   *     this.name = name;
   *   }
   * }
   * }</pre>
   * You can retrieve the setter method for the "name" field as follows:
   * <pre>{@code
   * Field field = Example.class.getDeclaredField("name");
   * Method writeMethod = getWriteMethod(field);
   * if (writeMethod != null) {
   *   System.out.println("Setter found: " + writeMethod.getName());
   * }
   * }</pre>
   *
   * @param field the field for which the write method is to be retrieved;
   * must not be null
   * @return the write method (setter) for the specified field, or null if
   * no such method exists in the declaring class
   */
  @Nullable
  public static Method getWriteMethod(Field field) {
    Assert.notNull(field, "field is required");
    Class<?> type = field.getType();
    String propertyName = field.getName();
    return getWriteMethod(field.getDeclaringClass(), type, propertyName);
  }

  /**
   * find setter method
   *
   */
  @Nullable
  public static Method getWriteMethod(Class<?> declaredClass, @Nullable Class<?> type, String name) {
    String setterName = setterPropertyName(name, type);
    if (type == null) {
      return getMethodIfAvailable(declaredClass, setterName, (Class<?>[]) null);
    }
    return findMethod(declaredClass, setterName, type);
  }

  /**
   * <pre>
   *   setterPropertyName("isName", boolean.class); -> setName
   *   setterPropertyName("isName", String.class); -> setIsName
   * </pre>
   */
  static String setterPropertyName(String name, @Nullable Class<?> type) {
    if (type == boolean.class && name.startsWith("is")) {
      name = name.substring(2);
    }
    return "set".concat(StringUtils.capitalize(name));
  }

  /**
   * <pre>
   * getterPropertyName("isName", boolean.class); -> isName
   * getterPropertyName("isName", String.class); -> getIsName
   * </pre>
   */
  static String getterPropertyName(String name, @Nullable Class<?> type) {
    if (type == boolean.class) {
      if (name.startsWith("is")) {
        return name;
      }
      return "is".concat(StringUtils.capitalize(name));
    }
    return "get".concat(StringUtils.capitalize(name));
  }

  /**
   * get property name from readMethod or writeMethod
   *
   * @param readMethod get method
   * @param writeMethod set method
   * @return property name
   */
  @Nullable
  public static String getPropertyName(@Nullable Method readMethod, @Nullable Method writeMethod) {
    if (readMethod != null) {
      String name = readMethod.getName();
      int index = 0;
      if (name.startsWith("get")) {
        index = isPlainPropertyAccessor(readMethod) ? 0 : 3;
      }
      else if (name.startsWith("is")) {
        index = isPlainPropertyAccessor(readMethod) ? 0 : 2;
      }
      return StringUtils.uncapitalize(name.substring(index));
    }
    else if (writeMethod != null) {
      if (writeMethod.getName().startsWith("set")) {
        return StringUtils.uncapitalize(writeMethod.getName().substring(3));
      }
    }
    return null;
  }

  private static boolean isPlainPropertyAccessor(Method method) {
    if (Modifier.isStatic(method.getModifiers()) || method.getParameterCount() > 0 || method.getReturnType() == void.class) {
      return false;
    }
    try {
      return !Modifier.isStatic(method.getDeclaringClass().getDeclaredField(method.getName()).getModifiers());
    }
    catch (Exception ex) {
      return false;
    }
  }

  //

  /**
   * Get {@link Parameter} index
   *
   * @param parameter {@link Parameter}
   */
  public static int getParameterIndex(Parameter parameter) {
    Executable executable = parameter.getDeclaringExecutable();
    Parameter[] allParams = executable.getParameters();
    // Try first with identity checks for greater performance.
    for (int i = 0; i < allParams.length; i++) {
      if (parameter == allParams[i]) {
        return i;
      }
    }
    // Potentially try again with object equality checks in order to avoid race
    // conditions while invoking java.lang.reflect.Executable.getParameters().
    for (int i = 0; i < allParams.length; i++) {
      if (parameter.equals(allParams[i])) {
        return i;
      }
    }
    throw new IllegalArgumentException(
            "Given parameter [%s] does not match any parameter in the declaring executable".formatted(parameter));
  }

  /**
   * Get {@link Parameter} with given {@code parameterIndex}
   *
   * @param executable {@link Method} or {@link Constructor}
   * @throws IllegalArgumentException parameter index is illegal
   */
  public static Parameter getParameter(Executable executable, int parameterIndex) {
    Assert.notNull(executable, "Executable is required");
    Parameter[] parameters = executable.getParameters();
    if (parameterIndex < 0 || parameterIndex >= parameters.length) {
      throw new IllegalArgumentException("parameter index is illegal");
    }
    return parameters[parameterIndex];
  }

  // newInstance

  /**
   * Get instance with bean class
   *
   * @param beanClassName bean class name string
   * @return the instance of target class
   * @throws ClassNotFoundException If the class was not found
   */
  public static <T> T newInstance(String beanClassName) throws ClassNotFoundException {
    return newInstance(ClassUtils.resolveClassName(beanClassName, null));
  }

  public static <T> T newInstance(Class<T> type) {
    return newInstance(type, null);
  }

  @SuppressWarnings("NullAway")
  public static <T> T newInstance(Class<T> type, Class @Nullable [] parameterTypes, @Nullable Object @Nullable ... args) {
    return invokeConstructor(getConstructor(type, parameterTypes), args);
  }

  @Nullable
  public static ProtectionDomain getProtectionDomain(@Nullable Class<?> source) {
    if (source == null) {
      return null;
    }
    return source.getProtectionDomain();
  }

  /**
   * Action to take on each method.
   */
  @FunctionalInterface
  public interface MethodCallback {

    /**
     * Perform an operation using the given method.
     *
     * @param method the method to operate on
     */
    void doWith(Method method) throws IllegalArgumentException, IllegalAccessException;
  }

  /**
   * Callback optionally used to filter methods to be operated on by a method
   * callback.
   */
  @FunctionalInterface
  public interface MethodFilter {

    /**
     * Determine whether the given method matches.
     *
     * @param method the method to check
     */
    boolean matches(Method method);

    /**
     * Create a composite filter based on this filter <em>and</em> the provided filter.
     * <p>If this filter does not match, the next filter will not be applied.
     *
     * @param next the next {@code MethodFilter}
     * @return a composite {@code MethodFilter}
     * @throws IllegalArgumentException if the MethodFilter argument is {@code null}
     */
    default MethodFilter and(MethodFilter next) {
      Assert.notNull(next, "Next MethodFilter is required");
      return method -> matches(method) && next.matches(method);
    }
  }

  /**
   * Callback interface invoked on each field in the hierarchy.
   */
  @FunctionalInterface
  public interface FieldCallback {

    /**
     * Perform an operation using the given field.
     *
     * @param field the field to operate on
     */
    void doWith(Field field) throws IllegalArgumentException, IllegalAccessException;
  }

  /**
   * Callback optionally used to filter fields to be operated on by a field
   * callback.
   */
  @FunctionalInterface
  public interface FieldFilter {

    /**
     * Determine whether the given field matches.
     *
     * @param field the field to check
     */
    boolean matches(Field field);

    /**
     * Create a composite filter based on this filter <em>and</em> the provided filter.
     * <p>If this filter does not match, the next filter will not be applied.
     *
     * @param next the next {@code FieldFilter}
     * @return a composite {@code FieldFilter}
     * @throws IllegalArgumentException if the FieldFilter argument is {@code null}
     */
    default FieldFilter and(FieldFilter next) {
      Assert.notNull(next, "Next FieldFilter is required");
      return field -> matches(field) && next.matches(field);
    }

  }

}
