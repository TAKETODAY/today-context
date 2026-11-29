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

package infra.aop.scope;

import org.jspecify.annotations.Nullable;

import java.util.function.Predicate;

import javax.lang.model.element.Modifier;

import infra.aot.generate.GeneratedMethod;
import infra.aot.generate.GenerationContext;
import infra.beans.factory.aot.BeanRegistrationAotContribution;
import infra.beans.factory.aot.BeanRegistrationAotProcessor;
import infra.beans.factory.aot.BeanRegistrationCode;
import infra.beans.factory.aot.BeanRegistrationCodeFragments;
import infra.beans.factory.aot.BeanRegistrationCodeFragmentsDecorator;
import infra.beans.factory.config.BeanDefinition;
import infra.beans.factory.config.ConfigurableBeanFactory;
import infra.beans.factory.support.InstanceSupplier;
import infra.beans.factory.support.RegisteredBean;
import infra.beans.factory.support.RootBeanDefinition;
import infra.core.ResolvableType;
import infra.javapoet.ClassName;
import infra.javapoet.CodeBlock;
import infra.logging.Logger;
import infra.logging.LoggerFactory;

/**
 * {@link BeanRegistrationAotProcessor} for {@link ScopedProxyFactoryBean}.
 *
 * @author Stephane Nicoll
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ScopedProxyBeanRegistrationAotProcessor implements BeanRegistrationAotProcessor {

  private static final Logger logger = LoggerFactory.getLogger(ScopedProxyBeanRegistrationAotProcessor.class);

  @Override
  @Nullable
  @SuppressWarnings("NullAway")
  public BeanRegistrationAotContribution processAheadOfTime(RegisteredBean registeredBean) {
    Class<?> beanClass = registeredBean.getBeanClass();
    if (beanClass.equals(ScopedProxyFactoryBean.class)) {
      String targetBeanName = getTargetBeanName(registeredBean.getMergedBeanDefinition());
      BeanDefinition targetBeanDefinition =
              getTargetBeanDefinition(registeredBean.getBeanFactory(), targetBeanName);
      if (targetBeanDefinition == null) {
        logger.warn("Could not handle {}: no target bean definition found with name {}",
                ScopedProxyFactoryBean.class.getSimpleName(), targetBeanName);
        return null;
      }
      return BeanRegistrationAotContribution.withCustomCodeFragments(codeFragments ->
              new ScopedProxyBeanRegistrationCodeFragments(codeFragments, registeredBean,
                      targetBeanName, targetBeanDefinition));
    }
    return null;
  }

  @Nullable
  private String getTargetBeanName(BeanDefinition beanDefinition) {
    Object value = beanDefinition.getPropertyValues().getPropertyValue("targetBeanName");
    return (value instanceof String targetBeanName ? targetBeanName : null);
  }

  @Nullable
  private BeanDefinition getTargetBeanDefinition(
          ConfigurableBeanFactory beanFactory, @Nullable String targetBeanName) {

    if (targetBeanName != null && beanFactory.containsBean(targetBeanName)) {
      return beanFactory.getMergedBeanDefinition(targetBeanName);
    }
    return null;
  }

  private static class ScopedProxyBeanRegistrationCodeFragments extends BeanRegistrationCodeFragmentsDecorator {

    private static final String REGISTERED_BEAN_PARAMETER_NAME = "registeredBean";

    private final RegisteredBean registeredBean;

    private final String targetBeanName;

    private final BeanDefinition targetBeanDefinition;

    ScopedProxyBeanRegistrationCodeFragments(BeanRegistrationCodeFragments delegate,
            RegisteredBean registeredBean, String targetBeanName, BeanDefinition targetBeanDefinition) {

      super(delegate);
      this.registeredBean = registeredBean;
      this.targetBeanName = targetBeanName;
      this.targetBeanDefinition = targetBeanDefinition;
    }

    @Override
    public ClassName getTarget(RegisteredBean registeredBean) {
      return ClassName.get(targetBeanDefinition.getResolvableType().toClass());
    }

    @Override
    public CodeBlock generateNewBeanDefinitionCode(GenerationContext generationContext,
            ResolvableType beanType, BeanRegistrationCode beanRegistrationCode) {

      return super.generateNewBeanDefinitionCode(generationContext,
              targetBeanDefinition.getResolvableType(), beanRegistrationCode);
    }

    @Override
    public CodeBlock generateSetBeanDefinitionPropertiesCode(
            GenerationContext generationContext,
            BeanRegistrationCode beanRegistrationCode,
            RootBeanDefinition beanDefinition, Predicate<String> attributeFilter) {

      RootBeanDefinition processedBeanDefinition = new RootBeanDefinition(beanDefinition);
      processedBeanDefinition.setTargetType(targetBeanDefinition.getResolvableType());
      processedBeanDefinition.getPropertyValues()
              .remove("targetBeanName");
      return super.generateSetBeanDefinitionPropertiesCode(generationContext,
              beanRegistrationCode, processedBeanDefinition, attributeFilter);
    }

    @Override
    public CodeBlock generateInstanceSupplierCode(GenerationContext generationContext,
            BeanRegistrationCode beanRegistrationCode, boolean allowDirectSupplierShortcut) {

      GeneratedMethod generatedMethod = beanRegistrationCode.getMethods()
              .add("getScopedProxyInstance", method -> {
                method.addJavadoc("Create the scoped proxy bean instance for '$L'.",
                        registeredBean.getBeanName());
                method.addModifiers(Modifier.PRIVATE, Modifier.STATIC);
                method.returns(ScopedProxyFactoryBean.class);
                method.addParameter(RegisteredBean.class, REGISTERED_BEAN_PARAMETER_NAME);
                method.addStatement("$T factory = new $T()",
                        ScopedProxyFactoryBean.class, ScopedProxyFactoryBean.class);
                method.addStatement("factory.setTargetBeanName($S)", this.targetBeanName);
                method.addStatement("factory.setBeanFactory($L.getBeanFactory())", REGISTERED_BEAN_PARAMETER_NAME);
                method.addStatement("return factory");
              });
      return CodeBlock.of("$T.of($L)", InstanceSupplier.class,
              generatedMethod.toMethodReference().toCodeBlock());
    }

  }

}

