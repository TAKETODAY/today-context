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

package infra.context.annotation;

import java.lang.reflect.Method;

import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.core.annotation.AnnotatedElementUtils;
import infra.core.annotation.AnnotationAttributes;
import infra.core.type.MethodMetadata;
import infra.stereotype.Component;
import infra.util.ConcurrentReferenceHashMap;

/**
 * Utilities for processing {@link Component}-annotated methods.
 *
 * @author Chris Beams
 * @author Juergen Hoeller
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
abstract class BeanAnnotationHelper {

  private static final ConcurrentReferenceHashMap<Method, String> beanNameCache = new ConcurrentReferenceHashMap<>();

  private static final ConcurrentReferenceHashMap<Method, Boolean> scopedProxyCache = new ConcurrentReferenceHashMap<>();

  public static boolean isBeanAnnotated(Method method) {
    return AnnotatedElementUtils.hasAnnotation(method, Component.class);
  }

  public static String determineBeanNameFor(Method beanMethod, ConfigurableBeanFactory beanFactory) {
    String beanName = retrieveBeanNameFor(beanMethod);
    if (beanFactory.getSingleton(AnnotationConfigUtils.CONFIGURATION_BEAN_NAME_GENERATOR) instanceof ConfigurationBeanNameGenerator cbng) {
      return cbng.deriveBeanName(MethodMetadata.introspect(beanMethod), !beanName.isEmpty() ? beanName : null);
    }
    return determineBeanNameFrom(beanName, beanMethod);
  }

  public static String determineBeanNameFor(Method beanMethod) {
    return determineBeanNameFrom(retrieveBeanNameFor(beanMethod), beanMethod);
  }

  private static String retrieveBeanNameFor(Method beanMethod) {
    String beanName = beanNameCache.get(beanMethod);
    if (beanName == null) {
      // By default, the bean name is empty (indicating a name to be derived from the method name)
      beanName = "";
      // Check to see if the user has explicitly set a custom bean name...
      AnnotationAttributes bean = AnnotatedElementUtils.findMergedAnnotationAttributes(beanMethod,
              Component.class, false, false);
      if (bean != null) {
        String[] names = bean.getStringArray("name");
        if (names.length > 0) {
          beanName = names[0];
        }
      }
      beanNameCache.put(beanMethod, beanName);
    }
    return beanName;
  }

  private static String determineBeanNameFrom(String derivedBeanName, Method beanMethod) {
    return (!derivedBeanName.isEmpty() ? derivedBeanName : beanMethod.getName());
  }

  public static boolean isScopedProxy(Method beanMethod) {
    Boolean scopedProxy = scopedProxyCache.get(beanMethod);
    if (scopedProxy == null) {
      AnnotationAttributes scope =
              AnnotatedElementUtils.findMergedAnnotationAttributes(beanMethod, Scope.class, false, false);
      scopedProxy = (scope != null && scope.getEnum("proxyMode") != ScopedProxyMode.NO);
      scopedProxyCache.put(beanMethod, scopedProxy);
    }
    return scopedProxy;
  }

  static void clearCaches() {
    scopedProxyCache.clear();
    beanNameCache.clear();
  }

}
