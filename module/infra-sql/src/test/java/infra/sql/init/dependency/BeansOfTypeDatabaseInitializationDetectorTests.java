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

package infra.sql.init.dependency;

import org.junit.jupiter.api.Test;

import java.util.Set;
import java.util.function.Supplier;

import infra.beans.factory.config.ConfigurableBeanFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class BeansOfTypeDatabaseInitializationDetectorTests {

  private final ConfigurableBeanFactory beanFactory = mock(ConfigurableBeanFactory.class);

  @Test
  void initializerDetectorFindsMatchingBeansWithoutEagerInitialization() {
    given(beanFactory.getBeanNamesForType(String.class, true, false)).willReturn(new String[] { "initializer" });

    assertThat(initializerDetector(() -> Set.of(String.class)).detect(beanFactory)).containsExactly("initializer");
  }

  @Test
  void dependentDetectorFindsMatchingBeansWithoutEagerInitialization() {
    given(beanFactory.getBeanNamesForType(Integer.class, true, false)).willReturn(new String[] { "dependent" });

    assertThat(dependentDetector(() -> Set.of(Integer.class)).detect(beanFactory)).containsExactly("dependent");
  }

  @Test
  void skipsDetectionWhenTheOptionalBeanTypeCannotBeLoaded() {
    Supplier<Set<Class<?>>> unavailable = () -> {
      throw new NoClassDefFoundError("optional JDBC library unavailable");
    };

    assertThat(initializerDetector(unavailable).detect(beanFactory)).isEmpty();
    assertThat(dependentDetector(unavailable).detect(beanFactory)).isEmpty();
    then(beanFactory).shouldHaveNoInteractions();
  }

  private static DatabaseInitializerDetector initializerDetector(Supplier<Set<Class<?>>> types) {
    return new AbstractBeansOfTypeDatabaseInitializerDetector() {
      @Override
      protected Set<Class<?>> getDatabaseInitializerBeanTypes() {
        return types.get();
      }
    };
  }

  private static DependsOnDatabaseInitializationDetector dependentDetector(Supplier<Set<Class<?>>> types) {
    return new AbstractBeansOfTypeDependsOnDatabaseInitializationDetector() {
      @Override
      protected Set<Class<?>> getDependsOnDatabaseInitializationBeanTypes() {
        return types.get();
      }
    };
  }

}
