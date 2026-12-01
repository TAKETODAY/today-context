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

import java.lang.annotation.Annotation;
import java.util.ArrayList;
import java.util.List;

import infra.context.annotation.Condition;
import infra.context.annotation.ConditionContext;
import infra.context.annotation.config.AutoConfigurationMetadata;
import infra.core.Ordered;
import infra.core.type.AnnotatedTypeMetadata;
import infra.util.CollectionUtils;
import infra.util.MultiValueMap;
import infra.util.ReflectionUtils;
import infra.util.StringUtils;

/**
 * {@link Condition} and that checks for the presence or absence of specific classes.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see ConditionalOnClass
 * @see ConditionalOnMissingClass
 * @since 1.0
 */
final class OnClassCondition extends FilteringInfraCondition implements Condition, Ordered {

  @Override
  protected ConditionOutcome[] getFilterOutcome(String[] configClasses, AutoConfigurationMetadata configMetadata) {
    // Split the work and perform half in a background thread if more than one
    // processor is available. Using a single additional thread seems to offer the
    // best performance. More threads make things worse.
    if (configClasses.length > 1 && Runtime.getRuntime().availableProcessors() > 1) {
      return resolveOutcomesThreaded(configClasses, configMetadata);
    }
    else {
      OutcomesResolver outcomesResolver = new StandardOutcomesResolver(configClasses, 0,
              configClasses.length, configMetadata, getBeanClassLoader());
      return outcomesResolver.resolveOutcomes();
    }
  }

  private ConditionOutcome[] resolveOutcomesThreaded(String[] configClasses, AutoConfigurationMetadata configMetadata) {
    int split = configClasses.length / 2;
    OutcomesResolver firstHalfResolver = createOutcomesResolver(configClasses, 0, split, configMetadata);
    OutcomesResolver secondHalfResolver = new StandardOutcomesResolver(
            configClasses, split, configClasses.length, configMetadata, getBeanClassLoader());

    ConditionOutcome[] secondHalf = secondHalfResolver.resolveOutcomes();
    ConditionOutcome[] firstHalf = firstHalfResolver.resolveOutcomes();
    ConditionOutcome[] outcomes = new ConditionOutcome[configClasses.length];
    System.arraycopy(firstHalf, 0, outcomes, 0, firstHalf.length);
    System.arraycopy(secondHalf, 0, outcomes, split, secondHalf.length);
    return outcomes;
  }

  private OutcomesResolver createOutcomesResolver(String[] autoConfigurationClasses,
          int start, int end, AutoConfigurationMetadata autoConfigurationMetadata) {
    var outcomesResolver = new StandardOutcomesResolver(
            autoConfigurationClasses, start, end, autoConfigurationMetadata, getBeanClassLoader());
    return new ThreadedOutcomesResolver(outcomesResolver);
  }

