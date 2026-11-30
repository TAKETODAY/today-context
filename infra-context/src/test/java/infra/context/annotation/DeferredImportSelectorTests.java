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

import org.junit.jupiter.api.Test;

import infra.context.annotation.DeferredImportSelector.Group;
import infra.core.type.AnnotationMetadata;

import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Tests for {@link DeferredImportSelector}.
 *
 * @author Stephane Nicoll
 */
public class DeferredImportSelectorTests {

  @Test
  void importsConfigurationWithoutAnExplicitGroup() {
    try (var context = new AnnotationConfigApplicationContext(UngroupedConfiguration.class)) {
      assertThat(context.getBean(ImportedConfiguration.class)).isNotNull();
    }
  }

  @Test
  void entryDescribesTheImportedClass() {
    var metadata = AnnotationMetadata.introspect(UngroupedConfiguration.class);
    assertThat(new Group.Entry(metadata, ImportedConfiguration.class.getName()))
            .hasToString(ImportedConfiguration.class.getName());
  }

  @Configuration(proxyBeanMethods = false)
  @Import(UngroupedSelector.class)
  static class UngroupedConfiguration { }

  static class UngroupedSelector implements DeferredImportSelector {

    @Override
    public String[] selectImports(AnnotationMetadata importingClassMetadata) {
      return new String[] { ImportedConfiguration.class.getName() };
    }
  }

  @Configuration(proxyBeanMethods = false)
  static class ImportedConfiguration { }

  @Test
  public void entryEqualsSameInstance() {
    AnnotationMetadata metadata = mock(AnnotationMetadata.class);
    Group.Entry entry = new Group.Entry(metadata, "com.example.Test");
    assertThat(entry).isEqualTo(entry);
  }

  @Test
  public void entryEqualsSameMetadataAndClassName() {
    AnnotationMetadata metadata = mock(AnnotationMetadata.class);
    assertThat(new Group.Entry(metadata, "com.example.Test")).isEqualTo(new Group.Entry(metadata, "com.example.Test"));
  }

  @Test
  public void entryEqualDifferentMetadataAndSameClassName() {
    assertThat(new Group.Entry(mock(AnnotationMetadata.class), "com.example.Test")).isNotEqualTo(new Group.Entry(mock(AnnotationMetadata.class), "com.example.Test"));
  }

  @Test
  public void entryEqualSameMetadataAnDifferentClassName() {
    AnnotationMetadata metadata = mock(AnnotationMetadata.class);
    assertThat(new Group.Entry(metadata, "com.example.AnotherTest")).isNotEqualTo(new Group.Entry(metadata, "com.example.Test"));
  }
}
