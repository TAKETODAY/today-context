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

package infra.util;

import org.junit.jupiter.api.Test;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.JarURLConnection;
import java.net.MalformedURLException;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLConnection;
import java.net.URLStreamHandler;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;

import infra.core.io.ClassPathResource;
import infra.core.io.FileSystemResource;
import infra.core.io.Resource;
import infra.core.io.UrlResource;
import infra.test.classpath.resources.ResourcePath;
import infra.test.classpath.resources.WithResource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.fail;

/**
 * @author TODAY <br>
 * 2019-05-15 14:04
 */
class ResourceUtilsTests {

  @Test
  @WithResource(name = "info.properties", content = "name=test")
  public void testGetResource() throws IOException {

    Resource resource = ResourceUtils.getResource("classpath:META-INF/maven/org.slf4j/slf4j-api/pom.properties");
    Resource createRelative = resource.createRelative("pom.xml");
    assertThat(createRelative.exists()).isTrue();
    assertThat(resource.exists()).isTrue();

    final String userDir = System.getProperty("user.dir");

    resource = ResourceUtils.getResource("file://" + userDir + "/src/main/resources/META-INF/ignore/jar-prefix");
    assertThat(resource.exists()).isFalse();

    // location is empty
    final Resource classpath = ResourceUtils.getResource("");
    assertThat(classpath.createRelative("info.properties").exists()).isTrue();
    // start with '/'
    assertThat(ResourceUtils.getResource("info.properties").exists()).isTrue();
    assertThat(ResourceUtils.getResource("classpath:info.properties").exists()).isTrue();
    try {
      ResourceUtils.getResource("today://info");
    }
    catch (InvalidPathException e) {
      System.err.println(e);
    }
    ResourceUtils.getResource("info.properties");

  }

  //
  // ----------------------------------------

  @Test
  public void isJarURL() throws Exception {
    assertThat(ResourceUtils.isJarURL(new URL("jar:file:myjar.jar!/mypath"))).isTrue();
    assertThat(ResourceUtils.isJarURL(new URL(null, "zip:file:myjar.jar!/mypath", new DummyURLStreamHandler()))).isTrue();
    assertThat(ResourceUtils.isJarURL(new URL(null, "wsjar:file:myjar.jar!/mypath", new DummyURLStreamHandler()))).isTrue();
    assertThat(ResourceUtils.isJarURL(new URL(null, "jar:war:file:mywar.war*/myjar.jar!/mypath", new DummyURLStreamHandler())))
            .isTrue();
    assertThat(ResourceUtils.isJarURL(new URL("file:myjar.jar"))).isFalse();
    assertThat(ResourceUtils.isJarURL(new URL("http:myserver/myjar.jar"))).isFalse();
  }

  @Test
  public void extractJarFileURL() throws Exception {
    assertThat(ResourceUtils.extractJarFileURL(new URL("jar:file:myjar.jar!/mypath"))).isEqualTo(new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractJarFileURL(new URL(null, "jar:myjar.jar!/mypath", new DummyURLStreamHandler()))).isEqualTo(new URL(
            "file:/myjar.jar"));
    assertThat(ResourceUtils.extractJarFileURL(new URL(null, "zip:file:myjar.jar!/mypath", new DummyURLStreamHandler()))).isEqualTo(
            new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractJarFileURL(new URL(null, "wsjar:file:myjar.jar!/mypath", new DummyURLStreamHandler()))).isEqualTo(
            new URL("file:myjar.jar"));

    assertThat(ResourceUtils.extractJarFileURL(new URL("file:myjar.jar"))).isEqualTo(new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractJarFileURL(new URL("jar:file:myjar.jar!/"))).isEqualTo(new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractJarFileURL(new URL(null, "zip:file:myjar.jar!/", new DummyURLStreamHandler()))).isEqualTo(new URL(
            "file:myjar.jar"));
    assertThat(ResourceUtils.extractJarFileURL(new URL(null, "wsjar:file:myjar.jar!/", new DummyURLStreamHandler()))).isEqualTo(new URL(
            "file:myjar.jar"));
  }

