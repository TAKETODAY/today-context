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

package infra.core.test.tools;

import org.junit.jupiter.api.Test;

import java.io.InputStream;
import java.net.URL;
import java.net.URLConnection;
import java.nio.charset.StandardCharsets;
import java.util.Enumeration;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class DynamicClassLoaderTests {

  @Test
  void exposesSuppliedClassBytesAndDefinesTheClassWithAnOrdinaryParent() throws Exception {
    String className = Fixture.class.getName();
    String resource = className.replace('.', '/') + ".class";
    byte[] bytes = fixtureBytes(resource);
    DynamicClassLoader loader = new DynamicClassLoader(ClassLoader.getPlatformClassLoader(),
            ClassFiles.of(ClassFile.of(className, bytes)), ResourceFiles.none(), Map.of(), Map.of());

    assertThat(loader.loadClass(className).getClassLoader()).isSameAs(loader);
    try (InputStream content = loader.getResourceAsStream(resource)) {
      assertThat(content.readAllBytes()).containsExactly(bytes);
    }
    assertThatExceptionOfType(ClassNotFoundException.class).isThrownBy(() -> loader.loadClass("example.Missing"));
  }

  @Test
  void registersGeneratedAndSuppliedClassesWithTheForkedParent() throws Exception {
    String generated = Fixture.class.getName();
    String supplied = OtherFixture.class.getName();
    ClassLoader parent = new CompileWithForkedClassLoaderClassLoader(getClass().getClassLoader());
    DynamicClassLoader loader = new DynamicClassLoader(parent,
            ClassFiles.of(ClassFile.of(supplied, fixtureBytes(supplied.replace('.', '/') + ".class"))),
            ResourceFiles.none(), Map.of(generated,
                    new DynamicClassFileObject(generated, fixtureBytes(generated.replace('.', '/') + ".class"))),
            Map.of());

    assertThat(loader.loadClass(generated)).isSameAs(parent.loadClass(generated));
    assertThat(loader.loadClass(generated).getClassLoader()).isSameAs(parent);
    assertThat(loader.loadClass(supplied).getClassLoader()).isSameAs(parent);
  }

  @Test
  void enumeratesGeneratedResourcesBeforeFallingBackToSuppliedResources() throws Exception {
    String path = "example/message.txt";
    DynamicClassLoader loader = new DynamicClassLoader(ClassLoader.getPlatformClassLoader(), ClassFiles.none(),
            ResourceFiles.of(ResourceFile.of(path, "supplied"), ResourceFile.of("example/fallback.txt", "fallback")),
            Map.of(), Map.of(path, new DynamicResourceFileObject(path, "generated")));

    Enumeration<URL> resources = loader.getResources(path);
    assertThat(resources.hasMoreElements()).isTrue();
    URLConnection connection = resources.nextElement().openConnection();
    connection.connect();
    try (InputStream content = connection.getInputStream()) {
      assertThat(new String(content.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("generated");
    }
    assertThat(resources.hasMoreElements()).isFalse();
    try (InputStream fallback = loader.getResourceAsStream("example/fallback.txt")) {
      assertThat(new String(fallback.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("fallback");
    }
    assertThat(loader.getResources("example/missing.txt").hasMoreElements()).isFalse();
  }

  private byte[] fixtureBytes(String resource) throws Exception {
    try (InputStream content = getClass().getClassLoader().getResourceAsStream(resource)) {
      return content.readAllBytes();
    }
  }

  static class Fixture {
  }

  static class OtherFixture {
  }

}
