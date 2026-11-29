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

package infra.beans.support;

import org.jspecify.annotations.Nullable;

import java.beans.PropertyEditor;
import java.lang.reflect.Method;

import infra.beans.BeanWrapperImpl;
import infra.beans.PropertyEditorRegistry;
import infra.beans.SimpleTypeConverter;
import infra.beans.TypeConverter;
import infra.beans.TypeMismatchException;
import infra.util.Assert;
import infra.util.ReflectionUtils;
import infra.util.ReflectiveMethodInvoker;

/**
 * Subclass of {@link ReflectiveMethodInvoker} that tries to convert the given
 * arguments for the actual target method via a {@link TypeConverter}.
 *
 * <p>Supports flexible argument conversions, in particular for
 * invoking a specific overloaded method.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see BeanWrapperImpl#convertIfNecessary
 * @since 1.0
 */
public class ArgumentConvertingMethodInvoker extends ReflectiveMethodInvoker {

  @Nullable
  private TypeConverter typeConverter;

  private boolean useDefaultConverter = true;

  /**
   * Set a TypeConverter to use for argument type conversion.
   * <p>Default is a {@link SimpleTypeConverter}.
   * Can be overridden with any TypeConverter implementation, typically
   * a pre-configured SimpleTypeConverter or a BeanWrapperImpl instance.
   *
   * @see SimpleTypeConverter
   * @see BeanWrapperImpl
   */
  public void setTypeConverter(@Nullable TypeConverter typeConverter) {
    this.typeConverter = typeConverter;
    this.useDefaultConverter = (typeConverter == null);
  }

  /**
   * Return the TypeConverter used for argument type conversion.
   * <p>Can be cast to {@link PropertyEditorRegistry}
   * if direct access to the underlying PropertyEditors is desired
   * (provided that the present TypeConverter actually implements the
   * PropertyEditorRegistry interface).
   */
  @Nullable
  public TypeConverter getTypeConverter() {
    if (this.typeConverter == null && this.useDefaultConverter) {
      this.typeConverter = getDefaultTypeConverter();
    }
    return this.typeConverter;
  }

  /**
   * Obtain the default TypeConverter for this method invoker.
   * <p>Called if no explicit TypeConverter has been specified.
   * The default implementation builds a
   * {@link SimpleTypeConverter}.
   * Can be overridden in subclasses.
   */
  protected TypeConverter getDefaultTypeConverter() {
    return new SimpleTypeConverter();
  }

  /**
   * Register the given custom property editor for all properties of the given type.
   * <p>Typically used in conjunction with the default
   * {@link SimpleTypeConverter}; will work with any
   * TypeConverter that implements the PropertyEditorRegistry interface as well.
   *
   * @param requiredType type of the property
   * @param propertyEditor editor to register
   * @see #setTypeConverter
   * @see PropertyEditorRegistry#registerCustomEditor
   */
  public void registerCustomEditor(Class<?> requiredType, PropertyEditor propertyEditor) {
    TypeConverter converter = getTypeConverter();
    if (!(converter instanceof PropertyEditorRegistry)) {
      throw new IllegalStateException(
              "TypeConverter does not implement PropertyEditorRegistry interface: " + converter);
    }
    ((PropertyEditorRegistry) converter).registerCustomEditor(requiredType, propertyEditor);
  }

  /**
   * This implementation looks for a method with matching parameter types.
   *
   * @see #doFindMatchingMethod
   */
  @Override
  @Nullable
  protected Method findMatchingMethod() {
    Method matchingMethod = super.findMatchingMethod();
    // Second pass: look for method where arguments can be converted to parameter types.
    if (matchingMethod == null) {
      // Interpret argument array as individual method arguments.
      matchingMethod = doFindMatchingMethod(getArguments());
    }
    if (matchingMethod == null) {
      // Interpret argument array as single method argument of array type.
      matchingMethod = doFindMatchingMethod(new Object[] { getArguments() });
    }
    return matchingMethod;
  }

  /**
   * Actually find a method with matching parameter type, i.e. where each
   * argument value is assignable to the corresponding parameter type.
   *
   * @param arguments the argument values to match against method parameters
   * @return a matching method, or {@code null} if none
   */
  @Nullable
  @SuppressWarnings("NullAway")
  protected Method doFindMatchingMethod(@Nullable Object[] arguments) {
    TypeConverter converter = getTypeConverter();
    if (converter != null) {
      String targetMethod = getTargetMethod();
      Method matchingMethod = null;
      int argCount = arguments.length;
      Class<?> targetClass = getTargetClass();
      Assert.state(targetClass != null, "No target class set");
      Method[] candidates = ReflectionUtils.getAllDeclaredMethods(targetClass);
      int minTypeDiffWeight = Integer.MAX_VALUE;
      @Nullable Object[] argumentsToUse = null;
      for (Method candidate : candidates) {
        if (candidate.getName().equals(targetMethod)) {
          // Check if the inspected method has the correct number of parameters.
          int parameterCount = candidate.getParameterCount();
          if (parameterCount == argCount) {
            Class<?>[] paramTypes = candidate.getParameterTypes();
            @Nullable Object[] convertedArguments = new Object[argCount];
            boolean match = true;
            for (int j = 0; j < argCount && match; j++) {
              // Verify that the supplied argument is assignable to the method parameter.
              try {
                convertedArguments[j] = converter.convertIfNecessary(arguments[j], paramTypes[j]);
              }
              catch (TypeMismatchException ex) {
                // Ignore -> simply doesn't match.
                match = false;
              }
            }
            if (match) {
              int typeDiffWeight = getTypeDifferenceWeight(paramTypes, convertedArguments);
              if (typeDiffWeight < minTypeDiffWeight) {
                minTypeDiffWeight = typeDiffWeight;
                matchingMethod = candidate;
                argumentsToUse = convertedArguments;
              }
            }
          }
        }
      }
      if (matchingMethod != null) {
        setArguments(argumentsToUse);
        return matchingMethod;
      }
    }
    return null;
  }

}
