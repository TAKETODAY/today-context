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

import infra.context.annotation.Condition;
import infra.context.annotation.ConditionContext;
import infra.core.env.Environment;
import infra.core.type.AnnotatedTypeMetadata;

/**
 * {@link Condition} that checks for a required {@link Threading}.
 *
 * @author Moritz Halbritter
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see ConditionalOnThreading
 * @since 1.0
 */
class OnThreadingCondition extends InfraCondition {

  @SuppressWarnings("NullAway")
  @Override
  public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
    Threading threading = metadata.getAnnotation(ConditionalOnThreading.class)
            .getEnum("value", Threading.class);
    return getMatchOutcome(context.getEnvironment(), threading);
  }

  private ConditionOutcome getMatchOutcome(Environment environment, Threading threading) {
    String name = threading.name();
    ConditionMessage.Builder message = ConditionMessage.forCondition(ConditionalOnThreading.class);
    if (threading.isActive(environment)) {
      return ConditionOutcome.match(message.foundExactly(name));
    }
    return ConditionOutcome.noMatch(message.didNotFind(name).atAll());
  }

}
