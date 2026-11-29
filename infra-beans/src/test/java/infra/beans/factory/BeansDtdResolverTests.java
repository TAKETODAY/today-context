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

package infra.beans.factory;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.xml.sax.EntityResolver;
import org.xml.sax.InputSource;

import java.io.InputStream;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.logging.Handler;
import java.util.logging.Level;
import java.util.logging.LogRecord;
import java.util.logging.Logger;

import infra.beans.factory.xml.BeansDtdResolver;

import static org.assertj.core.api.Assertions.assertThat;

class BeansDtdResolverTests {

  private final BeansDtdResolver resolver = new BeansDtdResolver();

  @ParameterizedTest
  @ValueSource(strings = { "spring-beans.dtd", "https://example.invalid/dtd/spring-beans-2.0.dtd" })
  void resolvesBundledBeansDtdAndPreservesIdentifiers(String systemId) throws Exception {
    String publicId = "-//Spring//DTD BEAN 2.0//EN";
    InputSource source = resolver.resolveEntity(publicId, systemId);

    assertThat(source).isNotNull();
    assertThat(source.getPublicId()).isEqualTo(publicId);
    assertThat(source.getSystemId()).isEqualTo(systemId);
    try (InputStream stream = source.getByteStream()) {
      assertThat(new String(stream.readAllBytes(), StandardCharsets.US_ASCII)).contains("<!ELEMENT beans (");
    }
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = { "spring-beans.xsd", "https://example.invalid/spring-beans/other.dtd" })
  void leavesUnrecognizedIdentifiersForTheParser(@Nullable String systemId) throws Exception {
    assertThat(resolver.resolveEntity(null, systemId)).isNull();
  }

  @Test
  void fallsBackWhenSubclassHasNoPackageRelativeDtd() throws Exception {
    BeansDtdResolver resolverWithoutDtd = new BeansDtdResolver() { };

    assertThat(resolverWithoutDtd.resolveEntity(null, "spring-beans.dtd")).isNull();
  }

  @Test
  void tracesBundledDtdResolutionWhenTraceWasEnabledAtInitialization() throws Exception {
    String className = BeansDtdResolver.class.getName();
    Logger logger = Logger.getLogger(className);
    Level previous = logger.getLevel();
    var messages = new ArrayList<String>();
    var handler = new Handler() {
      @Override
      public void publish(LogRecord record) {
        messages.add(record.getMessage());
      }

      @Override
      public void flush() {
      }

      @Override
      public void close() {
      }
    };
    logger.addHandler(handler);
    logger.setLevel(Level.FINEST);
    // Reload only the resolver so its static logger observes the configured level.
    URL location = BeansDtdResolver.class.getProtectionDomain().getCodeSource().getLocation();
    try (var loader = new URLClassLoader(new URL[] { location }, getClass().getClassLoader()) {
      @Override
      protected Class<?> loadClass(String name, boolean resolve) throws ClassNotFoundException {
        if (name.equals(className)) {
          Class<?> loaded = findLoadedClass(name);
          return loaded != null ? loaded : findClass(name);
        }
        return super.loadClass(name, resolve);
      }
    }) {
      EntityResolver traced = (EntityResolver) loader.loadClass(className).getConstructor().newInstance();
      InputSource source = traced.resolveEntity(null, "spring-beans.dtd");
      assertThat(source).isNotNull();
      try (InputStream stream = source.getByteStream()) {
        assertThat(stream.read()).isNotNegative();
      }
      assertThat(messages).anyMatch(message -> message.contains("Trying to resolve XML entity"))
              .anyMatch(message -> message.contains("Found beans DTD [spring-beans.dtd]"));
    }
    finally {
      logger.setLevel(previous);
      logger.removeHandler(handler);
    }
  }

  @Test
  void describesWhichDtdItResolves() {
    assertThat(resolver).hasToString("EntityResolver for spring-beans DTD");
  }

}
