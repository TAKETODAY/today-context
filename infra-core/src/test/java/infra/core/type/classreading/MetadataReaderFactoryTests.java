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

package infra.core.type.classreading;

import org.junit.jupiter.api.Test;

import java.io.IOException;

import infra.core.io.DefaultResourceLoader;

import static org.assertj.core.api.Assertions.assertThat;

class MetadataReaderFactoryTests {

  @Test
  void defaultFactoryReadsClassMetadata() throws IOException {
    assertReadsTestClass(MetadataReaderFactory.create());
  }

  @Test
  void factoryUsesSuppliedResourceLoader() throws IOException {
    var loader = new DefaultResourceLoader(getClass().getClassLoader());
    var factory = MetadataReaderFactory.create(loader);

    assertThat(factory.getResourceLoader()).isSameAs(loader);
    assertReadsTestClass(factory);
  }

  @Test
  void factoryUsesSuppliedClassLoader() throws IOException {
    var loader = new ClassLoader(getClass().getClassLoader()) { };
    var factory = MetadataReaderFactory.create(loader);

    assertThat(factory.getResourceLoader().getClassLoader()).isSameAs(loader);
    assertReadsTestClass(factory);
  }

  private static void assertReadsTestClass(MetadataReaderFactory factory) throws IOException {
    String className = MetadataReaderFactoryTests.class.getName();
    assertThat(factory.getMetadataReader(className).getClassMetadata().getClassName()).isEqualTo(className);
  }

}
