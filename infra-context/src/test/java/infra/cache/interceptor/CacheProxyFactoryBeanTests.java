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

package infra.cache.interceptor;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

import infra.aop.support.StaticMethodMatcherPointcut;
import infra.beans.factory.support.StandardBeanFactory;
import infra.cache.Cache;
import infra.cache.annotation.EnableCaching;
import infra.cache.concurrent.ConcurrentMapCache;
import infra.cache.concurrent.ConcurrentMapCacheManager;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for {@link CacheProxyFactoryBean}.
 *
 * @author John Blum
 * @author Juergen Hoeller
 */
public class CacheProxyFactoryBeanTests {

  @Test
  public void configurationClassWithCacheProxyFactoryBean() {
    var applicationContext =
            new AnnotationConfigApplicationContext(CacheProxyFactoryBeanConfiguration.class);
    Greeter greeter = applicationContext.getBean("greeter", Greeter.class);
    assertThat(greeter).isNotNull();
    assertThat(greeter.isCacheMiss()).isFalse();
    assertThat(greeter.greet("John")).isEqualTo("Hello John!");
    assertThat(greeter.isCacheMiss()).isTrue();
    assertThat(greeter.greet("Jon")).isEqualTo("Hello Jon!");
    assertThat(greeter.isCacheMiss()).isTrue();
    assertThat(greeter.greet("John")).isEqualTo("Hello John!");
    assertThat(greeter.isCacheMiss()).isFalse();
    assertThat(greeter.greet()).isEqualTo("Hello World!");
    assertThat(greeter.isCacheMiss()).isTrue();
    assertThat(greeter.greet()).isEqualTo("Hello World!");
    assertThat(greeter.isCacheMiss()).isFalse();
  }

  @ParameterizedTest
  @ValueSource(booleans = { false, true })
  void customKeyGeneratorAndPointcutWithExplicitCacheSelection(boolean useCustomResolver) {
    ConcurrentMapCacheManager cacheManager = new ConcurrentMapCacheManager("greetings");
    Cache cache = useCustomResolver ? new ConcurrentMapCache("greetings") : cacheManager.getCache("greetings");
    StandardBeanFactory beanFactory = new StandardBeanFactory();
    CacheableOperation.Builder operation = new CacheableOperation.Builder();
    operation.setCacheName("greetings");
    NameMatchCacheOperationSource source = new NameMatchCacheOperationSource();
    source.addCacheMethod("greet", List.of(operation.build()));

    CacheProxyFactoryBean factoryBean = new CacheProxyFactoryBean();
    factoryBean.setTarget(new SimpleGreeter());
    factoryBean.setBeanFactory(beanFactory);
    factoryBean.setCacheOperationSources(source);
    factoryBean.setCacheManager(cacheManager);
    if (useCustomResolver) {
      factoryBean.setCacheResolver(context -> List.of(cache));
    }
    factoryBean.setKeyGenerator((target, method, params) -> "greeting:" + params[0]);
    factoryBean.setPointcut(new StaticMethodMatcherPointcut() {
      @Override
      public boolean matches(Method method, Class<?> targetClass) {
        return method.getName().equals("greet") && method.getParameterCount() == 1;
      }
    });

    factoryBean.afterPropertiesSet();
    factoryBean.afterSingletonsInstantiated(beanFactory);

    Greeter greeter = (Greeter) factoryBean.getObject();
    assertThat(greeter.greet("John")).isEqualTo("Hello John!");
    assertThat(greeter.isCacheMiss()).isTrue();
    assertThat(greeter.greet("John")).isEqualTo("Hello John!");
    assertThat(greeter.isCacheMiss()).isFalse();
    assertThat(cache.get("greeting:John", String.class)).isEqualTo("Hello John!");

    assertThat(greeter.greet()).isEqualTo("Hello World!");
    assertThat(greeter.isCacheMiss()).isTrue();
    assertThat(greeter.greet()).isEqualTo("Hello World!");
    assertThat(greeter.isCacheMiss()).isTrue();
    assertThat(cache.get("greeting:World")).isNull();
  }

  @Configuration
  @EnableCaching
  static class CacheProxyFactoryBeanConfiguration {

    @Bean
    ConcurrentMapCacheManager cacheManager() {
      return new ConcurrentMapCacheManager("Greetings");
    }

    @Bean
    CacheProxyFactoryBean greeter() {
      CacheProxyFactoryBean factoryBean = new CacheProxyFactoryBean();
      factoryBean.setCacheOperationSources(newCacheOperationSource("greet", newCacheOperation("Greetings")));
      factoryBean.setTarget(new SimpleGreeter());
      return factoryBean;
    }

    CacheOperationSource newCacheOperationSource(String methodName, CacheOperation... cacheOperations) {
      NameMatchCacheOperationSource cacheOperationSource = new NameMatchCacheOperationSource();
      cacheOperationSource.addCacheMethod(methodName, Arrays.asList(cacheOperations));
      return cacheOperationSource;
    }

    CacheableOperation newCacheOperation(String cacheName) {
      CacheableOperation.Builder builder = new CacheableOperation.Builder();
      builder.setCacheManager("cacheManager");
      builder.setCacheName(cacheName);
      return builder.build();
    }
  }

  interface Greeter {

    default boolean isCacheHit() {
      return !isCacheMiss();
    }

    boolean isCacheMiss();

    void setCacheMiss();

    default String greet() {
      return greet("World");
    }

    default String greet(String name) {
      setCacheMiss();
      return String.format("Hello %s!", name);
    }
  }

  static class SimpleGreeter implements Greeter {

    private final AtomicBoolean cacheMiss = new AtomicBoolean();

    @Override
    public boolean isCacheMiss() {
      return this.cacheMiss.getAndSet(false);
    }

    @Override
    public void setCacheMiss() {
      this.cacheMiss.set(true);
    }
  }

}
