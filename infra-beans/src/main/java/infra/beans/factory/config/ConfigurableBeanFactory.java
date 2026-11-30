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

package infra.beans.factory.config;

import org.jspecify.annotations.Nullable;

import java.beans.PropertyEditor;
import java.util.Iterator;
import java.util.concurrent.Executor;

import infra.beans.BeansException;
import infra.beans.PropertyEditorRegistrar;
import infra.beans.PropertyEditorRegistry;
import infra.beans.TypeConverter;
import infra.beans.factory.BeanDefinitionStoreException;
import infra.beans.factory.BeanFactory;
import infra.beans.factory.BeanFactoryAware;
import infra.beans.factory.FactoryBean;
import infra.beans.factory.HierarchicalBeanFactory;
import infra.beans.factory.NoSuchBeanDefinitionException;
import infra.beans.factory.support.AbstractBeanDefinition;
import infra.core.Ordered;
import infra.core.StringValueResolver;
import infra.core.conversion.ConversionService;
import infra.core.metrics.ApplicationStartup;
import infra.core.task.TaskExecutor;
import infra.util.ClassUtils;

/**
 * Configuration interface to be implemented by most bean factories. Provides
 * facilities to configure a bean factory, in addition to the bean factory
 * client methods in the {@link BeanFactory} interface.
 *
 * <p>This bean factory interface is not meant to be used in normal application
 * code: Stick to {@link BeanFactory} for typical needs. This extended interface
 * is just meant to allow for framework-internal plug'n'play and for special
 * access to bean factory configuration methods.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @author Juergen Hoeller
 * @see BeanFactory
 * @since 1.0
 */
public interface ConfigurableBeanFactory extends HierarchicalBeanFactory, SingletonBeanRegistry, AutowireCapableBeanFactory {

  /**
   * Return a unified view over all bean names managed by this factory.
   * <p>Includes bean definition names as well as names of manually registered
   * singleton instances, with bean definition names consistently coming first,
   * analogous to how type/annotation specific retrieval of bean names works.
   *
   * @return the composite iterator for the bean names view
   * @see #containsBeanDefinition
   * @see #getBeanNamesForType(Class)
   * @see #getBeanNamesForAnnotation
   */
  Iterator<String> getBeanNamesIterator();

  /**
   * Destroy the given bean instance (usually a prototype instance
   * obtained from this factory) according to its bean definition.
   * <p>Any exception that arises during destruction should be caught
   * and logged instead of propagated to the caller of this method.
   *
   * @param beanName the name of the bean definition
   * @param beanInstance the bean instance to destroy
   * @throws NoSuchBeanDefinitionException given bean name not found
   */
  void destroyBean(String beanName, Object beanInstance);

  /**
   * Initialize singletons
   * <p>
   * Ensure that all non-lazy-init singletons are instantiated, also considering
   * {@link FactoryBean FactoryBeans}.
   * Typically invoked at the end of factory setup, if desired.
   * </p>
   *
   * @throws BeansException if one of the singleton beans could not be created.
   * Note: This may have left the factory with some beans already initialized!
   * @see #prepareSingletonBootstrap()
   * @see #destroySingletons()
   */
  void preInstantiateSingletons();

  /**
   * Remove a {@link BeanPostProcessor}
   *
   * @param beanPostProcessor bean post processor instance
   */
  void removeBeanPostProcessor(BeanPostProcessor beanPostProcessor);

  /**
   * Register the given scope, backed by the given Scope implementation.
   *
   * @param name scope name
   * @param scope The backing Scope implementation
   */
  void registerScope(String name, Scope scope);

  /**
   * Return the names of all currently registered scopes.
   * <p>This will only return the names of explicitly registered scopes.
   * Built-in scopes such as "singleton" and "prototype" won't be exposed.
   *
   * @return the array of scope names, or an empty array if none
   * @see #registerScope
   */
  String[] getRegisteredScopeNames();

  /**
   * Return the Scope implementation for the given scope name, if any.
   * <p>This will only return explicitly registered scopes.
   * Built-in scopes such as "singleton" and "prototype" won't be exposed.
   *
   * @param scopeName the name of the scope
   * @return the registered Scope implementation, or {@code null} if none
   * @see #registerScope
   */
  @Nullable
  Scope getRegisteredScope(String scopeName);

  /**
   * Destroy the specified scoped bean in the current target scope, if any.
   * <p>
   * Any exception that arises during destruction should be caught and logged
   * instead of propagated to the caller of this method.
   *
   * @param beanName the name of the scoped bean
   */
  void destroyScopedBean(String beanName);

