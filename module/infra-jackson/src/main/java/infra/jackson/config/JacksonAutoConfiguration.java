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

package infra.jackson.config;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonInclude.Include;
import com.fasterxml.jackson.annotation.PropertyAccessor;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Field;
import java.text.DateFormat;
import java.text.SimpleDateFormat;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TimeZone;
import java.util.function.BiConsumer;
import java.util.stream.Stream;

import infra.aot.hint.ReflectionHints;
import infra.aot.hint.RuntimeHints;
import infra.aot.hint.RuntimeHintsRegistrar;
import infra.beans.BeanUtils;
import infra.beans.factory.annotation.NonOrdered;
import infra.beans.factory.config.AutowireCapableBeanFactory;
import infra.context.ApplicationContext;
import infra.context.annotation.Configuration;
import infra.context.annotation.Primary;
import infra.context.annotation.config.AutoConfigurationPackages;
import infra.context.annotation.config.DisableDIAutoConfiguration;
import infra.context.condition.ConditionalOnClass;
import infra.context.condition.ConditionalOnMissingBean;
import infra.context.properties.EnableConfigurationProperties;
import infra.core.Ordered;
import infra.http.ProblemDetail;
import infra.http.support.JacksonHandlerInstantiator;
import infra.http.support.ProblemDetailJacksonMixin;
import infra.http.support.ProblemDetailJacksonXmlMixin;
import infra.jackson.JacksonComponentModule;
import infra.jackson.JacksonMixinModule;
import infra.jackson.JacksonMixinModuleEntries;
import infra.jackson.config.JacksonProperties.ConstructorDetectorStrategy;
import infra.jackson.config.JacksonProperties.Factory.Constraints;
import infra.jackson.config.JacksonProperties.Factory.Constraints.Write;
import infra.stereotype.Component;
import infra.stereotype.Prototype;
import infra.util.ClassUtils;
import infra.util.ReflectionUtils;
import tools.jackson.core.StreamReadConstraints;
import tools.jackson.core.StreamWriteConstraints;
import tools.jackson.core.base.DecorableTSFactory.DecorableTSFBuilder;
import tools.jackson.core.json.JsonFactory;
import tools.jackson.core.json.JsonFactoryBuilder;
import tools.jackson.databind.JacksonModule;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.PropertyNamingStrategies;
import tools.jackson.databind.PropertyNamingStrategy;
import tools.jackson.databind.cfg.ConstructorDetector;
import tools.jackson.databind.cfg.HandlerInstantiator;
import tools.jackson.databind.cfg.MapperBuilder;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.dataformat.cbor.CBORFactory;
import tools.jackson.dataformat.cbor.CBORFactoryBuilder;
import tools.jackson.dataformat.cbor.CBORMapper;
import tools.jackson.dataformat.xml.XmlFactory;
import tools.jackson.dataformat.xml.XmlFactoryBuilder;
import tools.jackson.dataformat.xml.XmlMapper;

