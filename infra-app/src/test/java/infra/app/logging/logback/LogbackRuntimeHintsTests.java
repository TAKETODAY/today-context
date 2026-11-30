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

package infra.app.logging.logback;

import org.junit.jupiter.api.Test;
import org.slf4j.bridge.SLF4JBridgeHandler;

import java.io.IOException;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;

import ch.qos.logback.classic.LoggerContext;
import ch.qos.logback.classic.pattern.SyslogStartConverter;
import ch.qos.logback.core.pattern.Converter;
import ch.qos.logback.core.rolling.helper.DateTokenConverter;
import ch.qos.logback.core.rolling.helper.IntegerTokenConverter;
import infra.aot.hint.MemberCategory;
import infra.aot.hint.ReflectionHints;
import infra.aot.hint.RuntimeHints;
import infra.aot.hint.TypeHint;
import infra.core.io.PathMatchingPatternResourceLoader;
import infra.core.io.Resource;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class LogbackRuntimeHintsTests {

  @Test
  void registersHintsForTypesCheckedByLogbackLoggingSystem() {
    ReflectionHints reflection = registerHints();
    assertThat(reflection.getTypeHint(LoggerContext.class)).isNotNull();
    assertThat(reflection.getTypeHint(SLF4JBridgeHandler.class)).isNotNull();
  }

  @Test
  void registersHintsForBuiltInLogbackConverters() {
    ReflectionHints reflection = registerHints();
    assertThat(logbackConverters()).allSatisfy(registeredForPublicConstructorInvocation(reflection));
  }

  @Test
  void registersHintsForInfraBootConverters() throws IOException {
    ReflectionHints reflection = registerHints();
    assertThat(converterClasses()).allSatisfy(registeredForPublicConstructorInvocation(reflection));
  }

  @SuppressWarnings("unchecked")
  private Stream<Class<Converter<?>>> converterClasses() throws IOException {
    PathMatchingPatternResourceLoader resolver = new PathMatchingPatternResourceLoader();
    return resolver.getResources("classpath:infra/app/logging/logback/*.class").stream()
            .filter(Resource::isFile)
            .map(this::loadClass)
            .filter(Converter.class::isAssignableFrom)
            .map((type) -> (Class<Converter<?>>) type);
  }

  private Class<?> loadClass(Resource resource) {
    try {
      String filename = resource.getName();
      assertThat(filename).isNotNull();
      return getClass().getClassLoader()
              .loadClass("infra.app.logging.logback." + resource.getName().replace(".class", ""));
    }
    catch (ClassNotFoundException ex) {
      throw new RuntimeException(ex);
    }
  }

  @Test
  void doesNotRegisterHintsWhenLoggerContextIsNotAvailable() {
    RuntimeHints hints = new RuntimeHints();
    new LogbackRuntimeHints().registerHints(hints, ClassLoader.getPlatformClassLoader());
    assertThat(hints.reflection().typeHints()).isEmpty();
  }

  private ReflectionHints registerHints() {
    RuntimeHints hints = new RuntimeHints();
    new LogbackRuntimeHints().registerHints(hints, getClass().getClassLoader());
    return hints.reflection();
  }

  private Consumer<Class<?>> registeredForPublicConstructorInvocation(ReflectionHints reflection) {
    return (converter) -> {
      TypeHint typeHint = reflection.getTypeHint(converter);
      assertThat(typeHint).isNotNull();
      assertThat(typeHint.getMemberCategories()).containsExactly(MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
    };
  }

  private List<Class<?>> logbackConverters() {
    return List.of(DateTokenConverter.class, IntegerTokenConverter.class, SyslogStartConverter.class);
  }

}