  /**
   * Set the parent of this bean factory.
   * <p>Note that the parent cannot be changed: It should only be set outside
   * a constructor if it isn't available at the time of factory instantiation.
   *
   * @param parentBeanFactory the parent BeanFactory
   * @throws IllegalStateException if this factory is already associated with
   * a parent BeanFactory
   * @see #getParentBeanFactory()
   */
  void setParentBeanFactory(BeanFactory parentBeanFactory) throws IllegalStateException;

  /**
   * Register a special dependency type with corresponding autowired value.
   * <p>This is intended for factory/context references that are supposed
   * to be autowirable but are not defined as beans in the factory:
   * e.g. a dependency of type ApplicationContext resolved to the
   * ApplicationContext instance that the bean is living in.
   * <p>Note: There are no such default types registered in a plain BeanFactory,
   * not even for the BeanFactory interface itself.
   *
   * @param dependencyType the dependency type to register. This will typically
   * be a base interface such as BeanFactory, with extensions of it resolved
   * as well if declared as an autowiring dependency (e.g. BeanFactory),
   * as long as the given value actually implements the extended interface.
   * @param autowiredValue the corresponding autowired value. This may also be an
   * implementation of the {@link java.util.function.Supplier} interface,
   * which allows for lazy resolution of the actual target value.
   */
  void registerResolvableDependency(Class<?> dependencyType, @Nullable Object autowiredValue);

  /**
   * Destroy all singleton beans in this factory, including inner beans that have
   * been registered as disposable. To be called on shutdown of a factory.
   * <p>Any exception that arises during destruction should be caught
   * and logged instead of propagated to the caller of this method.
   *
   */
  void destroySingletons();

  /**
   * Specify a 4.0 ConversionService to use for converting property values
   *
   * @param conversionService conversionService
   */
  void setConversionService(@Nullable ConversionService conversionService);

  /**
   * Return the associated ConversionService, if any.
   *
   */
  @Nullable
  ConversionService getConversionService();

  /**
   * Specify the resolution strategy for expressions in bean definition values.
   * <p>There is no expression support active in a BeanFactory by default.
   * An ApplicationContext will typically set a standard expression strategy
   * here, supporting "#{...}" expressions in a Unified EL compatible style.
   *
   */
  void setBeanExpressionResolver(@Nullable BeanExpressionResolver resolver);

  /**
   * Return the resolution strategy for expressions in bean definition values.
   *
   */
  @Nullable
  BeanExpressionResolver getBeanExpressionResolver();

  /**
   * Set the class loader to use for loading bean classes.
   * Default is the thread context class loader.
   * <p>Note that this class loader will only apply to bean definitions
   * that do not carry a resolved bean class yet. This is the case
   * by default: Bean definitions only carry bean class names,
   * to be resolved once the factory processes the bean definition.
   *
   * @param beanClassLoader the class loader to use,
   * or {@code null} to suggest the default class loader
   */
  void setBeanClassLoader(@Nullable ClassLoader beanClassLoader);

  /**
   * Return this factory's class loader for loading bean classes
   * (only {@code null} if even the system ClassLoader isn't accessible).
   *
   * @see ClassUtils#forName(String, ClassLoader)
   */
  @Nullable
  ClassLoader getBeanClassLoader();

  /**
   * Specify a temporary ClassLoader to use for type matching purposes.
   * Default is none, simply using the standard bean ClassLoader.
   * <p>A temporary ClassLoader is usually just specified if
   * <i>load-time weaving</i> is involved, to make sure that actual bean
   * classes are loaded as lazily as possible. The temporary loader is
   * then removed once the BeanFactory completes its bootstrap phase.
   *
   */
  void setTempClassLoader(@Nullable ClassLoader tempClassLoader);

  /**
   * Return the temporary ClassLoader to use for type matching purposes,
   * if any.
   *
   */
  @Nullable
  ClassLoader getTempClassLoader();

  /**
   * Copy all relevant configuration from the given other factory.
   * <p>Should include all standard configuration settings as well as
   * BeanPostProcessors, Scopes, and factory-specific internal settings.
   * Should not include any metadata of actual bean definitions,
   * such as BeanDefinition objects and bean name aliases.
   *
   * @param otherFactory the other BeanFactory to copy from
   */
  void copyConfigurationFrom(ConfigurableBeanFactory otherFactory);

  /**
   * Add a String resolver for embedded values such as annotation attributes.
   *
   * @param valueResolver the String resolver to apply to embedded values
   */
  void addEmbeddedValueResolver(StringValueResolver valueResolver);

  /**
   * Determine whether an embedded value resolver has been registered with this
   * bean factory, to be applied through {@link #resolveEmbeddedValue(String)}.
   *
   */
  boolean hasEmbeddedValueResolver();

  /**
   * Resolve the given embedded value, e.g. an annotation attribute.
   *
   * @param value the value to resolve
   * @return the resolved value (may be the original value as-is)
   */
  @Nullable
  String resolveEmbeddedValue(@Nullable String value);

