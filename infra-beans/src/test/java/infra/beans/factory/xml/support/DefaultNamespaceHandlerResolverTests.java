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

package infra.beans.factory.xml.support;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Enumeration;

import infra.beans.FatalBeanException;
import infra.beans.factory.xml.DefaultNamespaceHandlerResolver;
import infra.beans.factory.xml.NamespaceHandler;
import infra.beans.factory.xml.UtilNamespaceHandler;

import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.AssertionsForClassTypes.assertThat;
import static org.mockito.Answers.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Unit and integration tests for the {@link DefaultNamespaceHandlerResolver} class.
 *
 * @author Rob Harrop
 * @author Rick Evans
 */
public class DefaultNamespaceHandlerResolverTests {

  @Test
  void reportsInvalidMappingClassesAndReturnsNullForUnmappedNamespaces(@TempDir Path directory) throws IOException {
    Files.writeString(directory.resolve("handlers.properties"), """
            missing=example.UnavailableHandler
            wrong=java.lang.String
            broken=example.BrokenHandler
            """);
    var linkageFailure = new NoClassDefFoundError("example/MissingDependency");
    try (var loader = new URLClassLoader(new URL[] { directory.toUri().toURL() }, getClass().getClassLoader()) {
      @Override
      protected Class<?> findClass(String name) throws ClassNotFoundException {
        if (name.equals("example.BrokenHandler")) {
          throw linkageFailure;
        }
        return super.findClass(name);
      }
    }) {
      var resolver = new DefaultNamespaceHandlerResolver(loader, "handlers.properties");

      assertThat(resolver.resolve("unmapped")).isNull();
      assertThat(resolver.toString()).contains("missing=example.UnavailableHandler");
      assertThatExceptionOfType(FatalBeanException.class).isThrownBy(() -> resolver.resolve("missing"))
              .withMessageContaining("Could not find NamespaceHandler class").withCauseInstanceOf(ClassNotFoundException.class);
      assertThatExceptionOfType(FatalBeanException.class).isThrownBy(() -> resolver.resolve("wrong"))
              .withMessageContaining("does not implement");
      assertThatExceptionOfType(FatalBeanException.class).isThrownBy(() -> resolver.resolve("broken"))
              .withMessageContaining("Unresolvable class definition").withCause(linkageFailure);
    }
  }

  @Test
  void preservesMappingResourceLookupFailures() {
    var failure = new IOException("Cannot enumerate handler resources");
    var loader = new ClassLoader(getClass().getClassLoader()) {
      @Override
      public Enumeration<URL> getResources(String name) throws IOException {
        throw failure;
      }
    };
    var resolver = new DefaultNamespaceHandlerResolver(loader, "handlers.properties");

    assertThatIllegalStateException().isThrownBy(() -> resolver.resolve("sample"))
            .withMessageContaining("handlers.properties").withCause(failure);
  }

  @Test
  void namespaceHandlerInitializationIsNoOpByDefault() {
    var handler = mock(NamespaceHandler.class, CALLS_REAL_METHODS);
    handler.init();
    verify(handler).init();
    verifyNoMoreInteractions(handler);
  }

  @Test
  public void testResolvedMappedHandler() {
    DefaultNamespaceHandlerResolver resolver = new DefaultNamespaceHandlerResolver(getClass().getClassLoader());
    NamespaceHandler handler = resolver.resolve("http://www.springframework.org/schema/util");
    assertThat(handler).as("Handler should not be null.").isNotNull();
    assertThat(handler.getClass()).as("Incorrect handler loaded").isEqualTo(UtilNamespaceHandler.class);
  }

  @Test
  public void testResolvedMappedHandlerWithNoArgCtor() {
    DefaultNamespaceHandlerResolver resolver = new DefaultNamespaceHandlerResolver();
    NamespaceHandler handler = resolver.resolve("http://www.springframework.org/schema/util");
    assertThat(handler).as("Handler should not be null.").isNotNull();
    assertThat(handler.getClass()).as("Incorrect handler loaded").isEqualTo(UtilNamespaceHandler.class);
  }

  @Test
  public void testNonExistentHandlerClass() {
    String mappingPath = "infra/beans/factory/xml/support/nonExistent.properties";
    new DefaultNamespaceHandlerResolver(getClass().getClassLoader(), mappingPath);
  }

  @Test
  public void testCtorWithNullClassLoaderArgument() {
    // simply must not bail...
    new DefaultNamespaceHandlerResolver(null);
  }

  @Test
  public void testCtorWithNullClassLoaderArgumentAndNullMappingLocationArgument() {
    assertThatIllegalArgumentException().isThrownBy(() ->
            new DefaultNamespaceHandlerResolver(null, null));
  }

  @Test
  public void testCtorWithNonExistentMappingLocationArgument() {
    // simply must not bail; we don't want non-existent resources to result in an Exception
    new DefaultNamespaceHandlerResolver(null, "738trbc bobabloobop871");
  }

}