  @Test
  public void extractArchiveURL() throws Exception {
    assertThat(ResourceUtils.extractArchiveURL(new URL("jar:file:myjar.jar!/mypath"))).isEqualTo(new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL(null, "jar:myjar.jar!/mypath", new DummyURLStreamHandler()))).isEqualTo(new URL(
            "file:/myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL(null, "zip:file:myjar.jar!/mypath", new DummyURLStreamHandler()))).isEqualTo(
            new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL(null, "wsjar:file:myjar.jar!/mypath", new DummyURLStreamHandler()))).isEqualTo(
            new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL(null, "jar:war:file:mywar.war*/myjar.jar!/mypath", new DummyURLStreamHandler())))
            .isEqualTo(new URL("file:mywar.war"));

    assertThat(ResourceUtils.extractArchiveURL(new URL("file:myjar.jar"))).isEqualTo(new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL("jar:file:myjar.jar!/"))).isEqualTo(new URL("file:myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL(null, "zip:file:myjar.jar!/", new DummyURLStreamHandler()))).isEqualTo(new URL(
            "file:myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL(null, "wsjar:file:myjar.jar!/", new DummyURLStreamHandler()))).isEqualTo(new URL(
            "file:myjar.jar"));
    assertThat(ResourceUtils.extractArchiveURL(new URL(null, "jar:war:file:mywar.war*/myjar.jar!/", new DummyURLStreamHandler())))
            .isEqualTo(new URL("file:mywar.war"));
  }

  @Test
  void isUrlReturnsTrueForClasspathPrefix() {
    assertThat(ResourceUtils.isUrl("classpath:test.txt")).isTrue();
  }

  @Test
  void isUrlReturnsTrueForValidUrl() {
    assertThat(ResourceUtils.isUrl("file:///test.txt")).isTrue();
    assertThat(ResourceUtils.isUrl("http://localhost/test.txt")).isTrue();
  }

  @Test
  void isUrlReturnsFalseForInvalidUrl() {
    assertThat(ResourceUtils.isUrl(null)).isFalse();
    assertThat(ResourceUtils.isUrl("")).isFalse();
    assertThat(ResourceUtils.isUrl("not-a-url")).isFalse();
  }

  @Test
  void getResourceReturnsClasspathResourceForEmptyLocation() {
    Resource resource = ResourceUtils.getResource("");
    assertThat(resource).isInstanceOf(ClassPathResource.class);
  }

  @Test
  void getResourceReturnsClasspathResourceForClasspathUrl() {
    Resource resource = ResourceUtils.getResource("classpath:test.txt");
    assertThat(resource).isInstanceOf(ClassPathResource.class);
    assertThat(resource.getName()).isEqualTo("test.txt");
  }

  @Test
  void getResourceReturnsFileSystemResourceForFileUrl() {
    Resource resource = ResourceUtils.getResource("file:///test.txt");
    assertThat(resource).isInstanceOf(FileSystemResource.class);
  }

  @Test
  void getResourceWithSpacesInPath() throws IOException {
    Resource resource = ResourceUtils.getResource("classpath:blank dir/test.txt");
    assertThat(resource.exists()).isTrue();
    assertThat(resource.getName()).isEqualTo("test.txt");
  }

  @Test
  void useCachesIfNecessarySetsFalseForNonJarUrls() throws Exception {
    URL url = new URL("file:///test.txt");
    URLConnection conn = url.openConnection();
    ResourceUtils.useCachesIfNecessary(conn);
    assertThat(conn.getUseCaches()).isFalse();
  }

  @Test
  void getFileThrowsFileNotFoundForNonExistentClasspathResource() {
    assertThatThrownBy(() -> ResourceUtils.getFile("classpath:non-existent.txt"))
            .isInstanceOf(FileNotFoundException.class)
            .hasMessageContaining("cannot be resolved to absolute file path");
  }

  /**
   * Dummy URLStreamHandler that's just specified to suppress the standard
   * {@code java.net.URL} URLStreamHandler lookup, to be able to use the standard
   * URL class for parsing "rmi:..." URLs.
   */
  private static class DummyURLStreamHandler extends URLStreamHandler {

    @Override
    protected URLConnection openConnection(URL url) throws IOException {
      throw new UnsupportedOperationException();
    }
  }

  // ------------------------------

  @Test
  public void testBlankDir() throws IOException {
    final Resource blankDirTestResource = ResourceUtils.getResource("classpath:blank+dir%2Ftest.txt");
    try (InputStream inputStream = blankDirTestResource.getInputStream()) {
      final String text = StreamUtils.copyToString(inputStream);

      assertThat(text).isEqualTo("test");
      assertThat(blankDirTestResource.exists()).isTrue();
      assertThat(blankDirTestResource.contentLength()).isEqualTo(4);
      assertThat(blankDirTestResource.getName()).isEqualTo("test.txt");
    }
  }

  @Test
  void isFileURLReturnsTrueForFileProtocol() {
    try {
      URL url = new URL("file:///test.txt");
      assertThat(ResourceUtils.isFileURL(url)).isTrue();
    }
    catch (MalformedURLException e) {
      fail("Should not throw MalformedURLException");
    }
  }

  @Test
  void isFileURLReturnsFalseForNonFileProtocol() {
    try {
      URL url = new URL("http://localhost/test.txt");
      assertThat(ResourceUtils.isFileURL(url)).isFalse();
    }
    catch (MalformedURLException e) {
      fail("Should not throw MalformedURLException");
    }
  }

  @Test
  void isJarFileURLReturnsTrueForJarFile() {
    try {
      URL url = new URL("file:///test.jar");
      assertThat(ResourceUtils.isJarFileURL(url)).isTrue();
    }
    catch (MalformedURLException e) {
      fail("Should not throw MalformedURLException");
    }
  }

  @Test
  void isJarFileURLReturnsFalseForNonJarFile() {
    try {
      URL url = new URL("file:///test.txt");
      assertThat(ResourceUtils.isJarFileURL(url)).isFalse();
    }
    catch (MalformedURLException e) {
      fail("Should not throw MalformedURLException");
    }
  }

  @Test
  void isJarFileURLReturnsFalseForNonFileProtocol() {
    try {
      URL url = new URL("jar:file:test.jar!/entry.txt");
      assertThat(ResourceUtils.isJarFileURL(url)).isFalse();
    }
    catch (MalformedURLException e) {
      fail("Should not throw MalformedURLException");
    }
  }

  @Test
  void toURIConvertsURLWithSpaces() {
    try {
      URL url = new URL("file:///test%20file.txt");
      URI uri = ResourceUtils.toURI(url);
      assertThat(uri.toString()).isEqualTo("file:/test%20file.txt");
    }
    catch (Exception e) {
      fail("Should not throw exception");
    }
  }

  @Test
  void toURIConvertsStringWithSpaces() {
    try {
      URI uri = ResourceUtils.toURI("file:///test file.txt");
      assertThat(uri.toString()).isEqualTo("file:///test%20file.txt");
    }
    catch (URISyntaxException e) {
      fail("Should not throw URISyntaxException");
    }
  }

  @Test
  @WithResource(name = "info.properties", content = "name=test")
  void getResourceAsStreamReturnsValidStream() throws IOException {
    InputStream stream = ResourceUtils.getResourceAsStream("classpath:info.properties");
    assertThat(stream).isNotNull();
    stream.close();
  }

  @Test
  void getResourceAsStreamThrowsIOExceptionForNonExistentResource() {
    assertThatThrownBy(() -> ResourceUtils.getResourceAsStream("classpath:non-existent.txt"))
            .isInstanceOf(IOException.class)
            .hasMessageContaining("Could not find resource");
  }

  @Test
  @WithResource(name = "info.properties", content = "name=test")
  void getURLReturnsValidURLForClasspathResource() throws IOException {
    URL url = ResourceUtils.getURL("classpath:info.properties");
    assertThat(url).isNotNull();
  }

  @Test
  void getURLThrowsFileNotFoundExceptionForNonExistentClasspathResource() {
    assertThatThrownBy(() -> ResourceUtils.getURL("classpath:non-existent.txt"))
            .isInstanceOf(FileNotFoundException.class)
            .hasMessageContaining("cannot be resolved to URL");
  }

  @Test
  @WithResource(name = "info.properties", content = "name=test")
  void getURLReturnsValidURLForFileResource(@ResourcePath("info.properties") Path resource) throws IOException {
    URL url = ResourceUtils.getURL(resource.toUri().toString());
    assertThat(url).isEqualTo(resource.toUri().toURL());
  }

  @Test
  @WithResource(name = "info.properties", content = "name=test")
  void getFileReturnsValidFileForFileResource(@ResourcePath("info.properties") Path resource) throws IOException {
    File file = ResourceUtils.getFile(resource.toUri().toString());
    assertThat(file).isEqualTo(resource.toFile());
  }

  @Test
  @WithResource(name = "info.properties", content = "name=test")
  void getFileFromURLReturnsValidFile(@ResourcePath("info.properties") Path resource) throws IOException {
    File file = ResourceUtils.getFile(resource.toUri().toURL());
    assertThat(file).isEqualTo(resource.toFile());
  }

  @Test
  void getFileFromURLThrowsExceptionForNonFileProtocol() {
    assertThatThrownBy(() -> ResourceUtils.getFile(new URL("http://localhost/test.txt")))
            .isInstanceOf(FileNotFoundException.class)
            .hasMessageContaining("cannot be resolved to absolute file path because it does not reside in the file system");
  }

  @Test
  void getFileFromURIThrowsExceptionForNonFileProtocol() {
    assertThatThrownBy(() -> ResourceUtils.getFile(URI.create("http://localhost/test.txt")))
            .isInstanceOf(FileNotFoundException.class)
            .hasMessageContaining("cannot be resolved to absolute file path because it does not reside in the file system");
  }

  @Test
  void toURLCreatesValidURL() throws MalformedURLException {
    URL url = ResourceUtils.toURL("file:///test.txt");
    assertThat(url).isNotNull();
    assertThat(url.toString()).isEqualTo("file:/test.txt");
  }

  @Test
  void toRelativeURLCreatesValidRelativeURL() throws MalformedURLException {
    URL root = new URL("file:///root/");
    URL relative = ResourceUtils.toRelativeURL(root, "sub/file.txt");
    assertThat(relative).isNotNull();
    assertThat(relative.toString()).isEqualTo("file:/root/sub/file.txt");
  }

  @Test
  @WithResource(name = "info.properties", content = "name=test")
  void getResourcesReturnsValidResources() throws IOException {
    Resource[] resources = ResourceUtils.getResources("classpath*:info.properties");
    assertThat(resources).isNotEmpty();
  }

  @Test
  void getResourceReturnsClassPathResourceForRelativePath() {
    Resource resource = ResourceUtils.getResource("info.properties");
    assertThat(resource).isInstanceOf(ClassPathResource.class);
  }

  @Test
  void getResourceReturnsUrlResourceForHttpUrl() {
    Resource resource = ResourceUtils.getResource("http://localhost/test.txt");
    assertThat(resource).isInstanceOf(UrlResource.class);
  }

  @Test
  void getResourceReturnsFileSystemResourceForFile() {
    Resource resource = ResourceUtils.getResource("/test.txt");
    assertThat(resource).isInstanceOf(ClassPathResource.class);
  }

  @Test
  void useCachesIfNecessaryDoesNotSetCachesForJarURLConnection() throws Exception {
    URL url = new URL("jar:file:test.jar!/entry.txt");
    JarURLConnection conn = (JarURLConnection) url.openConnection();
    // Save original value
    boolean originalUseCaches = conn.getUseCaches();
    ResourceUtils.useCachesIfNecessary(conn);
    // Value should not change for JarURLConnection
    assertThat(conn.getUseCaches()).isEqualTo(originalUseCaches);
  }

}