  /**
   * Add a new BeanPostProcessor that will get applied to beans created
   * by this factory. To be invoked during factory configuration.
   * <p>Note: Post-processors submitted here will be applied in the order of
   * registration; any ordering semantics expressed through implementing the
   * {@link Ordered} interface will be ignored. Note that
   * autodetected post-processors (e.g. as beans in an ApplicationContext)
   * will always be applied after programmatically registered ones.
   *
   * @param beanPostProcessor the post-processor to register
   */
  void addBeanPostProcessor(BeanPostProcessor beanPostProcessor);

  /**
   * Return the current number of registered BeanPostProcessors, if any.
   *
   */
  int getBeanPostProcessorCount();

  /**
   * Determine whether the bean with the given name is a FactoryBean.
   *
   * @param name the name of the bean to check
   * @return whether the bean is a FactoryBean
   * ({@code false} means the bean exists but is not a FactoryBean)
   * @throws NoSuchBeanDefinitionException if there is no bean with the given name
   */
  boolean isFactoryBean(String name) throws NoSuchBeanDefinitionException;

  /**
   * Explicitly control the current in-creation status of the specified bean.
   * For container-internal use only.
   *
   * @param beanName the name of the bean
   * @param inCreation whether the bean is currently in creation
   */
  void setCurrentlyInCreation(String beanName, boolean inCreation);

  /**
   * Determine whether the specified bean is currently in creation.
   *
   * @param beanName the name of the bean
   * @return whether the bean is currently in creation
   */
  boolean isCurrentlyInCreation(String beanName);

  /**
   * Register a dependent bean for the given bean,
   * to be destroyed before the given bean is destroyed.
   *
   * @param beanName the name of the bean
   * @param dependentBeanName the name of the dependent bean
   */
  void registerDependentBean(String beanName, String dependentBeanName);

  /**
   * Return the names of all beans which depend on the specified bean, if any.
   *
   * @param beanName the name of the bean
   * @return the array of dependent bean names, or an empty array if none
   */
  String[] getDependentBeans(String beanName);

  /**
   * Return the names of all beans that the specified bean depends on, if any.
   *
   * @param beanName the name of the bean
   * @return the array of names of beans which the bean depends on,
   * or an empty array if none
   */
  String[] getDependenciesForBean(String beanName);

  /**
   * Given a bean name, create an alias. We typically use this method to
   * support names that are illegal within XML ids (used for bean names).
   * <p>Typically invoked during factory configuration, but can also be
   * used for runtime registration of aliases. Therefore, a factory
   * implementation should synchronize alias access.
   *
   * @param beanName the canonical name of the target bean
   * @param alias the alias to be registered for the bean
   * @throws BeanDefinitionStoreException if the alias is already in use
   */
  void registerAlias(String beanName, String alias) throws BeanDefinitionStoreException;

  /**
   * Resolve all alias target names and aliases registered in this
   * factory, applying the given StringValueResolver to them.
   * <p>The value resolver may for example resolve placeholders
   * in target bean names and even in alias names.
   *
   * @param valueResolver the StringValueResolver to apply
   */
  void resolveAliases(StringValueResolver valueResolver);

  /**
   * Freeze all bean definitions, signalling that the registered bean definitions
   * will not be modified or post-processed any further.
   * <p>This allows the factory to aggressively cache bean definition metadata.
   *
   */
  void freezeConfiguration();

  /**
   * Return whether this factory's bean definitions are frozen,
   * i.e. are not supposed to be modified or post-processed any further.
   *
   * @return {@code true} if the factory's configuration is considered frozen
   */
  boolean isConfigurationFrozen();

  /**
   * Mark current thread as main bootstrap thread for singleton instantiation,
   * with lenient bootstrap locking applying for background threads.
   * <p>Any such marker is to be removed at the end of the managed bootstrap in
   * {@link #preInstantiateSingletons()}.
   *
   * @see #setBootstrapExecutor
   * @see #preInstantiateSingletons()
   */
  default void prepareSingletonBootstrap() {
  }

  /**
   * Clear the merged bean definition cache, removing entries for beans
   * which are not considered eligible for full metadata caching yet.
   * <p>Typically triggered after changes to the original bean definitions,
   * e.g. after applying a {@link BeanFactoryPostProcessor}. Note that metadata
   * for beans which have already been created at this point will be kept around.
   *
   * @see #getBeanDefinition
   */
  void clearMetadataCache();

  /**
   * Ignore the given dependency type for autowiring:
   * for example, String. Default is none.
   *
   * @param type the dependency type to ignore
   */
  void ignoreDependencyType(Class<?> type);

