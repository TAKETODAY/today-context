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

package infra.context.properties.bind.validation;

import org.jspecify.annotations.Nullable;

import java.io.Serial;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import infra.beans.NotReadablePropertyException;
import infra.context.properties.bind.AbstractBindHandler;
import infra.context.properties.bind.BindContext;
import infra.context.properties.bind.BindHandler;
import infra.context.properties.bind.Bindable;
import infra.context.properties.bind.DataObjectPropertyName;
import infra.context.properties.source.ConfigurationProperty;
import infra.context.properties.source.ConfigurationPropertyName;
import infra.core.ResolvableType;
import infra.util.ObjectUtils;
import infra.validation.AbstractBindingResult;
import infra.validation.BeanPropertyBindingResult;
import infra.validation.Validator;

/**
 * {@link BindHandler} to apply {@link Validator Validators} to bound results.
 *
 * @author Phillip Webb
 * @author Madhura Bhave
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class ValidationBindHandler extends AbstractBindHandler {

  private final Validator[] validators;

  private final Map<ConfigurationPropertyName, ResolvableType> boundTypes = new LinkedHashMap<>();

  private final Map<ConfigurationPropertyName, Object> boundResults = new LinkedHashMap<>();

  private final Set<ConfigurationProperty> boundProperties = new LinkedHashSet<>();

  @Nullable
  private BindValidationException exception;

  public ValidationBindHandler(Validator... validators) {
    this.validators = validators;
  }

  public ValidationBindHandler(BindHandler parent, Validator... validators) {
    super(parent);
    this.validators = validators;
  }

  @Nullable
  @Override
  public <T> Bindable<T> onStart(ConfigurationPropertyName name, Bindable<T> target, BindContext context) {
    this.boundTypes.put(name, target.getType());
    return super.onStart(name, target, context);
  }

  @Nullable
  @Override
  public Object onSuccess(ConfigurationPropertyName name, Bindable<?> target, BindContext context, Object result) {
    this.boundResults.put(name, result);
    if (context.getConfigurationProperty() != null) {
      this.boundProperties.add(context.getConfigurationProperty());
    }
    return super.onSuccess(name, target, context, result);
  }

  @Nullable
  @Override
  public Object onFailure(ConfigurationPropertyName name, Bindable<?> target, BindContext context, Exception error)
          throws Exception {
    Object result = super.onFailure(name, target, context, error);
    if (result != null) {
      clear();
      this.boundResults.put(name, result);
    }
    validate(name, target, context, result);
    return result;
  }

  private void clear() {
    this.boundTypes.clear();
    this.boundResults.clear();
    this.boundProperties.clear();
    this.exception = null;
  }

  @Override
  public void onFinish(ConfigurationPropertyName name, Bindable<?> target, BindContext context, @Nullable Object result)
          throws Exception {
    validate(name, target, context, result);
    super.onFinish(name, target, context, result);
  }

  @SuppressWarnings("NullAway")
  private void validate(ConfigurationPropertyName name, Bindable<?> target, BindContext context, @Nullable Object result) {
    if (this.exception == null) {
      Object validationTarget = getValidationTarget(target, context, result);
      Class<?> validationType = target.getBoxedType().resolve();
      if (validationTarget != null && validationType != null) {
        validateAndPush(name, validationTarget, validationType);
      }
    }
    if (context.getDepth() == 0 && this.exception != null) {
      throw this.exception;
    }
  }

  @Nullable
  private Object getValidationTarget(Bindable<?> target, BindContext context, @Nullable Object result) {
    if (result != null) {
      return result;
    }
    if (context.getDepth() == 0 && target.getValue() != null) {
      return target.getValue().get();
    }
    return null;
  }

  private void validateAndPush(ConfigurationPropertyName name, Object target, Class<?> type) {
    ValidationResult result = null;
    for (Validator validator : validators) {
      if (validator.supports(type)) {
        if (result == null) {
          result = new ValidationResult(name, target);
        }
        validator.validate(target, result);
      }
    }
    if (result != null && result.hasErrors()) {
      this.exception = new BindValidationException(result.getValidationErrors());
    }
  }

  /**
   * {@link AbstractBindingResult} implementation backed by the bound properties.
   */
  private class ValidationResult extends BeanPropertyBindingResult {

    @Serial
    private static final long serialVersionUID = 1L;

    private final ConfigurationPropertyName name;

    protected ValidationResult(ConfigurationPropertyName name, Object target) {
      super(target, "");
      this.name = name;
    }

    @Override
    public String getObjectName() {
      return this.name.toString();
    }

    @Nullable
    @Override
    public Class<?> getFieldType(@Nullable String field) {
      ResolvableType type = getBoundField(ValidationBindHandler.this.boundTypes, field);
      Class<?> resolved = (type != null) ? type.resolve() : null;
      if (resolved != null) {
        return resolved;
      }
      return super.getFieldType(field);
    }

    @Nullable
    @Override
    protected Object getActualFieldValue(String field) {
      Object boundField = getBoundField(ValidationBindHandler.this.boundResults, field);
      if (boundField != null) {
        return boundField;
      }
      try {
        return super.getActualFieldValue(field);
      }
      catch (Exception ex) {
        if (isPropertyNotReadable(ex)) {
          return null;
        }
        throw ex;
      }
    }

    private boolean isPropertyNotReadable(Throwable ex) {
      while (ex != null) {
        if (ex instanceof NotReadablePropertyException) {
          return true;
        }
        ex = ex.getCause();
      }
      return false;
    }

    @Nullable
    private <T> T getBoundField(Map<ConfigurationPropertyName, T> boundFields, @Nullable String field) {
      if (field == null) {
        return null;
      }
      try {
        ConfigurationPropertyName name = getName(field);
        T bound = boundFields.get(name);
        if (bound != null) {
          return bound;
        }
        if (name.hasIndexedElement()) {
          for (Map.Entry<ConfigurationPropertyName, T> entry : boundFields.entrySet()) {
            if (isFieldNameMatch(entry.getKey(), name)) {
              return entry.getValue();
            }
          }
        }
      }
      catch (Exception ignored) {
      }
      return null;
    }

    private boolean isFieldNameMatch(ConfigurationPropertyName name, ConfigurationPropertyName fieldName) {
      if (name.getNumberOfElements() != fieldName.getNumberOfElements()) {
        return false;
      }
      for (int i = 0; i < name.getNumberOfElements(); i++) {
        String element = name.getElement(i, ConfigurationPropertyName.Form.ORIGINAL);
        String fieldElement = fieldName.getElement(i, ConfigurationPropertyName.Form.ORIGINAL);
        if (!ObjectUtils.nullSafeEquals(element, fieldElement)) {
          return false;
        }
      }
      return true;
    }

    private ConfigurationPropertyName getName(String field) {
      return this.name.append(DataObjectPropertyName.toDashedForm(field));
    }

    ValidationErrors getValidationErrors() {
      Set<ConfigurationProperty> boundProperties = ValidationBindHandler.this.boundProperties.stream()
              .filter((property) -> this.name.isAncestorOf(property.getName()))
              .collect(Collectors.toCollection(LinkedHashSet::new));
      return new ValidationErrors(this.name, boundProperties, getAllErrors());
    }

  }

}
