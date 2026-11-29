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

package infra.test.context.support;

import org.jspecify.annotations.Nullable;

import java.io.Serial;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;

import infra.context.ApplicationContext;
import infra.context.ConfigurableApplicationContext;
import infra.core.AttributeAccessor;
import infra.core.style.ToStringBuilder;
import infra.util.Assert;
import infra.test.annotation.DirtiesContext.HierarchyMode;
import infra.test.context.CacheAwareContextLoaderDelegate;
import infra.test.context.MergedContextConfiguration;
import infra.test.context.MethodInvoker;
import infra.test.context.TestContext;
import infra.util.CollectionUtils;
import infra.util.StringUtils;

/**
 * Default implementation of the {@link TestContext} interface.
 *
 * @author Sam Brannen
 * @author Juergen Hoeller
 * @author Rob Harrop
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class DefaultTestContext implements TestContext {

  @Serial
  private static final long serialVersionUID = -5827157174866681233L;

  private final Map<String, @Nullable Object> attributes = new ConcurrentHashMap<>(4);

  private final CacheAwareContextLoaderDelegate cacheAwareContextLoaderDelegate;

  private final MergedContextConfiguration mergedConfig;

  private final Class<?> testClass;

  private volatile @Nullable Object testInstance;

  private volatile @Nullable Method testMethod;

  private volatile @Nullable Throwable testException;

  private volatile MethodInvoker methodInvoker = MethodInvoker.DEFAULT_INVOKER;

  /**
   * Construct a new {@code DefaultTestContext} from the supplied arguments.
   *
   * @param testClass the test class for this test context
   * @param mergedConfig the merged application context
   * configuration for this test context
   * @param cacheAwareContextLoaderDelegate the delegate to use for loading
   * and closing the application context for this test context
   */
  public DefaultTestContext(Class<?> testClass, MergedContextConfiguration mergedConfig,
          CacheAwareContextLoaderDelegate cacheAwareContextLoaderDelegate) {

    Assert.notNull(testClass, "Test Class is required");
    Assert.notNull(mergedConfig, "MergedContextConfiguration is required");
    Assert.notNull(cacheAwareContextLoaderDelegate, "CacheAwareContextLoaderDelegate is required");
    this.testClass = testClass;
    this.mergedConfig = mergedConfig;
    this.cacheAwareContextLoaderDelegate = cacheAwareContextLoaderDelegate;
  }

  /**
   * <em>Copy constructor</em> for creating a new {@code DefaultTestContext}
   * based on the <em>attributes</em> and immutable state of the supplied context.
   * <p><em>Immutable state</em> includes all arguments supplied to the
   * {@linkplain #DefaultTestContext(Class, MergedContextConfiguration,
   * CacheAwareContextLoaderDelegate) standard constructor}.
   *
   * @throws NullPointerException if the supplied {@code DefaultTestContext}
   * is {@code null}
   */
  public DefaultTestContext(DefaultTestContext testContext) {
    this(testContext.testClass, testContext.mergedConfig,
            testContext.cacheAwareContextLoaderDelegate);
    this.attributes.putAll(testContext.attributes);
  }

  /**
   * Determine if the {@linkplain ApplicationContext application context} for
   * this test context is present in the context cache.
   *
   * @return {@code true} if the application context has already been loaded
   * and stored in the context cache
   * @see #getApplicationContext()
   * @see CacheAwareContextLoaderDelegate#isContextLoaded
   */
  @Override
  public boolean hasApplicationContext() {
    return this.cacheAwareContextLoaderDelegate.isContextLoaded(this.mergedConfig);
  }

  /**
   * Get the {@linkplain ApplicationContext application context} for this
   * test context.
   * <p>The default implementation delegates to the {@link CacheAwareContextLoaderDelegate}
   * that was supplied when this {@code TestContext} was constructed.
   *
   * @throws IllegalStateException if the context returned by the context
   * loader delegate is not <em>active</em> (i.e., has been closed)
   * @see CacheAwareContextLoaderDelegate#loadContext
   */
  @Override
  public ApplicationContext getApplicationContext() {
    ApplicationContext context = this.cacheAwareContextLoaderDelegate.loadContext(this.mergedConfig);
    if (context instanceof ConfigurableApplicationContext cac) {
      Assert.state(cac.isActive(), () -> """
              The ApplicationContext loaded for %s is not active. \
              This may be due to one of the following reasons: \
              1) the context was closed programmatically by user code; \
              2) the context was closed during parallel test execution either \
              according to @DirtiesContext semantics or due to automatic eviction \
              from the ContextCache due to a maximum cache size policy."""
              .formatted(mergedConfig));
    }
    this.cacheAwareContextLoaderDelegate.registerContextUsage(this.mergedConfig, this.testClass);
    return context;
  }

  /**
   * Mark the {@linkplain ApplicationContext application context} associated
   * with this test context as <em>unused</em> so that it can be safely
   * {@linkplain infra.context.ConfigurableApplicationContext#pause() paused}
   * if no other test classes are actively using the same application context.
   * <p>The default implementation delegates to the {@link CacheAwareContextLoaderDelegate}
   * that was supplied when this {@code TestContext} was constructed.
   *
   * @see CacheAwareContextLoaderDelegate#unregisterContextUsage(MergedContextConfiguration, Class)
   */
  @Override
  public void markApplicationContextUnused() {
    this.cacheAwareContextLoaderDelegate.unregisterContextUsage(this.mergedConfig, this.testClass);
  }

  /**
   * Mark the {@linkplain ApplicationContext application context} associated
   * with this test context as <em>dirty</em> (i.e., by removing it from the
   * context cache and closing it).
   * <p>The default implementation delegates to the {@link CacheAwareContextLoaderDelegate}
   * that was supplied when this {@code TestContext} was constructed.
   *
   * @see CacheAwareContextLoaderDelegate#closeContext
   */
  @Override
  public void markApplicationContextDirty(@Nullable HierarchyMode hierarchyMode) {
    this.cacheAwareContextLoaderDelegate.closeContext(this.mergedConfig, hierarchyMode);
  }

  @Override
  public final Class<?> getTestClass() {
    return this.testClass;
  }

  @Override
  public final Object getTestInstance() {
    Object testInstance = this.testInstance;
    Assert.state(testInstance != null, "No test instance");
    return testInstance;
  }

  @Override
  public final Method getTestMethod() {
    Method testMethod = this.testMethod;
    Assert.state(testMethod != null, "No test method");
    return testMethod;
  }

  @Override
  public final @Nullable Throwable getTestException() {
    return this.testException;
  }

  @Override
  public void updateState(@Nullable Object testInstance, @Nullable Method testMethod, @Nullable Throwable testException) {
    this.testInstance = testInstance;
    this.testMethod = testMethod;
    this.testException = testException;
  }

  @Override
  public final void setMethodInvoker(MethodInvoker methodInvoker) {
    Assert.notNull(methodInvoker, "MethodInvoker is required");
    this.methodInvoker = methodInvoker;
  }

  @Override
  public final MethodInvoker getMethodInvoker() {
    return this.methodInvoker;
  }

  @Override
  public void setAttribute(String name, @Nullable Object value) {
    Assert.notNull(name, "Name is required");
    synchronized(this.attributes) {
      if (value != null) {
        this.attributes.put(name, value);
      }
      else {
        this.attributes.remove(name);
      }
    }
  }

  @Override
  public void setAttributes(@Nullable Map<String, Object> attributes) {
    if (CollectionUtils.isNotEmpty(attributes)) {
      for (var entry : attributes.entrySet()) {
        setAttribute(entry.getKey(), entry.getValue());
      }
    }
  }

  @Override
  @Nullable
  public Object getAttribute(String name) {
    Assert.notNull(name, "Name is required");
    return this.attributes.get(name);
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T> T computeAttribute(String name, Function<String, @Nullable T> computeFunction) {
    Assert.notNull(name, "Name is required");
    Assert.notNull(computeFunction, "Compute function is required");
    Object value = this.attributes.computeIfAbsent(name, computeFunction);
    Assert.state(value != null,
            () -> "Compute function must not return null for attribute named '%s'".formatted(name));
    return (T) value;
  }

  @Override
  public void copyAttributeFrom(AttributeAccessor source) {
    Assert.notNull(source, "Source is required");
    Map<String, @Nullable Object> attributes = source.getAttributes();
    if (CollectionUtils.isNotEmpty(attributes)) {
      this.attributes.putAll(attributes);
    }
  }

  @Override
  public void clearAttributes() {
    attributes.clear();
  }

  @Override
  @Nullable
  public Object removeAttribute(String name) {
    Assert.notNull(name, "Name is required");
    return this.attributes.remove(name);
  }

  @Override
  public boolean hasAttribute(String name) {
    Assert.notNull(name, "Name is required");
    return this.attributes.containsKey(name);
  }

  @Override
  public String[] getAttributeNames() {
    synchronized(this.attributes) {
      return StringUtils.toStringArray(this.attributes.keySet());
    }
  }

  @Override
  public boolean hasAttributes() {
    return !attributes.isEmpty();
  }

  @Override
  public Map<String, @Nullable Object> getAttributes() {
    return attributes;
  }

  /**
   * Provide a String representation of this test context's state.
   */
  @Override
  public String toString() {
    return ToStringBuilder.forInstance(this)
            .append("testClass", this.testClass)
            .append("testInstance", this.testInstance)
            .append("testMethod", this.testMethod)
            .append("testException", this.testException)
            .append("mergedContextConfiguration", this.mergedConfig)
            .append("attributes", this.attributes)
            .toString();
  }

}
