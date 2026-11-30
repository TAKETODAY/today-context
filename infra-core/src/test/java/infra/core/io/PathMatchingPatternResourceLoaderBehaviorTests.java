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

package infra.core.io;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URI;
import java.net.URL;
import java.net.URLClassLoader;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import infra.util.AntPathMatcher;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIOException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class PathMatchingPatternResourceLoaderBehaviorTests {

  @Test
  void passesAnExplicitCacheSettingToUrlResourcesFromTheRootLoader() {
    var resource = mock(UrlResource.class);
    var rootLoader = new DefaultResourceLoader();
    rootLoader.addProtocolResolver((location, resourceLoader) -> location.equals("fixture:/sample.txt") ? resource : null);
    var loader = new PathMatchingPatternResourceLoader(rootLoader);

    assertThat(loader.getResource("fixture:/sample.txt")).isSameAs(resource);
    verifyNoInteractions(resource);

    loader.setUseCaches(false);
    assertThat(loader.getResource("fixture:/sample.txt")).isSameAs(resource);
    verify(resource).setUseCaches(false);
  }

  @Test
  void usesTheConfiguredMatcherForFileNames(@TempDir Path directory) throws Exception {
    Files.writeString(directory.resolve("README.TXT"), "sample");
    var rootLoader = new DefaultResourceLoader();
    var loader = new PathMatchingPatternResourceLoader(rootLoader);
    var matcher = new AntPathMatcher();
    matcher.setCaseSensitive(false);
    loader.setPathMatcher(matcher);

    assertThat(loader.getRootLoader()).isSameAs(rootLoader);
    assertThat(loader.getResources(directory.toUri() + "*.txt"))
            .extracting(Resource::getName).containsExactly("README.TXT");
  }

  @Test
  void fallsBackToTheLocalFileWhenTheResourceUriHasNoFileSystem(@TempDir Path directory) throws Exception {
    Files.writeString(directory.resolve("sample.txt"), "sample");
    var root = new FileSystemResource(directory) {
      @Override
      public URI getURI() {
        return URI.create("unregistered-scheme:/resources/");
      }
    };
    var rootLoader = new DefaultResourceLoader();
    rootLoader.addProtocolResolver((location, resourceLoader) -> location.equals("fixture:/") ? root : null);
    var loader = new PathMatchingPatternResourceLoader(rootLoader);

    assertThat(loader.getResources("fixture:/*.txt"))
            .extracting(Resource::getName).containsExactly("sample.txt");
  }

  @Test
  void skipsAnInvalidArchiveAndAMissingDirectory(@TempDir Path directory) throws Exception {
    Path invalidJar = Files.writeString(directory.resolve("invalid.jar"), "not an archive");
    var loader = new PathMatchingPatternResourceLoader();

    assertThat(loader.getResources("jar:" + invalidJar.toUri() + "!/*.txt")).isEmpty();
    assertThat(loader.getResources(directory.toUri() + "missing/*.txt")).isEmpty();
  }

  @Test
  void scansTheSameClasspathResourceOnlyOnce(@TempDir Path directory) throws Exception {
    Path file = Files.writeString(directory.resolve("coverage-sample.txt"), "sample");
    URL url = file.toUri().toURL();
    ClassLoader classLoader = new ClassLoader(null) {
      @Override
      public Enumeration<URL> getResources(String name) {
        return Collections.enumeration(name.equals("coverage-sample.txt") ? List.of(url, url) : List.of());
      }
    };
    var loader = new PathMatchingPatternResourceLoader(classLoader);
    var resources = new ArrayList<Resource>();

    loader.scan("classpath*:/coverage-sample.txt", resources::add);

    assertThat(resources).containsExactly(new FileSystemResource(file));
  }

  @Test
  void keepsSiblingAndNestedMatchesCorrectWhenReusingOrClearingCachedRoots(@TempDir Path directory) throws Exception {
    Path one = Files.createDirectories(directory.resolve("coverage-root/one"));
    Path two = Files.createDirectories(directory.resolve("coverage-root/two"));
    Path nested = Files.createDirectories(two.resolve("nested"));
    Files.writeString(one.resolve("first.txt"), "first");
    Files.writeString(two.resolve("second.txt"), "second");
    Files.writeString(nested.resolve("third.txt"), "third");
    Files.writeString(two.resolve("ignored.csv"), "ignored");

    try (var classLoader = new URLClassLoader(new URL[] { directory.toUri().toURL() }, null)) {
      var loader = new PathMatchingPatternResourceLoader(classLoader);

      assertThat(loader.getResources("classpath*:coverage-root/one/*.txt"))
              .extracting(Resource::getName).containsExactly("first.txt");
      assertThat(loader.getResources("classpath*:coverage-root/two/*.txt"))
              .extracting(Resource::getName).containsExactly("second.txt");
      assertThat(loader.getResources("classpath*:coverage-root/two/nested/*.txt"))
              .extracting(Resource::getName).containsExactly("third.txt");
      loader.clearCache();
      assertThat(loader.getResources("classpath*:coverage-root/two/**/*.txt"))
              .extracting(Resource::getName).containsExactlyInAnyOrder("second.txt", "third.txt");
    }
  }

  @Test
  void findsSiblingResourcesWhenTheCommonRootSpansMoreClasspathLocations(@TempDir Path directory) throws Exception {
    Path firstRoot = Files.createDirectories(directory.resolve("first"));
    Path secondRoot = Files.createDirectories(directory.resolve("second"));
    Path one = Files.createDirectories(firstRoot.resolve("assets/one"));
    Path twoInFirst = Files.createDirectories(firstRoot.resolve("assets/two"));
    Path twoInSecond = Files.createDirectories(secondRoot.resolve("assets/two"));
    Files.writeString(one.resolve("one.txt"), "first");
    Files.writeString(twoInFirst.resolve("two.txt"), "first");
    Files.writeString(twoInSecond.resolve("three.txt"), "second");

    try (var classLoader = new URLClassLoader(new URL[] { firstRoot.toUri().toURL(), secondRoot.toUri().toURL() }, null)) {
      var loader = new PathMatchingPatternResourceLoader(classLoader);

      assertThat(loader.getResources("classpath*:assets/one/*.txt"))
              .extracting(Resource::getName).containsExactly("one.txt");
      assertThat(loader.getResources("classpath*:assets/two/*.txt"))
              .extracting(Resource::getName).containsExactlyInAnyOrder("two.txt", "three.txt");
      assertThat(loader.getResources("classpath*:assets/**/*.txt"))
              .extracting(Resource::getName).containsExactlyInAnyOrder("one.txt", "two.txt", "three.txt");
    }
  }

  @Test
  void skipsRootsThatCannotProvideAUri(@TempDir Path directory) throws Exception {
    var unresolvableUri = new FileSystemResource(directory) {
      @Override
      public URI getURI() throws IOException {
        throw new IOException("URI unavailable");
      }
    };
    var rootLoader = new DefaultResourceLoader();
    rootLoader.addProtocolResolver((location, resourceLoader) -> location.equals("fixture:/") ? unresolvableUri : null);
    var loader = new PathMatchingPatternResourceLoader(rootLoader);

    assertThat(loader.getResources("fixture:/*.txt")).isEmpty();
  }

  @Test
  void findsRootEntriesInAnIsolatedJarWithoutDirectoryEntries(@TempDir Path directory) throws Exception {
    Path jar = directory.resolve("resources.jar");
    try (var contents = new JarOutputStream(Files.newOutputStream(jar))) {
      contents.putNextEntry(new JarEntry("coverage-root.txt"));
      contents.closeEntry();
      contents.putNextEntry(new JarEntry("coverage-root.csv"));
      contents.closeEntry();
    }

    try (var classLoader = new URLClassLoader(new URL[] { jar.toUri().toURL() }, null)) {
      var loader = new PathMatchingPatternResourceLoader(classLoader);
      loader.setUseCaches(false);

      assertThat(loader.getResources("classpath*:coverage-root*.txt"))
              .extracting(Resource::getName).containsExactly("coverage-root.txt");
      assertThat(loader.getResources("classpath*:coverage-root*.missing")).isEmpty();
    }
  }

  @Test
  void reusesJarEntriesForDifferentPatternsUnderTheSameRoot(@TempDir Path directory) throws Exception {
    Path jar = directory.resolve("resources.jar");
    try (var contents = new JarOutputStream(Files.newOutputStream(jar))) {
      for (String name : List.of("assets/", "assets/one.txt", "assets/two.csv", "other/three.txt")) {
        contents.putNextEntry(new JarEntry(name));
        contents.closeEntry();
      }
    }
    var loader = new PathMatchingPatternResourceLoader();
    var root = "jar:" + jar.toUri().toURL().toExternalForm() + "!/assets/";

    assertThat(loader.getResources(root + "*.txt")).extracting(Resource::getName).containsExactly("one.txt");
    assertThat(loader.getResources(root + "*.csv")).extracting(Resource::getName).containsExactly("two.csv");
    assertThat(loader.getResources(root + "missing/*.txt")).isEmpty();
    loader.clearCache();
    assertThat(loader.getResources(root + "*.txt")).extracting(Resource::getName).containsExactly("one.txt");
  }

  @Test
  @SuppressWarnings("deprecation")  // URL constructor for custom protocol handlers
  void findsArchiveEntriesWithoutAJarUrlConnection(@TempDir Path directory) throws Exception {
    Path archive = directory.resolve("fixture archive.zip");
    try (var contents = new JarOutputStream(Files.newOutputStream(archive))) {
      for (String name : List.of("assets/one.txt", "assets/two.csv", "other/three.txt")) {
        contents.putNextEntry(new JarEntry(name));
        contents.closeEntry();
      }
    }
    URL root = new URL(null, "zip:" + archive.toUri() + "!/assets", new URLStreamHandler() {
      @Override
      protected URLConnection openConnection(URL url) {
        return mock(URLConnection.class);
      }
    });
    var resource = mock(Resource.class);
    var entry = new ByteArrayResource(new byte[] { 1 });
    given(resource.getURL()).willReturn(root);
    given(resource.createRelative("one.txt")).willReturn(entry);
    var rootLoader = new DefaultResourceLoader();
    rootLoader.addProtocolResolver((location, resourceLoader) -> location.equals("fixture:/") ? resource : null);

    assertThat(new PathMatchingPatternResourceLoader(rootLoader).getResources("fixture:/*.txt")).containsExactly(entry);
  }

  @Test
  void propagatesTheOriginalConsumerFailureWhileScanningLocalFiles(@TempDir Path directory) throws Exception {
    Files.writeString(directory.resolve("sample.txt"), "sample");
    var loader = new PathMatchingPatternResourceLoader();
    var failure = new IOException("cannot accept resource");

    assertThatIOException().isThrownBy(() -> loader.scan(directory.toUri() + "*.txt", resource -> {
      throw failure;
    })).isSameAs(failure);
  }

}
