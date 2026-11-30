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

package infra.scheduling.annotation;

import org.aopalliance.aop.Advice;
import org.jspecify.annotations.Nullable;

import java.io.Serial;
import java.lang.annotation.Annotation;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.Executor;
import java.util.function.Supplier;

import infra.aop.Pointcut;
import infra.aop.interceptor.AsyncUncaughtExceptionHandler;
import infra.aop.support.AbstractPointcutAdvisor;
import infra.aop.support.ComposablePointcut;
import infra.aop.support.annotation.AnnotationMatchingPointcut;
import infra.beans.factory.BeanFactory;
import infra.beans.factory.BeanFactoryAware;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.function.SingletonSupplier;

/**
 * Advisor that activates asynchronous method execution through the {@link Async}
 * annotation. This annotation can be used at the method and type level in
 * implementation classes as well as in service interfaces.
 * <p>
 * Furthermore, a custom async annotation type may get specified through the
 * {@link #setAsyncAnnotationType "asyncAnnotationType"} property.
 *
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see Async
 * @see AnnotationAsyncExecutionInterceptor
 * @since 1.0
 */
public class AsyncAnnotationAdvisor extends AbstractPointcutAdvisor implements BeanFactoryAware {

  @Serial
  private static final long serialVersionUID = 1L;

  private final Advice advice;

  private Pointcut pointcut;

  /**
   * Create a new {@code AsyncAnnotationAdvisor} for bean-style configuration.
   */
  public AsyncAnnotationAdvisor() {
    this(null, (Supplier<AsyncUncaughtExceptionHandler>) null);
  }

  /**
   * Create a new {@code AsyncAnnotationAdvisor} for the given task executor.
   *
   * @param executor the task executor to use for asynchronous methods
   * (can be {@code null} to trigger default executor resolution)
   * @param exceptionHandler the {@link AsyncUncaughtExceptionHandler} to use to
   * handle unexpected exception thrown by asynchronous method executions
   * @see AnnotationAsyncExecutionInterceptor#getDefaultExecutor(BeanFactory)
   */
  public AsyncAnnotationAdvisor(@Nullable Executor executor,
          @Nullable AsyncUncaughtExceptionHandler exceptionHandler) {
    this(SingletonSupplier.ofNullable(executor), SingletonSupplier.ofNullable(exceptionHandler));
  }

  /**
   * Create a new {@code AsyncAnnotationAdvisor} for the given task executor.
   *
   * @param executor the task executor to use for asynchronous methods
   * (can be {@code null} to trigger default executor resolution)
   * @param exceptionHandler the {@link AsyncUncaughtExceptionHandler} to use to
   * handle unexpected exception thrown by asynchronous method executions
   * @see AnnotationAsyncExecutionInterceptor#getDefaultExecutor(BeanFactory)
   */
  public AsyncAnnotationAdvisor(@Nullable Supplier<Executor> executor,
          @Nullable Supplier<AsyncUncaughtExceptionHandler> exceptionHandler) {

    var asyncAnnoTypes = new LinkedHashSet<Class<? extends Annotation>>(2);
    asyncAnnoTypes.add(Async.class);

    ClassLoader classLoader = AsyncAnnotationAdvisor.class.getClassLoader();
    try {
      asyncAnnoTypes.add(ClassUtils.forName("jakarta.enterprise.concurrent.Asynchronous", classLoader));
    }
    catch (ClassNotFoundException ex) {
      // If Jakarta Concurrent API not present, simply ignore.
    }

    this.advice = buildAdvice(executor, exceptionHandler);
    this.pointcut = buildPointcut(asyncAnnoTypes);
  }

  /**
   * Set the 'async' annotation type.
   * <p>The default async annotation type is the {@link Async} annotation.
   * <p>This setter property exists so that developers can provide their own
   * (non-Infra-specific) annotation type to indicate that a method is to
   * be executed asynchronously.
   *
   * @param asyncAnnotationType the desired annotation type
   */
  public void setAsyncAnnotationType(Class<? extends Annotation> asyncAnnotationType) {
    Assert.notNull(asyncAnnotationType, "'asyncAnnotationType' is required");
    this.pointcut = buildPointcut(Set.of(asyncAnnotationType));
  }

  /**
   * Set the {@code BeanFactory} to be used when looking up executors by qualifier.
   */
  @Override
  public void setBeanFactory(BeanFactory beanFactory) {
    if (advice instanceof BeanFactoryAware aware) {
      aware.setBeanFactory(beanFactory);
    }
  }

  @Override
  public Advice getAdvice() {
    return this.advice;
  }

  @Override
  public Pointcut getPointcut() {
    return this.pointcut;
  }

  protected Advice buildAdvice(@Nullable Supplier<Executor> executor,
          @Nullable Supplier<AsyncUncaughtExceptionHandler> exceptionHandler) {
    var interceptor = new AnnotationAsyncExecutionInterceptor(null);
    interceptor.configure(executor, exceptionHandler);
    return interceptor;
  }

  /**
   * Calculate a pointcut for the given async annotation types, if any.
   *
   * @param asyncAnnotationTypes the async annotation types to introspect
   * @return the applicable Pointcut object, or {@code null} if none
   */
  protected Pointcut buildPointcut(Set<Class<? extends Annotation>> asyncAnnotationTypes) {
    ComposablePointcut result = null;
    for (Class<? extends Annotation> asyncAnnotationType : asyncAnnotationTypes) {
      var cpc = new AnnotationMatchingPointcut(asyncAnnotationType, true);
      var mpc = new AnnotationMatchingPointcut(null, asyncAnnotationType, true);
      if (result == null) {
        result = new ComposablePointcut(cpc);
      }
      else {
        result.union(cpc);
      }
      result = result.union(mpc);
    }
    return result != null ? result : Pointcut.TRUE;
  }

}
