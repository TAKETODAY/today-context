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

package infra.context.properties.bind;

import org.jspecify.annotations.Nullable;

import java.lang.annotation.Annotation;
import java.lang.reflect.Array;
import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.Parameter;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import infra.beans.BeanUtils;
import infra.context.properties.source.ConfigurationPropertyName;
import infra.core.MethodParameter;
import infra.core.ParameterNameDiscoverer;
import infra.core.ResolvableType;
import infra.core.annotation.MergedAnnotation;
import infra.core.annotation.MergedAnnotations;
import infra.core.conversion.ConversionException;
import infra.util.Assert;
import infra.lang.NullValue;
import infra.logging.LogMessage;
import infra.logging.Logger;
import infra.logging.LoggerFactory;
import infra.util.CollectionUtils;

/**
 * {@link DataObjectBinder} for immutable value objects.
 *
 * @author Madhura Bhave
 * @author Stephane Nicoll
 * @author Phillip Webb
 * @author Scott Frederick
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ValueObjectBinder implements DataObjectBinder {

  private static final Logger logger = LoggerFactory.getLogger(ValueObjectBinder.class);

  private final BindConstructorProvider constructorProvider;

  ValueObjectBinder(BindConstructorProvider constructorProvider) {
    this.constructorProvider = constructorProvider;
  }

  @Override
  public <T> @Nullable T bind(ConfigurationPropertyName name, Bindable<T> target, Binder.Context context,
          DataObjectPropertyBinder propertyBinder, boolean fallbackToDefaultValue) {
    ValueObject<T> valueObject = ValueObject.get(target, context, this.constructorProvider, Discoverer.LENIENT);
    if (valueObject != null) {
      Class<?> targetType = target.getType().resolve();
      Assert.state(targetType != null, "'targetType' is required");
      context.pushConstructorBoundTypes(targetType);
      List<ConstructorParameter> parameters = valueObject.getConstructorParameters();
      List<@Nullable Object> args = new ArrayList<>(parameters.size());
      boolean bound = false;
      for (ConstructorParameter parameter : parameters) {
        Object arg = parameter.bind(propertyBinder);
        bound = bound || arg != null;
        arg = (arg != null) ? arg : getDefaultValue(context, parameter);
        args.add(arg);
      }
      context.clearConfigurationProperty();
      context.popConstructorBoundTypes();
      if (bound) {
        return valueObject.instantiate(args);
      }
    }
    if (fallbackToDefaultValue) {
      return getNewDefaultValueInstanceIfPossible(context, target.getType());
    }
    return null;
  }

  @Override
  public <T> @Nullable T create(Bindable<T> target, Binder.Context context) {
    ValueObject<T> valueObject = ValueObject.get(target, context, this.constructorProvider, Discoverer.LENIENT);
    if (valueObject == null) {
      return null;
    }
    List<ConstructorParameter> parameters = valueObject.getConstructorParameters();
    ArrayList<Object> args = new ArrayList<>(parameters.size());
    for (ConstructorParameter parameter : parameters) {
      args.add(getDefaultValue(context, parameter));
    }
    return valueObject.instantiate(args);
  }

  @Override
  public <T> void onUnableToCreateInstance(Bindable<T> target, Binder.Context context, RuntimeException exception) {
    try {
      ValueObject.get(target, context, this.constructorProvider, Discoverer.STRICT);
    }
    catch (Exception ex) {
      exception.addSuppressed(ex);
    }
  }

  @Nullable
  private <T> T getDefaultValue(Binder.Context context, ConstructorParameter parameter) {
    ResolvableType type = parameter.type;
    Annotation[] annotations = parameter.annotations;
    for (Annotation annotation : annotations) {
      if (annotation instanceof DefaultValue defaultValueAnnotation) {
        String[] defaultValue = defaultValueAnnotation.value();
        if (defaultValue.length == 0) {
          return getNewDefaultValueInstanceIfPossible(context, type);
        }
        return convertDefaultValue(context.getConverter(),
                resolveDefaultValue(context.getPlaceholdersResolver(), defaultValue), type, annotations);
      }
    }
    return null;
  }

  private String[] resolveDefaultValue(PlaceholdersResolver resolver, String[] defaultValue) {
    String[] resolved = new String[defaultValue.length];
    for (int i = 0; i < defaultValue.length; i++) {
      Object value = resolver.resolvePlaceholders(defaultValue[i]);
      resolved[i] = String.valueOf(value);
    }
    return resolved;
  }

  @Nullable
  private <T> T convertDefaultValue(BindConverter converter,
          String[] defaultValue, ResolvableType type, Annotation[] annotations) {
    try {
      return converter.convert(defaultValue, type, annotations);
    }
    catch (ConversionException ex) {
      // Try again in case ArrayToObjectConverter is not in play
      if (defaultValue.length == 1) {
        return converter.convert(defaultValue[0], type, annotations);
      }
      throw ex;
    }
  }

  @Nullable
  @SuppressWarnings("unchecked")
  private <T> T getNewDefaultValueInstanceIfPossible(Binder.Context context, ResolvableType type) {
    Class<T> resolved = (Class<T>) type.resolve();
    if (!(resolved == null || isEmptyDefaultValueAllowed(resolved))) {
      throw new IllegalStateException("Parameter of type %s must have a non-empty default value.".formatted(type));
    }
    if (resolved != null) {
      if (Optional.class == resolved) {
        return (T) Optional.empty();
      }
      if (Collection.class.isAssignableFrom(resolved)) {
        return (T) CollectionUtils.createCollection(resolved, 0);
      }
      if (EnumMap.class.isAssignableFrom(resolved)) {
        Class<?> keyType = type.asMap().resolveGeneric(0);
        return (T) CollectionUtils.createMap(resolved, keyType, 0);
      }
      if (Map.class.isAssignableFrom(resolved)) {
        return (T) CollectionUtils.createMap(resolved, 0);
      }
      if (resolved.isArray()) {
        return (T) Array.newInstance(resolved.getComponentType(), 0);
      }
    }
    T instance = create(Bindable.of(type), context);
    if (instance != null) {
      return instance;
    }
    return resolved != null ? BeanUtils.newInstance(resolved) : null;
  }

  private boolean isEmptyDefaultValueAllowed(Class<?> type) {
    return (Optional.class == type || isAggregate(type))
            || !(type.isPrimitive() || type.isEnum() || type.getName().startsWith("java.lang"));
  }

  private boolean isAggregate(Class<?> type) {
    return type.isArray() || Map.class.isAssignableFrom(type) || Collection.class.isAssignableFrom(type);
  }

  /**
   * The value object being bound.
   *
   * @param <T> the value object type
   */
  private abstract static class ValueObject<T> {

    private final Constructor<T> constructor;

    protected ValueObject(Constructor<T> constructor) {
      this.constructor = constructor;
    }

    T instantiate(List<@Nullable Object> args) {
      return BeanUtils.newInstance(this.constructor, args.toArray());
    }

    abstract List<ConstructorParameter> getConstructorParameters();

    @Nullable
    @SuppressWarnings("unchecked")
    static <T> ValueObject<T> get(Bindable<T> bindable, Binder.Context context,
            BindConstructorProvider constructorProvider, ParameterNameDiscoverer parameterNameDiscoverer) {
      Class<T> resolvedType = (Class<T>) bindable.getType().resolve();
      if (resolvedType == null || resolvedType.isEnum() || Modifier.isAbstract(resolvedType.getModifiers())) {
        return null;
      }
      Map<CacheKey, Object> cache = getCache(context);
      CacheKey cacheKey = new CacheKey(bindable, constructorProvider, parameterNameDiscoverer);
      Object valueObject = cache.get(cacheKey);
      if (valueObject == null) {
        Constructor<?> bindConstructor = constructorProvider.getBindConstructor(bindable, context.isNestedConstructorBinding());
        if (bindConstructor != null) {
          valueObject = DefaultValueObject.get(bindConstructor, bindable.getType(), parameterNameDiscoverer);
        }
        cache.put(cacheKey, valueObject != null ? valueObject : NullValue.INSTANCE);
      }
      return valueObject != NullValue.INSTANCE ? (ValueObject<T>) valueObject : null;
    }

    @SuppressWarnings("unchecked")
    private static Map<CacheKey, Object> getCache(Binder.Context context) {
      Map<CacheKey, Object> cache = (Map<CacheKey, Object>) context.getCache().get(ValueObject.class);
      if (cache == null) {
        cache = new ConcurrentHashMap<>();
        context.getCache().put(ValueObject.class, cache);
      }
      return cache;
    }

    private record CacheKey(Bindable<?> bindable, BindConstructorProvider constructorProvider,
            ParameterNameDiscoverer parameterNameDiscoverer) {

    }

  }

  /**
   * A default {@link ValueObject} implementation that uses only standard Java
   * reflection calls.
   */
  private static final class DefaultValueObject<T> extends ValueObject<T> {

    private final List<ConstructorParameter> constructorParameters;

    private DefaultValueObject(Constructor<T> constructor, List<ConstructorParameter> constructorParameters) {
      super(constructor);
      this.constructorParameters = constructorParameters;
    }

    @Override
    List<ConstructorParameter> getConstructorParameters() {
      return this.constructorParameters;
    }

    @Nullable
    @SuppressWarnings("unchecked")
    static <T> ValueObject<T> get(Constructor<?> bindConstructor, ResolvableType type, ParameterNameDiscoverer parameterNameDiscoverer) {
      String[] names = parameterNameDiscoverer.getParameterNames(bindConstructor);
      if (names == null) {
        return null;
      }
      List<ConstructorParameter> constructorParameters = parseConstructorParameters(bindConstructor, type, names);
      return new DefaultValueObject<>((Constructor<T>) bindConstructor, constructorParameters);
    }

    private static List<ConstructorParameter> parseConstructorParameters(Constructor<?> constructor, ResolvableType type, String[] names) {
      Parameter[] parameters = constructor.getParameters();
      List<ConstructorParameter> result = new ArrayList<>(parameters.length);
      for (int i = 0; i < parameters.length; i++) {
        String name = MergedAnnotations.from(parameters[i])
                .get(Name.class)
                .getValue(MergedAnnotation.VALUE, String.class, names[i]);
        ResolvableType parameterType = ResolvableType.forMethodParameter(new MethodParameter(constructor, i), type);
        Annotation[] annotations = parameters[i].getDeclaredAnnotations();
        result.add(new ConstructorParameter(name, parameterType, annotations));
      }
      return Collections.unmodifiableList(result);
    }

  }

  /**
   * A constructor parameter being bound.
   */
  private static final class ConstructorParameter {

    public final String name;

    public final ResolvableType type;

    public final Annotation[] annotations;

    private ConstructorParameter(String name, ResolvableType type, Annotation[] annotations) {
      this.name = DataObjectPropertyName.toDashedForm(name);
      this.type = type;
      this.annotations = annotations;
    }

    @Nullable
    public Object bind(DataObjectPropertyBinder propertyBinder) {
      return propertyBinder.bindProperty(this.name, Bindable.of(this.type).withAnnotations(this.annotations));
    }

  }

  /**
   * {@link ParameterNameDiscoverer} used for value data object binding.
   */
  static final class Discoverer extends ParameterNameDiscoverer {

    private static final ParameterNameDiscoverer DEFAULT_DELEGATE = ParameterNameDiscoverer.getSharedInstance();

    private static final ParameterNameDiscoverer LENIENT = new Discoverer(DEFAULT_DELEGATE, message -> {

    });

    private static final ParameterNameDiscoverer STRICT = new Discoverer(DEFAULT_DELEGATE, message -> {
      throw new IllegalStateException(message.toString());
    });

    private final ParameterNameDiscoverer delegate;

    private final Consumer<LogMessage> noParameterNamesHandler;

    private Discoverer(ParameterNameDiscoverer delegate, Consumer<LogMessage> noParameterNamesHandler) {
      this.delegate = delegate;
      this.noParameterNamesHandler = noParameterNamesHandler;
    }

    @Override
    public String @Nullable [] getParameterNames(@Nullable Executable executable) {
      if (executable instanceof Method) {
        throw new UnsupportedOperationException();
      }
      else if (executable instanceof Constructor<?> constructor) {
        String[] names = delegate.getParameterNames(constructor);
        if (names != null) {
          return names;
        }
        LogMessage message = LogMessage.format(
                "Unable to use value object binding with constructor [{}] as parameter names cannot be discovered. "
                        + "Ensure that the compiler uses the '-parameters' flag", constructor);
        this.noParameterNamesHandler.accept(message);
        logger.debug(message);
      }
      return null;
    }

  }

}