/**
 * Auto-configuration for Jackson. The following auto-configuration will get applied:
 * <ul>
 * <li>an {@link ObjectMapper} in case none is already configured.</li>
 * <li>auto-registration for all {@link Module} beans with all {@link ObjectMapper} beans
 * (including the defaulted ones).</li>
 * </ul>
 *
 * @author Oliver Gierke
 * @author Andy Wilkinson
 * @author Marcel Overdijk
 * @author Sebastien Deleuze
 * @author Johannes Edmeier
 * @author Phillip Webb
 * @author Eddú Meléndez
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@DisableDIAutoConfiguration
@ConditionalOnClass(JsonMapper.class)
public final class JacksonAutoConfiguration {

  @Component
  public static JacksonComponentModule jsonComponentModule() {
    return new JacksonComponentModule();
  }

  @Component
  @ConditionalOnMissingBean
  public static JsonFactory jsonFactory(List<JsonFactoryBuilderCustomizer> customizers) {
    JsonFactoryBuilder builder = JsonFactory.builder();
    for (JsonFactoryBuilderCustomizer customizer : customizers) {
      customizer.customize(builder);
    }
    return builder.build();
  }

  @Prototype
  @ConditionalOnMissingBean
  public static JsonMapper.Builder jsonMapperBuilder(@Nullable JsonFactory jsonFactory, List<JsonMapperBuilderCustomizer> customizers) {
    if (jsonFactory == null) {
      jsonFactory = new JsonFactory();
    }
    var builder = JsonMapper.builder(jsonFactory);
    for (JsonMapperBuilderCustomizer customizer : customizers) {
      customizer.customize(builder);
    }
    return builder;
  }

  @Primary
  @Component
  @ConditionalOnMissingBean
  public static JsonMapper jacksonJsonMapper(JsonMapper.Builder builder) {
    return builder.build();
  }

  @Component
  public static JacksonHandlerInstantiator jacksonHandlerInstantiator(AutowireCapableBeanFactory beanFactory) {
    return new JacksonHandlerInstantiator(beanFactory);
  }

  @Configuration(proxyBeanMethods = false)
  static class JacksonMixinConfiguration {

    @Component
    public static JacksonMixinModuleEntries jacksonMixinModuleEntries(ApplicationContext context) {
      List<String> packages = AutoConfigurationPackages.has(context) ? AutoConfigurationPackages.get(context) : Collections.emptyList();
      return JacksonMixinModuleEntries.scan(context, packages);
    }

    @Component
    public static JacksonMixinModule jacksonMixinModule(ApplicationContext context, JacksonMixinModuleEntries entries) {
      JacksonMixinModule jacksonMixinModule = new JacksonMixinModule();
      jacksonMixinModule.registerEntries(entries, context.getClassLoader());
      return jacksonMixinModule;
    }

  }

  @Configuration(proxyBeanMethods = false)
  @EnableConfigurationProperties(JacksonProperties.class)
  static class JacksonJsonCustomizerConfiguration {

    @Component
    static StandardJsonFactoryBuilderCustomizer standardJsonFactoryBuilderCustomizer(JacksonProperties properties) {
      return new StandardJsonFactoryBuilderCustomizer(properties);
    }

    @Component
    static StandardJsonMapperBuilderCustomizer standardJsonMapperBuilderCustomizer(JacksonProperties properties,
            @NonOrdered List<JacksonModule> modules, HandlerInstantiator handlerInstantiator) {
      return new StandardJsonMapperBuilderCustomizer(properties, modules, handlerInstantiator);
    }

    static final class StandardJsonFactoryBuilderCustomizer extends AbstractFactoryBuilderCustomizer<JsonFactoryBuilder>
            implements JsonFactoryBuilderCustomizer {

      StandardJsonFactoryBuilderCustomizer(JacksonProperties properties) {
        super(properties);
      }

      @Override
      public void customize(JsonFactoryBuilder jsonFactoryBuilder) {
        super.customize(jsonFactoryBuilder);
      }

    }

    static final class StandardJsonMapperBuilderCustomizer
            extends AbstractMapperBuilderCustomizer<JsonMapper.Builder> implements JsonMapperBuilderCustomizer {

      StandardJsonMapperBuilderCustomizer(JacksonProperties jacksonProperties,
              Collection<JacksonModule> modules, HandlerInstantiator handlerInstantiator) {
        super(jacksonProperties, modules, handlerInstantiator);
      }

      @Override
      public void customize(JsonMapper.Builder builder) {
        super.customize(builder);
        configureFeatures(builder, properties.json.read, builder::configure);
        configureFeatures(builder, properties.json.write, builder::configure);
      }

    }

  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(ProblemDetail.class)
  public static class JsonProblemDetailsConfiguration {

    @Component
    static ProblemDetailJsonMapperBuilderCustomizer problemDetailJsonMapperBuilderCustomizer() {
      return new ProblemDetailJsonMapperBuilderCustomizer();
    }

    static final class ProblemDetailJsonMapperBuilderCustomizer implements JsonMapperBuilderCustomizer {

      @Override
      public void customize(JsonMapper.Builder builder) {
        builder.addMixIn(ProblemDetail.class, ProblemDetailJacksonMixin.class);
      }

    }

  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(CBORMapper.class)
  @EnableConfigurationProperties(JacksonCborProperties.class)
  public static class CborConfiguration {

    @Component
    @ConditionalOnMissingBean
    public static CBORFactory cborFactory(List<CborFactoryBuilderCustomizer> customizers) {
      CBORFactoryBuilder builder = CBORFactory.builder();
      for (CborFactoryBuilderCustomizer customizer : customizers) {
        customizer.customize(builder);
      }
      return builder.build();
    }

    @Prototype
    @ConditionalOnMissingBean
    public static CBORMapper.Builder cborMapperBuilder(CBORFactory factory, List<CborMapperBuilderCustomizer> customizers) {
      CBORMapper.Builder builder = CBORMapper.builder(factory);
      for (CborMapperBuilderCustomizer customizer : customizers) {
        customizer.customize(builder);
      }
      return builder;
    }

    @Component
    @ConditionalOnMissingBean
    static CBORMapper cborMapper(CBORMapper.Builder builder) {
      return builder.build();
    }

    @Component
    static StandardCborFactoryBuilderCustomizer standardCborFactoryBuilderCustomizer(JacksonProperties properties) {
      return new StandardCborFactoryBuilderCustomizer(properties);
    }

    @Component
    static StandardCborMapperBuilderCustomizer standardCborMapperBuilderCustomizer(
            JacksonProperties properties, @NonOrdered List<JacksonModule> modules,
            JacksonCborProperties cborProperties, HandlerInstantiator handlerInstantiator) {
      return new StandardCborMapperBuilderCustomizer(properties, modules, cborProperties, handlerInstantiator);
    }

    static final class StandardCborFactoryBuilderCustomizer extends AbstractFactoryBuilderCustomizer<CBORFactoryBuilder>
            implements CborFactoryBuilderCustomizer {

      StandardCborFactoryBuilderCustomizer(JacksonProperties properties) {
        super(properties);
      }

      @Override
      public void customize(CBORFactoryBuilder cborFactoryBuilder) {
        super.customize(cborFactoryBuilder);
      }

    }

    static class StandardCborMapperBuilderCustomizer extends AbstractMapperBuilderCustomizer<CBORMapper.Builder>
            implements CborMapperBuilderCustomizer {

      private final JacksonCborProperties cborProperties;

      StandardCborMapperBuilderCustomizer(JacksonProperties properties, Collection<JacksonModule> modules,
              JacksonCborProperties cborProperties, HandlerInstantiator handlerInstantiator) {
        super(properties, modules, handlerInstantiator);
        this.cborProperties = cborProperties;
      }

      @Override
      public void customize(CBORMapper.Builder builder) {
        super.customize(builder);
        configureFeatures(builder, cborProperties.read, builder::configure);
        configureFeatures(builder, cborProperties.write, builder::configure);
      }

    }

  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(XmlMapper.class)
  @EnableConfigurationProperties(JacksonXmlProperties.class)
  public static class XmlConfiguration {

    @Component
    @ConditionalOnMissingBean
    public static XmlFactory xmlFactory(List<XmlFactoryBuilderCustomizer> customizers) {
      XmlFactoryBuilder builder = XmlFactory.builder();
      for (XmlFactoryBuilderCustomizer customizer : customizers) {
        customizer.customize(builder);
      }
      return builder.build();
    }

    @Prototype
    @ConditionalOnMissingBean
    public static XmlMapper.Builder xmlMapperBuilder(XmlFactory xmlFactory, List<XmlMapperBuilderCustomizer> customizers) {
      XmlMapper.Builder builder = XmlMapper.builder(xmlFactory);
      for (XmlMapperBuilderCustomizer customizer : customizers) {
        customizer.customize(builder);
      }
      return builder;
    }

    @Component
    @ConditionalOnMissingBean
    public static XmlMapper xmlMapper(XmlMapper.Builder builder) {
      return builder.build();
    }

    @Component
    static StandardXmlFactoryBuilderCustomizer standardXmlFactoryBuilderCustomizer(JacksonProperties jacksonProperties) {
      return new StandardXmlFactoryBuilderCustomizer(jacksonProperties);
    }

    @Component
    static StandardXmlMapperBuilderCustomizer standardXmlMapperBuilderCustomizer(
            JacksonProperties properties, @NonOrdered List<JacksonModule> modules,
            JacksonXmlProperties xmlProperties, HandlerInstantiator handlerInstantiator) {
      return new StandardXmlMapperBuilderCustomizer(properties, modules, xmlProperties, handlerInstantiator);
    }

    @Configuration(proxyBeanMethods = false)
    @ConditionalOnClass(ProblemDetail.class)
    static class XmlProblemDetailsConfiguration {

      @Component
      static ProblemDetailXmlMapperBuilderCustomizer problemDetailXmlMapperBuilderCustomizer() {
        return new ProblemDetailXmlMapperBuilderCustomizer();
      }

      static final class ProblemDetailXmlMapperBuilderCustomizer implements XmlMapperBuilderCustomizer {

        @Override
        public void customize(XmlMapper.Builder builder) {
          builder.addMixIn(ProblemDetail.class, ProblemDetailJacksonXmlMixin.class);
        }

      }

    }

    static final class StandardXmlFactoryBuilderCustomizer
            extends AbstractFactoryBuilderCustomizer<XmlFactoryBuilder> implements XmlFactoryBuilderCustomizer {

      StandardXmlFactoryBuilderCustomizer(JacksonProperties jacksonProperties) {
        super(jacksonProperties);
      }

      @Override
      public void customize(XmlFactoryBuilder xmlFactoryBuilder) {
        super.customize(xmlFactoryBuilder);
      }

    }

    static class StandardXmlMapperBuilderCustomizer extends AbstractMapperBuilderCustomizer<XmlMapper.Builder>
            implements XmlMapperBuilderCustomizer {

      private final JacksonXmlProperties xmlProperties;

      StandardXmlMapperBuilderCustomizer(JacksonProperties properties, Collection<JacksonModule> modules,
              JacksonXmlProperties xmlProperties, HandlerInstantiator handlerInstantiator) {
        super(properties, modules, handlerInstantiator);
        this.xmlProperties = xmlProperties;
      }

      @Override
      public void customize(XmlMapper.Builder builder) {
        super.customize(builder);
        configureFeatures(builder, xmlProperties.read, builder::configure);
        configureFeatures(builder, xmlProperties.write, builder::configure);
      }

    }

  }

  abstract static class AbstractFactoryBuilderCustomizer<B extends DecorableTSFBuilder<?, ?>> implements Ordered {

    private final JacksonProperties properties;

    AbstractFactoryBuilderCustomizer(JacksonProperties properties) {
      this.properties = properties;
    }

    @Override
    public int getOrder() {
      return 0;
    }

    protected void customize(B builder) {
      var constraints = this.properties.factory.constraints;
      builder.streamReadConstraints(readConstraintsFrom(constraints.read));
      builder.streamWriteConstraints(writeConstraintsFrom(constraints.write));
    }

    private StreamReadConstraints readConstraintsFrom(Constraints.Read read) {
      return StreamReadConstraints.builder()
              .maxDocumentLength(read.maxDocumentLength)
              .maxNameLength(read.maxNameLength)
              .maxNestingDepth(read.maxNestingDepth)
              .maxNumberLength(read.maxNumberLength)
              .maxStringLength(read.maxStringLength)
              .maxTokenCount(read.maxTokenCount)
              .build();
    }

    private StreamWriteConstraints writeConstraintsFrom(Write write) {
      return StreamWriteConstraints.builder()
              .maxNestingDepth(write.maxNestingDepth)
              .build();
    }

  }

  abstract static class AbstractMapperBuilderCustomizer<B extends MapperBuilder<?, ?>> implements Ordered {

    protected final JacksonProperties properties;

    protected final Collection<JacksonModule> modules;

    private final HandlerInstantiator handlerInstantiator;

    AbstractMapperBuilderCustomizer(JacksonProperties properties, Collection<JacksonModule> modules, HandlerInstantiator handlerInstantiator) {
      this.properties = properties;
      this.modules = modules;
      this.handlerInstantiator = handlerInstantiator;
    }

    @Override
    public int getOrder() {
      return 0;
    }

    protected void customize(B builder) {
      if (properties.findAndAddModules) {
        builder.findAndAddModules(getClass().getClassLoader());
      }
      Include propertyInclusion = properties.defaultPropertyInclusion;
      if (propertyInclusion != null) {
        builder.changeDefaultPropertyInclusion((handler) -> handler.withValueInclusion(propertyInclusion)
                .withContentInclusion(propertyInclusion));
      }
      if (properties.timeZone != null) {
        builder.defaultTimeZone(properties.timeZone);
      }
      builder.handlerInstantiator(this.handlerInstantiator);
      configureVisibility(builder, properties.visibility);
      configureFeatures(builder, properties.deserialization, builder::configure);
      configureFeatures(builder, properties.serialization, builder::configure);
      configureFeatures(builder, properties.mapper, builder::configure);
      configureFeatures(builder, properties.datatype.datetime, builder::configure);
      configureFeatures(builder, properties.datatype.enumFeatures, builder::configure);
      configureFeatures(builder, properties.datatype.jsonNode, builder::configure);
      configureFeatures(builder, properties.read, builder::configure);
      configureFeatures(builder, properties.write, builder::configure);
      configureDateFormat(builder);
      configurePropertyNamingStrategy(builder);
      configureModules(builder);
      configureLocale(builder);
      configureDefaultLeniency(builder);
      configureConstructorDetector(builder);
    }

    protected <T> void configureFeatures(B builder, Map<T, @Nullable Boolean> features, BiConsumer<T, Boolean> configure) {
      for (var entry : features.entrySet()) {
        Boolean value = entry.getValue();
        if (value != null) {
          configure.accept(entry.getKey(), value);
        }
      }
    }

    private void configureVisibility(MapperBuilder<?, ?> builder, Map<PropertyAccessor, JsonAutoDetect.Visibility> visibilities) {
      builder.changeDefaultVisibility((visibilityChecker) -> {
        for (Map.Entry<PropertyAccessor, JsonAutoDetect.Visibility> entry : visibilities.entrySet()) {
          visibilityChecker = visibilityChecker.withVisibility(entry.getKey(), entry.getValue());
        }
        return visibilityChecker;
      });
    }

    private void configureDateFormat(MapperBuilder<?, ?> builder) {
      // We support a fully qualified class name extending DateFormat or a date
      // pattern string value
      String dateFormat = properties.dateFormat;
      if (dateFormat != null) {
        try {
          Class<?> dateFormatClass = ClassUtils.forName(dateFormat, null);
          builder.defaultDateFormat((DateFormat) BeanUtils.newInstance(dateFormatClass));
        }
        catch (ClassNotFoundException ex) {
          SimpleDateFormat simpleDateFormat = new SimpleDateFormat(dateFormat);
          // Since Jackson 2.6.3 we always need to set a TimeZone (see
          // gh-4170). If none in our properties fallback to Jackson's
          // default
          TimeZone timeZone = properties.timeZone;
          if (timeZone == null) {
            timeZone = new ObjectMapper().serializationConfig().getTimeZone();
          }
          simpleDateFormat.setTimeZone(timeZone);
          builder.defaultDateFormat(simpleDateFormat);
        }
      }
    }

    private void configurePropertyNamingStrategy(MapperBuilder<?, ?> builder) {
      // We support a fully qualified class name extending Jackson's
      // PropertyNamingStrategy or a string value corresponding to the constant
      // names in PropertyNamingStrategy which hold default provided
      // implementations
      String strategy = properties.propertyNamingStrategy;
      if (strategy != null) {
        try {
          configurePropertyNamingStrategyClass(builder, ClassUtils.forName(strategy, null));
        }
        catch (ClassNotFoundException ex) {
          configurePropertyNamingStrategyField(builder, strategy);
        }
      }
    }

    private void configurePropertyNamingStrategyClass(MapperBuilder<?, ?> builder, Class<?> propertyNamingStrategyClass) {
      builder.propertyNamingStrategy((PropertyNamingStrategy) BeanUtils.newInstance(propertyNamingStrategyClass));
    }

    private void configurePropertyNamingStrategyField(MapperBuilder<?, ?> builder, String fieldName) {
      // Find the field (this way we automatically support new constants
      // that may be added by Jackson in the future)
      Field field = findPropertyNamingStrategyField(fieldName);
      try {
        builder.propertyNamingStrategy((PropertyNamingStrategy) field.get(null));
      }
      catch (Exception ex) {
        throw new IllegalStateException(ex);
      }
    }

    private Field findPropertyNamingStrategyField(String fieldName) {
      Field field = ReflectionUtils.findField(PropertyNamingStrategies.class, fieldName,
              PropertyNamingStrategy.class);
      if (field == null) {
        throw new IllegalStateException("Constant named '" + fieldName + "' not found");
      }
      return field;
    }

    private void configureModules(MapperBuilder<?, ?> builder) {
      builder.addModules(modules);
    }

    private void configureLocale(MapperBuilder<?, ?> builder) {
      Locale locale = properties.locale;
      if (locale != null) {
        builder.defaultLocale(locale);
      }
    }

    private void configureDefaultLeniency(MapperBuilder<?, ?> builder) {
      Boolean defaultLeniency = properties.defaultLeniency;
      if (defaultLeniency != null) {
        builder.defaultLeniency(defaultLeniency);
      }
    }

    private void configureConstructorDetector(MapperBuilder<?, ?> builder) {
      ConstructorDetectorStrategy strategy = properties.constructorDetector;
      if (strategy != null) {
        switch (strategy) {
          case USE_PROPERTIES_BASED -> builder.constructorDetector(ConstructorDetector.USE_PROPERTIES_BASED);
          case USE_DELEGATING -> builder.constructorDetector(ConstructorDetector.USE_DELEGATING);
          case EXPLICIT_ONLY -> builder.constructorDetector(ConstructorDetector.EXPLICIT_ONLY);
          default -> builder.constructorDetector(ConstructorDetector.DEFAULT);
        }
      }
    }

  }

  static class JacksonAutoConfigurationRuntimeHints implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
      if (ClassUtils.isPresent("tools.jackson.databind.PropertyNamingStrategy", classLoader)) {
        registerPropertyNamingStrategyHints(hints.reflection());
      }
    }

    /**
     * Register hints for the {@code configurePropertyNamingStrategyField} method to
     * use.
     *
     * @param hints reflection hints
     */
    private void registerPropertyNamingStrategyHints(ReflectionHints hints) {
      registerPropertyNamingStrategyHints(hints, PropertyNamingStrategies.class);
    }

    private void registerPropertyNamingStrategyHints(ReflectionHints hints, Class<?> type) {
      Stream.of(type.getDeclaredFields())
              .filter(this::isPropertyNamingStrategyField)
              .forEach(hints::registerField);
    }

    private boolean isPropertyNamingStrategyField(Field candidate) {
      return ReflectionUtils.isPublicStaticFinal(candidate)
              && candidate.getType().isAssignableFrom(PropertyNamingStrategy.class);
    }

  }

}
