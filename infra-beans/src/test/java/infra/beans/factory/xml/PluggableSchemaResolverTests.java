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

package infra.beans.factory.xml;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.ArgumentCaptor;
import org.xml.sax.EntityResolver;

import java.io.IOException;
import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.atLeastOnce;
import static org.mockito.Mockito.mock;

class PluggableSchemaResolverTests {

  @Test
  void resolvesHttpsUsingAnHttpMappingAndFallsBackForUnknownOrMissingSchemas(@TempDir Path resources) throws Exception {
    Files.writeString(resources.resolve("test.schemas"), """
            http\\://example.invalid/present.xsd=present.xsd
            http\\://example.invalid/missing.xsd=missing.xsd
            """);
    Files.writeString(resources.resolve("present.xsd"), "<schema/>");
    try (var loader = new URLClassLoader(new URL[] { resources.toUri().toURL() }, null)) {
      var resolver = new PluggableSchemaResolver(loader, "test.schemas");
      String httpsId = "https://example.invalid/present.xsd";

      var source = resolver.resolveEntity("example", httpsId);
      assertThat(source).isNotNull();
      assertThat(source.getSystemId()).isEqualTo(httpsId);
      assertThat(source.getPublicId()).isEqualTo("example");
      try (InputStream stream = source.getByteStream()) {
        assertThat(new String(stream.readAllBytes(), StandardCharsets.UTF_8)).isEqualTo("<schema/>");
      }
      assertThat(resolver.resolveEntity(null, null)).isNull();
      assertThat(resolver.resolveEntity(null, "https://example.invalid/missing.xsd")).isNull();
      assertThat(resolver.resolveEntity(null, "http://example.invalid/unknown.xsd")).isNull();
      assertThat(resolver.toString()).contains("http://example.invalid/present.xsd=present.xsd");
    }
  }

  @Test
  void requiresAMappingLocationAndPreservesMappingLoadFailures() {
    assertThatIllegalArgumentException().isThrownBy(() -> new PluggableSchemaResolver(null, " "))
            .withMessageContaining("schemaMappingsLocation");
    IOException failure = new IOException("mapping read failed");
    ClassLoader loader = new ClassLoader() {
      @Override
      public Enumeration<URL> getResources(String name) throws IOException {
        throw failure;
      }
    };
    var resolver = new PluggableSchemaResolver(loader, "test.schemas");

    assertThatIllegalStateException().isThrownBy(() -> resolver.resolveEntity(null, "http://example.invalid/schema.xsd"))
            .withMessageContaining("Unable to load schema mappings from location [test.schemas]").withCause(failure);
  }

  @Test
  void logsLoadedMappingsAndMissingSchemaResources(@TempDir Path resources) throws Exception {
    Files.writeString(resources.resolve("test.schemas"), "http\\://example.invalid/missing.xsd=missing.xsd");
    String resolverName = PluggableSchemaResolver.class.getName();
    Logger logger = Logger.getLogger(resolverName);
    Level previous = logger.getLevel();
    Handler log = mock(Handler.class);
    URL resolverLocation = PluggableSchemaResolver.class.getProtectionDomain().getCodeSource().getLocation();
    logger.addHandler(log);
    logger.setLevel(Level.FINEST);
    // Give the resolver a fresh static logger without changing the rest of the suite.
    try (var resourcesLoader = new URLClassLoader(new URL[] { resources.toUri().toURL() }, null);
            var resolverLoader = new URLClassLoader(new URL[] { resolverLocation }, getClass().getClassLoader()) {
              @Override
              protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
                if (name.equals(resolverName)) {
                  Class<?> loaded = findLoadedClass(name);
                  return loaded != null ? loaded : findClass(name);
                }
                return super.loadClass(name, resolve);
              }
            }) {
      EntityResolver resolver = (EntityResolver) resolverLoader.loadClass(resolverName)
              .getConstructor(ClassLoader.class, String.class).newInstance(resourcesLoader, "test.schemas");

      assertThat(resolver.resolveEntity(null, "http://example.invalid/missing.xsd")).isNull();

      var records = ArgumentCaptor.forClass(LogRecord.class);
      then(log).should(atLeastOnce()).publish(records.capture());
      assertThat(records.getAllValues()).extracting(LogRecord::getMessage)
              .anyMatch(message -> message.contains("Loading schema mappings from [test.schemas]"))
              .anyMatch(message -> message.contains("Could not find XML schema [http://example.invalid/missing.xsd]"));
    }
    finally {
      logger.setLevel(previous);
      logger.removeHandler(log);
    }
  }

}
