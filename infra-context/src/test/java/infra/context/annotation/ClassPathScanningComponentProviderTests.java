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

package infra.context.annotation;

import org.junit.jupiter.api.Test;

import java.io.FileNotFoundException;

import infra.beans.factory.BeanDefinitionStoreException;
import infra.core.io.ClassPathResource;
import infra.core.io.PathMatchingPatternResourceLoader;
import infra.core.io.PatternResourceLoader;
import infra.core.io.ResourceConsumer;
import infra.core.type.classreading.ClassFormatException;
import infra.core.type.classreading.MetadataReader;
import infra.core.type.classreading.MetadataReaderFactory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class ClassPathScanningComponentProviderTests {

  private final ClassPathScanningComponentProvider scanner = new ClassPathScanningComponentProvider();

  @Test
  void createsAndClearsTheDefaultMetadataCache() throws Exception {
    var resource = new ClassPathResource(getClass().getSimpleName() + ".class", getClass());

    assertThat(scanner.getResourceLoader()).isInstanceOf(PathMatchingPatternResourceLoader.class)
            .isSameAs(scanner.getResourceLoader());
    MetadataReaderFactory factory = scanner.getMetadataReaderFactory();
    MetadataReader before = factory.getMetadataReader(resource);
    assertThat(factory.getMetadataReader(resource)).isSameAs(before);

    scanner.clearCache();

    assertThat(factory.getMetadataReader(resource)).isNotSameAs(before);
  }

  @Test
  void appliesTheResourcePatternAndSkipsGeneratedAndMissingClasses() throws Exception {
    var loader = mock(PatternResourceLoader.class);
    var factory = mock(MetadataReaderFactory.class);
    var consumer = mock(MetadataReaderConsumer.class);
    var generated = new ClassPathResource("Service$$Enhancer.class");
    var missing = new ClassPathResource("Missing.class");
    var service = new ClassPathResource("Service.class");
    var metadata = mock(MetadataReader.class);
    given(factory.getMetadataReader(missing)).willThrow(new FileNotFoundException("class was removed"));
    given(factory.getMetadataReader(service)).willReturn(metadata);
    willAnswer(invocation -> {
      ResourceConsumer action = invocation.getArgument(1);
      action.accept(generated);
      action.accept(missing);
      action.accept(service);
      return null;
    }).given(loader).scan(eq("classpath:example/service/*Service.class"), any(ResourceConsumer.class));
    scanner.setResourceLoader(loader);
    scanner.setMetadataReaderFactory(factory);
    scanner.setResourcePrefix("classpath:");
    scanner.setResourcePattern("*Service.class");

    assertThat(scanner.getResourcePrefix()).isEqualTo("classpath:");
    scanner.scan("example.service", consumer);

    then(consumer).should().accept(metadata, factory);
    then(consumer).shouldHaveNoMoreInteractions();
    then(factory).should().getMetadataReader(missing);
    then(factory).should().getMetadataReader(service);
    then(factory).shouldHaveNoMoreInteractions();
  }

  @Test
  void reportsIncompatibleClassFormatsWithTheResourceAndCause() throws Exception {
    var loader = mock(PatternResourceLoader.class);
    var factory = mock(MetadataReaderFactory.class);
    var consumer = mock(MetadataReaderConsumer.class);
    var resource = new ClassPathResource("example/Service.class");
    var failure = new ClassFormatException("unsupported class version");
    given(factory.getMetadataReader(resource)).willThrow(failure);
    willAnswer(invocation -> {
      ResourceConsumer action = invocation.getArgument(1);
      action.accept(resource);
      return null;
    }).given(loader).scan(eq("classpath*:example/**/*.class"), any(ResourceConsumer.class));
    scanner.setResourceLoader(loader);
    scanner.setMetadataReaderFactory(factory);

    assertThatExceptionOfType(BeanDefinitionStoreException.class).isThrownBy(() -> scanner.scan("example", consumer))
            .withMessageContaining(resource.toString()).withCause(failure);
    verifyNoInteractions(consumer);
  }

}