  /**
   * Ignore the given dependency interface for autowiring.
   * <p>This will typically be used by application contexts to register
   * dependencies that are resolved in other ways, like BeanFactory through
   * BeanFactoryAware or ApplicationContext through ApplicationContextAware.
   * <p>By default, only the BeanFactoryAware interface is ignored.
   * For further types to ignore, invoke this method for each type.
   *
   * @param ifc the dependency interface to ignore
   * @see BeanFactoryAware
   * @see infra.context.ApplicationContextAware
   */
  void ignoreDependencyInterface(Class<?> ifc);

  /**
   * Add a PropertyEditorRegistrar to be applied to all bean creation processes.
   * <p>Such a registrar creates new PropertyEditor instances and registers them
   * on the given registry, fresh for each bean creation attempt. This avoids
   * the need for synchronization on custom editors; hence, it is generally
   * preferable to use this method instead of {@link #registerCustomEditor}.
   * <p>If the given registrar implements
   * {@link PropertyEditorRegistrar#overridesDefaultEditors()} to return {@code true},
   * it will be applied lazily (only when default editors are actually needed).
   *
   * @param registrar the PropertyEditorRegistrar to register
   * @see PropertyEditorRegistrar#overridesDefaultEditors()
   */
  void addPropertyEditorRegistrar(PropertyEditorRegistrar registrar);

  /**
   * Register the given custom property editor for all properties of the
   * given type. To be invoked during factory configuration.
   * <p>Note that this method will register a shared custom editor instance;
   * access to that instance will be synchronized for thread-safety. It is
   * generally preferable to use {@link #addPropertyEditorRegistrar} instead
   * of this method, to avoid for the need for synchronization on custom editors.
   *
   * @param requiredType type of the property
   * @param propertyEditorClass the {@link PropertyEditor} class to register
   */
  void registerCustomEditor(Class<?> requiredType, Class<? extends PropertyEditor> propertyEditorClass);

  /**
   * Initialize the given PropertyEditorRegistry with the custom editors
   * that have been registered with this BeanFactory.
   *
   * @param registry the PropertyEditorRegistry to initialize
   */
  void copyRegisteredEditorsTo(PropertyEditorRegistry registry);

  /**
   * Set a custom type converter that this BeanFactory should use for converting
   * bean property values, constructor argument values, etc.
   * <p>This will override the default PropertyEditor mechanism and hence make
   * any custom editors or custom editor registrars irrelevant.
   *
   * @see #addPropertyEditorRegistrar
   * @see #registerCustomEditor
   */
  void setTypeConverter(@Nullable TypeConverter typeConverter);

  /**
   * Obtain a type converter as used by this BeanFactory. This may be a fresh
   * instance for each call, since TypeConverters are usually <i>not</i> thread-safe.
   * <p>If the default PropertyEditor mechanism is active, the returned
   * TypeConverter will be aware of all custom editors that have been registered.
   *
   */
  TypeConverter getTypeConverter();

  /**
   * Return a merged BeanDefinition for the given bean name,
   * merging a child bean definition with its parent if necessary.
   * Considers bean definitions in ancestor factories as well.
   *
   * @param beanName the name of the bean to retrieve the merged definition for
   * @return a (potentially merged) BeanDefinition for the given bean
   * @throws NoSuchBeanDefinitionException if there is no bean definition with the given name
   */
  BeanDefinition getMergedBeanDefinition(String beanName) throws NoSuchBeanDefinitionException;

  /**
   * Set whether to cache bean metadata such as given bean definitions
   * (in merged fashion) and resolved bean classes. Default is on.
   * <p>Turn this flag off to enable hot-refreshing of bean definition objects
   * and in particular bean classes. If this flag is off, any creation of a bean
   * instance will re-query the bean class loader for newly resolved classes.
   *
   */
  void setCacheBeanMetadata(boolean cacheBeanMetadata);

  /**
   * Return whether to cache bean metadata such as given bean definitions
   * (in merged fashion) and resolved bean classes.
   *
   */
  boolean isCacheBeanMetadata();

  /**
   * Set the {@link Executor} (possibly a {@link TaskExecutor})
   * for background bootstrapping.
   *
   * @see AbstractBeanDefinition#setBackgroundInit
   */
  void setBootstrapExecutor(@Nullable Executor executor);

  /**
   * Return the {@link Executor} (possibly a {@link TaskExecutor})
   * for background bootstrapping, if any.
   *
   */
  @Nullable
  Executor getBootstrapExecutor();

  /**
   * Set the {@code ApplicationStartup} for this bean factory.
   * <p>This allows the application context to record metrics during application startup.
   *
   * @param applicationStartup the new application startup
   */
  void setApplicationStartup(ApplicationStartup applicationStartup);

  /**
   * Return the {@code ApplicationStartup} for this bean factory.
   *
   */
  ApplicationStartup getApplicationStartup();

}
