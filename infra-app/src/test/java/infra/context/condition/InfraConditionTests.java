/*
 * Copyright 2017 - 2026 the TODAY authors.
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

package infra.context.condition;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import java.net.URL;
import java.net.URLClassLoader;

import infra.beans.factory.support.StandardBeanFactory;
import infra.context.annotation.AnnotationConfigApplicationContext;
import infra.context.annotation.Bean;
import infra.context.annotation.Condition;
import infra.context.annotation.ConditionContext;
import infra.context.annotation.Conditional;
import infra.context.annotation.Configuration;
import infra.core.type.AnnotatedTypeMetadata;
import infra.core.type.AnnotationMetadata;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

/**
 * Tests for {@link InfraCondition}.
 *
 * @author Phillip Webb
 */
@SuppressWarnings("resource")
class InfraConditionTests {

  @Test
  void sensibleClassException() {
    assertThatIllegalStateException().isThrownBy(() -> new AnnotationConfigApplicationContext(ErrorOnClass.class))
            .withMessageContaining("Error processing condition on " + ErrorOnClass.class.getName());
  }

  @Test
  void sensibleMethodException() {
    assertThatIllegalStateException().isThrownBy(() -> new AnnotationConfigApplicationContext(ErrorOnMethod.class))
            .withMessageContaining("Error processing condition on " + ErrorOnMethod.class.getName() + ".myBean");
  }

  @Test
  void reportsMissingDependenciesWithTheConfigurationNameAndCause() {
    var failure = new NoClassDefFoundError("example/dependency/Missing");
    var condition = new InfraCondition() {
      @Override
      public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
        throw failure;
      }
    };
    var metadata = AnnotationMetadata.introspect(ErrorOnClass.class);
    var context = mock(ConditionContext.class);

    assertThatIllegalStateException().isThrownBy(() -> condition.matches(context, metadata))
            .withMessageContaining(metadata.getClassName())
            .withMessageContaining("example/dependency/Missing not found")
            .withCause(failure);
  }

  @Test
  void recordsAndTracesMatchingAndNonMatchingOutcomes() throws Exception {
    var report = ConditionEvaluationReport.get(new StandardBeanFactory());
    var context = mock(ConditionContext.class);
    given(context.getEvaluationReport()).willReturn(report);
    var first = AnnotationMetadata.introspect(ErrorOnClass.class);
    var second = AnnotationMetadata.introspect(ErrorOnMethod.class);

    Logger logger = (Logger) LoggerFactory.getLogger(InfraCondition.class);
    Level previous = logger.getLevel();
    var appender = new ListAppender<ILoggingEvent>();
    appender.start();
    logger.addAppender(appender);
    logger.setLevel(Level.TRACE);
    // The logger captures whether debug is enabled when the condition class is initialized.
    URL[] locations = { InfraCondition.class.getProtectionDomain().getCodeSource().getLocation(),
            getClass().getProtectionDomain().getCodeSource().getLocation() };
    try (var loader = new URLClassLoader(locations, getClass().getClassLoader()) {
      @Override
      protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.equals(InfraCondition.class.getName()) || name.equals(FixedOutcomeCondition.class.getName())) {
          Class<?> loaded = findLoadedClass(name);
          return loaded != null ? loaded : findClass(name);
        }
        return super.loadClass(name, resolve);
      }
    }) {
      var constructor = loader.loadClass(FixedOutcomeCondition.class.getName()).getDeclaredConstructor(ConditionOutcome.class);
      constructor.setAccessible(true);
      Condition matching = (Condition) constructor.newInstance(ConditionOutcome.match());
      Condition nonMatching = (Condition) constructor.newInstance(ConditionOutcome.noMatch("flag is disabled"));
      assertThat(matching.matches(context, first)).isTrue();
      assertThat(nonMatching.matches(context, second)).isFalse();
      assertThat(report.getConditionAndOutcomesBySource().get(first.getClassName()).isFullMatch()).isTrue();
      assertThat(report.getConditionAndOutcomesBySource().get(second.getClassName()).isFullMatch()).isFalse();
      assertThat(appender.list).extracting(ILoggingEvent::getFormattedMessage)
              .anySatisfy(message -> assertThat(message).contains(first.getClassName() + " matched"))
              .anySatisfy(message -> assertThat(message).contains(second.getClassName() + " did not match due to flag is disabled"));
    }
    finally {
      logger.setLevel(previous);
      logger.detachAppender(appender);
      appender.stop();
    }
  }

  @Test
  void anyMatchesChecksBothConditionTypesAndStopsOnFirstMatch() {
    var context = mock(ConditionContext.class);
    var metadata = AnnotationMetadata.introspect(ErrorOnClass.class);
    var noMatch = new FixedOutcomeCondition(ConditionOutcome.noMatch("flag is disabled"));
    Condition matching = mock(Condition.class);
    given(matching.matches(context, metadata)).willReturn(true);
    Condition notReached = mock(Condition.class);

    assertThat(noMatch.anyMatches(context, metadata, noMatch)).isFalse();
    assertThat(noMatch.anyMatches(context, metadata, noMatch, matching, notReached)).isTrue();
    verifyNoInteractions(notReached);
    verifyNoInteractions(context);
  }

  private static class FixedOutcomeCondition extends InfraCondition {

    private final ConditionOutcome outcome;

    public FixedOutcomeCondition(ConditionOutcome outcome) {
      this.outcome = outcome;
    }

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
      return outcome;
    }

  }

  @Configuration(proxyBeanMethods = false)
  @Conditional(AlwaysThrowsCondition.class)
  static class ErrorOnClass {

  }

  @Configuration(proxyBeanMethods = false)
  static class ErrorOnMethod {

    @Bean
    @Conditional(AlwaysThrowsCondition.class)
    String myBean() {
      return "bean";
    }

  }

  static class AlwaysThrowsCondition extends InfraCondition {

    @Override
    public ConditionOutcome getMatchOutcome(ConditionContext context, AnnotatedTypeMetadata metadata) {
      throw new RuntimeException("Oh no!");
    }

  }

}
