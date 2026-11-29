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

package infra.beans.factory.support;

import org.jspecify.annotations.Nullable;

import infra.beans.BeanUtils;
import infra.beans.factory.annotation.QualifierAnnotationAutowireCandidateResolver;
import infra.beans.factory.config.BeanDefinition;
import infra.beans.factory.config.BeanDefinitionHolder;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.beans.factory.config.DependencyDescriptor;

/**
 * Strategy interface for determining whether a specific bean definition
 * qualifies as an autowire candidate for a specific dependency.
 *
 * @author Juergen Hoeller
 * @author Mark Fisher
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface AutowireCandidateResolver {

  /**
   * Determine whether the given bean definition qualifies as an
   * autowire candidate for the given dependency.
   * <p>The default implementation checks
   * {@link BeanDefinition#isAutowireCandidate()}.
   *
   * @param definition the bean definition including bean name and aliases
   * @param descriptor the descriptor for the target method parameter or field
   * @return whether the bean definition qualifies as autowire candidate
   * @see BeanDefinition#isAutowireCandidate()
   */
  default boolean isAutowireCandidate(BeanDefinitionHolder definition, DependencyDescriptor descriptor) {
    return definition.getBeanDefinition().isAutowireCandidate();
  }

  /**
   * Determine whether the given descriptor is effectively required.
   * <p>The default implementation checks {@link DependencyDescriptor#isRequired()}.
   *
   * @param descriptor the descriptor for the target method parameter or field
   * @return whether the descriptor is marked as required or possibly indicating
   * non-required status some other way (e.g. through a parameter annotation)
   * @see DependencyDescriptor#isRequired()
   */
  default boolean isRequired(DependencyDescriptor descriptor) {
    return descriptor.isRequired();
  }

  /**
   * Determine whether a target bean name is suggested for the given dependency
   * (typically - but not necessarily - declared with a single-value qualifier).
   *
   * @param descriptor the descriptor for the target method parameter or field
   * @return the qualifier value, if any
   */
  @Nullable
  default String getSuggestedName(DependencyDescriptor descriptor) {
    return null;
  }

  /**
   * Determine whether a default value is suggested for the given dependency.
   * <p>The default implementation simply returns {@code null}.
   *
   * @param descriptor the descriptor for the target method parameter or field
   * @return the value suggested (typically an expression String),
   * or {@code null} if none found
   */
  @Nullable
  default Object getSuggestedValue(DependencyDescriptor descriptor) {
    return null;
  }

  /**
   * Determine whether the given descriptor declares a qualifier beyond the type
   * (typically - but not necessarily - a specific kind of annotation).
   * <p>The default implementation returns {@code false}.
   *
   * @param descriptor the descriptor for the target method parameter or field
   * @return whether the descriptor declares a qualifier, narrowing the candidate
   * status beyond the type match
   * @see QualifierAnnotationAutowireCandidateResolver#hasQualifier
   */
  default boolean hasQualifier(DependencyDescriptor descriptor) {
    return false;
  }

  /**
   * Build a proxy for lazy resolution of the actual dependency target,
   * if demanded by the injection point.
   * <p>The default implementation simply returns {@code null}.
   *
   * @param descriptor the descriptor for the target method parameter or field
   * @param beanName the name of the bean that contains the injection point
   * @return the lazy resolution proxy for the actual dependency target,
   * or {@code null} if straight resolution is to be performed
   */
  @Nullable
  default Object getLazyResolutionProxyIfNecessary(DependencyDescriptor descriptor, @Nullable String beanName) {
    return null;
  }

  /**
   * Determine the proxy class for lazy resolution of the dependency target,
   * if demanded by the injection point.
   * <p>The default implementation simply returns {@code null}.
   *
   * @param descriptor the descriptor for the target method parameter or field
   * @param beanName the name of the bean that contains the injection point
   * @return the lazy resolution proxy class for the dependency target, if any
   */
  @Nullable
  default Class<?> getLazyResolutionProxyClass(DependencyDescriptor descriptor, @Nullable String beanName) {
    return null;
  }

  /**
   * Return a clone of this resolver instance if necessary, retaining its local
   * configuration and allowing for the cloned instance to get associated with
   * a new bean factory, or this original instance if there is no such state.
   * <p>The default implementation creates a separate instance via the default
   * class constructor, assuming no specific configuration state to copy.
   * Subclasses may override this with custom configuration state handling
   * or with standard {@link Cloneable} support (as implemented by Framework's
   * own configurable {@code AutowireCandidateResolver} variants), or simply
   * return {@code this} (as in {@link SimpleAutowireCandidateResolver}).
   *
   * @see GenericTypeAwareAutowireCandidateResolver#cloneIfNecessary()
   * @see ConfigurableBeanFactory#copyConfigurationFrom
   */
  default AutowireCandidateResolver cloneIfNecessary() {
    return BeanUtils.newInstance(getClass());
  }

}
