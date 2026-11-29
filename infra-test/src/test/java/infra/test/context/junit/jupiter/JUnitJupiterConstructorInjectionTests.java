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

package infra.test.context.junit.jupiter;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInfo;

import infra.beans.factory.annotation.Autowired;
import infra.beans.factory.annotation.Value;
import infra.context.ApplicationContext;
import infra.test.context.TestPropertySource;
import infra.test.context.junit.jupiter.comics.Dog;
import infra.test.context.junit.jupiter.comics.Person;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests which demonstrate support for autowiring individual
 * parameters in test class constructors using {@link Autowired @Autowired}
 * and {@link Value @Value} with the TestContext Framework and JUnit Jupiter.
 *
 * @author Sam Brannen
 * @see InfraExtension
 * @see ApplicationJUnitJupiterAutowiredConstructorInjectionTests
 * @since 1.0
 */
@JUnitConfig(TestConfig.class)
@TestPropertySource(properties = "enigma = 42")
class JUnitJupiterConstructorInjectionTests {

  final ApplicationContext applicationContext;
  final Person dilbert;
  final Dog dog;
  final Integer enigma;
  final TestInfo testInfo;

  JUnitJupiterConstructorInjectionTests(ApplicationContext applicationContext, @Autowired Person dilbert,
          @Autowired Dog dog, @Value("${enigma}") Integer enigma, TestInfo testInfo) {

    this.applicationContext = applicationContext;
    this.dilbert = dilbert;
    this.dog = dog;
    this.enigma = enigma;
    this.testInfo = testInfo;
  }

  @Test
  void applicationContextInjected() {
    assertThat(applicationContext).as("ApplicationContext should have been injected by Infra").isNotNull();
    assertThat(applicationContext.getBean("dilbert", Person.class)).isEqualTo(this.dilbert);
  }

  @Test
  void beansInjected() {
    assertThat(this.dilbert).as("Dilbert should have been @Autowired by Infra").isNotNull();
    assertThat(this.dilbert.getName()).as("Person's name").isEqualTo("Dilbert");

    assertThat(this.dog).as("Dogbert should have been @Autowired by Infra").isNotNull();
    assertThat(this.dog.getName()).as("Dog's name").isEqualTo("Dogbert");
  }

  @Test
  void propertyPlaceholderInjected() {
    assertThat(this.enigma).as("Enigma should have been injected via @Value by Infra").isNotNull();
    assertThat(this.enigma).as("enigma").isEqualTo(42);
  }

  @Test
  void testInfoInjected() {
    assertThat(this.testInfo).as("TestInfo should have been injected by JUnit").isNotNull();
  }

}
