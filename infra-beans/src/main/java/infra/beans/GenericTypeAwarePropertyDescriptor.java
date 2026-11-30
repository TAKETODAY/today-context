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

package infra.beans;

import org.jspecify.annotations.Nullable;

import java.beans.IntrospectionException;
import java.beans.PropertyDescriptor;
import java.lang.reflect.Method;
import java.util.HashSet;
import java.util.Set;

import infra.core.BridgeMethodResolver;
import infra.core.GenericTypeResolver;
import infra.core.MethodParameter;
import infra.util.ObjectUtils;
import infra.util.ReflectionUtils;

/**
 * Extension of the standard JavaBeans {@link PropertyDescriptor} class,
 * overriding {@code getPropertyType()} such that a generically declared
 * type variable will be resolved against the containing bean class.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
final class GenericTypeAwarePropertyDescriptor extends PropertyDescriptor {

  private final Class<?> beanClass;

  @Nullable
  private final Method readMethod;

  @Nullable
  private final Method writeMethod;

  @Nullable
  private volatile Set<Method> ambiguousWriteMethods;

  @Nullable
  private MethodParameter writeMethodParameter;

  @Nullable
  private Class<?> propertyType;

  @Nullable
  private final Class<?> propertyEditorClass;

  public GenericTypeAwarePropertyDescriptor(Class<?> beanClass, String propertyName,
          @Nullable Method readMethod, @Nullable Method writeMethod, @Nullable Class<?> propertyEditorClass)
          throws IntrospectionException //
  {
    super(propertyName, null, null);
    this.beanClass = beanClass;

    readMethod = readMethod != null ? BridgeMethodResolver.findBridgedMethod(readMethod) : null;
    writeMethod = writeMethod != null ? BridgeMethodResolver.findBridgedMethod(writeMethod) : null;
    if (writeMethod == null && readMethod != null) {
      // Fallback: Original JavaBeans introspection might not have found matching setter
      // method due to lack of bridge method resolution, in case of the getter using a
      // covariant return type whereas the setter is defined for the concrete property type.
      Method candidate = ReflectionUtils.getWriteMethod(beanClass, null, propertyName);
      if (candidate != null && candidate.getParameterCount() == 1) {
        writeMethod = candidate;
      }
    }
    this.readMethod = readMethod;
    this.writeMethod = writeMethod;

    if (writeMethod != null) {
      if (readMethod == null) {
        // Write method not matched against read method: potentially ambiguous through
        // several overloaded variants, in which case an arbitrary winner has been chosen
        // by the JDK's JavaBeans Introspector...
        HashSet<Method> ambiguousCandidates = new HashSet<>();
        for (Method method : beanClass.getMethods()) {
          if (method.getName().equals(writeMethod.getName())
                  && !method.equals(writeMethod) && !method.isBridge()
                  && method.getParameterCount() == writeMethod.getParameterCount()) {
            ambiguousCandidates.add(method);
          }
        }
        if (!ambiguousCandidates.isEmpty()) {
          this.ambiguousWriteMethods = ambiguousCandidates;
        }
      }
      this.writeMethodParameter = new MethodParameter(writeMethod, 0).withContainingClass(this.beanClass);
    }

    if (readMethod != null) {
      this.propertyType = GenericTypeResolver.resolveReturnType(readMethod, this.beanClass);
    }
    else if (writeMethodParameter != null) {
      this.propertyType = this.writeMethodParameter.getParameterType();
    }

    this.propertyEditorClass = propertyEditorClass;
  }

  public Class<?> getBeanClass() {
    return this.beanClass;
  }

  @Override
  @Nullable
  public Method getReadMethod() {
    return this.readMethod;
  }

  @Override
  @Nullable
  public Method getWriteMethod() {
    return this.writeMethod;
  }

  public boolean hasUniqueWriteMethod() {
    return (this.writeMethod != null && this.ambiguousWriteMethods == null);
  }

  public @Nullable Method getWriteMethodFallback(@Nullable Class<?> valueType) {
    Set<Method> candidates = this.ambiguousWriteMethods;
    if (candidates != null) {
      for (Method method : candidates) {
        Class<?> parameterType = method.getParameterTypes()[0];
        if (valueType != null ? parameterType.isAssignableFrom(valueType) : !parameterType.isPrimitive()) {
          return method;
        }
      }
    }
    return null;
  }

  public @Nullable Method getUniqueWriteMethodFallback() {
    Set<Method> candidates = this.ambiguousWriteMethods;
    return candidates != null && candidates.size() == 1 ? candidates.iterator().next() : null;
  }

  @Nullable
  public MethodParameter getWriteMethodParameter() {
    return this.writeMethodParameter;
  }

  @Override
  @Nullable
  public Class<?> getPropertyType() {
    return this.propertyType;
  }

  @Override
  @Nullable
  public Class<?> getPropertyEditorClass() {
    return this.propertyEditorClass;
  }

  @Override
  public boolean equals(@Nullable Object other) {
    if (this == other) {
      return true;
    }
    if (!(other instanceof GenericTypeAwarePropertyDescriptor otherPd)) {
      return false;
    }
    return (getBeanClass().equals(otherPd.getBeanClass()) && PropertyDescriptorUtils.equals(this, otherPd));
  }

  @Override
  public int hashCode() {
    int hashCode = getBeanClass().hashCode();
    hashCode = 29 * hashCode + ObjectUtils.nullSafeHashCode(getReadMethod());
    hashCode = 29 * hashCode + ObjectUtils.nullSafeHashCode(getWriteMethod());
    return hashCode;
  }

}
