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

package infra.context.condition;

import org.jspecify.annotations.Nullable;

import java.util.List;

import infra.context.WebEnvironment;
import infra.context.annotation.Condition;
import infra.context.annotation.ConditionContext;
import infra.context.annotation.config.AutoConfigurationMetadata;
import infra.context.condition.ConditionalOnWebApplication.Type;
import infra.core.Ordered;
import infra.core.type.AnnotatedTypeMetadata;
import infra.util.ClassUtils;
import infra.util.Feature;

import static infra.util.FeatureDetector.isMissing;

/**
 * {@link Condition} that checks for the presence or absence of
 * web.
 *
 * @author Dave Syer
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see ConditionalOnWebApplication
 * @see ConditionalOnNotWebApplication
 * @since 1.0
 */
class OnWebApplicationCondition extends FilteringInfraCondition implements Ordered {

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE + 20;
  }

  @SuppressWarnings("NullAway")
  @Override
  protected @Nullable ConditionOutcome[] getFilterOutcome(String[] configClasses, AutoConfigurationMetadata configMetadata) {
    @Nullable ConditionOutcome[] outcomes = new ConditionOutcome[configClasses.length];
    for (int i = 0; i < outcomes.length; i++) {
      String autoConfigurationClass = configClasses[i];
      if (autoConfigurationClass != null) {
        outcomes[i] = getFilterOutcome(configMetadata.get(autoConfigurationClass, "ConditionalOnWebApplication"));
      }
    }
    return outcomes;
  }

  private @Nullable ConditionOutcome getFilterOutcome(@Nullable String type) {
    if (Type.MVC.name().equals(type) && isMissing(Feature.WEB_MVC, getBeanClassLoader())) {
      return ConditionOutcome.noMatch(ConditionMessage.forCondition(ConditionalOnWebApplication.class)
              .didNotFind("Web MVC application classes").atAll());
    }
    return null;
  }

  @Override
  public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
    boolean required = metadata.isAnnotated(ConditionalOnWebApplication.class);
    ConditionOutcome outcome = isWebApplication(context, metadata, required);
    if (required && !outcome.isMatch()) {
      return ConditionOutcome.noMatch(outcome.getConditionMessage());
    }
    if (!required && outcome.isMatch()) {
      // ConditionalOnNotWebApplication
      return ConditionOutcome.noMatch(outcome.getConditionMessage());
    }
    return ConditionOutcome.match(outcome.getConditionMessage());
  }

  private ConditionOutcome isWebApplication(ConditionContext context, AnnotatedTypeMetadata metadata, boolean required) {
    return switch (deduceType(metadata)) {
      case MVC -> isMvcWebApplication(context);
      case REACTIVE -> isReactiveWebApplication(context);
      default -> isAnyWebApplication(context, required);
    };
  }

  private ConditionOutcome isAnyWebApplication(ConditionContext context, boolean required) {
    var message = ConditionMessage.forCondition(ConditionalOnWebApplication.class, required ? "(required)" : "");

    ConditionOutcome mvcOutcome = isMvcWebApplication(context);
    if (mvcOutcome.isMatch() && required) {
      return new ConditionOutcome(mvcOutcome.isMatch(), message.because(mvcOutcome.getMessage()));
    }
    ConditionOutcome reactiveOutcome = isReactiveWebApplication(context);
    if (reactiveOutcome.isMatch() && required) {
      return new ConditionOutcome(reactiveOutcome.isMatch(), message.because(reactiveOutcome.getMessage()));
    }
    return new ConditionOutcome(reactiveOutcome.isMatch() || mvcOutcome.isMatch(),
            message.because(mvcOutcome.getMessage())
                    .append("and").append(reactiveOutcome.getMessage()));
  }

  private ConditionOutcome isReactiveWebApplication(ConditionContext context) {
    var message = ConditionMessage.forCondition("");

    if (context.getEnvironment() instanceof WebEnvironment environment && environment.isReactive()) {
      return ConditionOutcome.match(message.because("reactive web application mode is active"));
    }
    return ConditionOutcome.noMatch(message.because("not a reactive web application"));
  }

  private ConditionOutcome isMvcWebApplication(ConditionContext context) {
    var message = ConditionMessage.forCondition("");
    if (isMissing(Feature.WEB_MVC, context.getClassLoader())) {
      return ConditionOutcome.noMatch(message.didNotFind("web mvc application classes").atAll());
    }

    if (context.getEnvironment() instanceof WebEnvironment environment) {
      return environment.isReactive()
              ? ConditionOutcome.noMatch(message.because("reactive web application mode is active"))
              : ConditionOutcome.match(message.foundExactly("MVC web environment"));
    }

    if (context.getBeanFactory() != null) {
      if (context.getBeanFactory().getRegisteredScope("session") != null) {
        return ConditionOutcome.match(message.foundExactly("'session' scope"));
      }
    }

    for (String name : List.of("infra.web.server.context.GenericWebServerApplicationContext", "infra.web.mock.WebApplicationContext")) {
      Class<?> gwsac = ClassUtils.load(name, context.getClassLoader());
      if (gwsac != null) {
        if (gwsac.isInstance(context.getResourceLoader())) {
          return ConditionOutcome.match(message.foundExactly(name));
        }
      }
    }
    return ConditionOutcome.noMatch(message.because("not a web application"));
  }

  private Type deduceType(AnnotatedTypeMetadata metadata) {
    var annotation = metadata.getAnnotation(ConditionalOnWebApplication.class);
    if (annotation.isPresent()) {
      return annotation.getEnum("type", Type.class);
    }
    return Type.ANY;
  }

}