  @Override
  public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
    ClassLoader classLoader = context.getClassLoader();
    ConditionMessage matchMessage = ConditionMessage.empty();
    List<String> onClasses = getCandidates(metadata, ConditionalOnClass.class);
    if (onClasses != null) {
      List<String> missing = filter(onClasses, ClassNameFilter.MISSING, classLoader);
      if (!missing.isEmpty()) {
        return ConditionOutcome.noMatch(ConditionMessage.forCondition(ConditionalOnClass.class)
                .didNotFind("required class", "required classes")
                .items(ConditionMessage.Style.QUOTE, missing));
      }
      matchMessage = matchMessage.andCondition(ConditionalOnClass.class)
              .found("required class", "required classes")
              .items(ConditionMessage.Style.QUOTE, filter(onClasses, ClassNameFilter.PRESENT, classLoader));
    }
    List<String> onMissingClasses = getCandidates(metadata, ConditionalOnMissingClass.class);
    if (onMissingClasses != null) {
      List<String> present = filter(onMissingClasses, ClassNameFilter.PRESENT, classLoader);
      if (!present.isEmpty()) {
        return ConditionOutcome.noMatch(ConditionMessage.forCondition(ConditionalOnMissingClass.class)
                .found("unwanted class", "unwanted classes")
                .items(ConditionMessage.Style.QUOTE, present));
      }
      matchMessage = matchMessage.andCondition(ConditionalOnMissingClass.class)
              .didNotFind("unwanted class", "unwanted classes")
              .items(ConditionMessage.Style.QUOTE, filter(onMissingClasses, ClassNameFilter.MISSING, classLoader));
    }
    return ConditionOutcome.match(matchMessage);
  }

  @Nullable
  @SuppressWarnings("NullAway")
  private List<String> getCandidates(AnnotatedTypeMetadata metadata, Class<? extends Annotation> annotationType) {
    MultiValueMap<String, @Nullable Object> attributes = metadata.getAllAnnotationAttributes(annotationType, true);
    if (attributes == null) {
      return null;
    }
    List<String> candidates = new ArrayList<>();
    addAll(candidates, attributes.get("value"));
    addAll(candidates, attributes.get("name"));
    return candidates;
  }

  private void addAll(List<String> list, @Nullable List<@Nullable Object> itemsToAdd) {
    if (itemsToAdd != null) {
      for (Object item : itemsToAdd) {
        CollectionUtils.addAll(list, (String[]) item);
      }
    }
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE;
  }

  private interface OutcomesResolver {

    ConditionOutcome[] resolveOutcomes();

  }

  private static final class ThreadedOutcomesResolver implements OutcomesResolver {

    private final Thread thread;

    private volatile ConditionOutcome @Nullable [] outcomes;

    @Nullable
    private volatile Throwable failure;

    private ThreadedOutcomesResolver(OutcomesResolver outcomesResolver) {
      this.thread = new Thread(() -> {
        try {
          this.outcomes = outcomesResolver.resolveOutcomes();
        }
        catch (Throwable ex) {
          this.failure = ex;
        }
      });
      this.thread.start();
    }

    @Override
    public ConditionOutcome[] resolveOutcomes() {
      try {
        this.thread.join();
      }
      catch (InterruptedException ex) {
        Thread.currentThread().interrupt();
      }
      Throwable failure = this.failure;
      if (failure != null) {
        ReflectionUtils.rethrowRuntimeException(failure);
      }
      ConditionOutcome[] outcomes = this.outcomes;
      return outcomes != null ? outcomes : new ConditionOutcome[0];
    }

  }

  private record StandardOutcomesResolver(String[] configClasses, int start, int end,
          AutoConfigurationMetadata configMetadata, ClassLoader beanClassLoader) implements OutcomesResolver {

    @Override
    public ConditionOutcome[] resolveOutcomes() {
      return getOutcomes(this.configClasses, this.start, this.end, this.configMetadata);
    }

    @SuppressWarnings("NullAway")
    private ConditionOutcome[] getOutcomes(String[] autoConfigurationClasses,
            int start, int end, AutoConfigurationMetadata autoConfigurationMetadata) {
      ConditionOutcome[] outcomes = new ConditionOutcome[end - start];
      for (int i = start; i < end; i++) {
        String autoConfigurationClass = autoConfigurationClasses[i];
        if (autoConfigurationClass != null) {
          String candidates = autoConfigurationMetadata.get(autoConfigurationClass, "ConditionalOnClass");
          if (candidates != null) {
            outcomes[i - start] = getOutcome(candidates);
          }
        }
      }
      return outcomes;
    }

    @Nullable
    private ConditionOutcome getOutcome(String candidates) {
      try {
        if (!candidates.contains(",")) {
          return getOutcome(candidates, this.beanClassLoader);
        }
        for (String candidate : StringUtils.commaDelimitedListToStringArray(candidates)) {
          ConditionOutcome outcome = getOutcome(candidate, this.beanClassLoader);
          if (outcome != null) {
            return outcome;
          }
        }
      }
      catch (Exception ex) {
        // We'll get another chance later
      }
      return null;
    }

    @Nullable
    private ConditionOutcome getOutcome(String className, ClassLoader classLoader) {
      if (ClassNameFilter.MISSING.matches(className, classLoader)) {
        return ConditionOutcome.noMatch(ConditionMessage.forCondition(ConditionalOnClass.class)
                .didNotFind("required class")
                .items(ConditionMessage.Style.QUOTE, className));
      }
      return null;
    }

  }

}
