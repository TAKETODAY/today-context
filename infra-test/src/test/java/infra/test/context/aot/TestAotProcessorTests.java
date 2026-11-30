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

package infra.test.context.aot;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.CleanupMode;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import infra.test.context.aot.samples.basic.BasicInfraJupiterImportedConfigTests;
import infra.test.context.aot.samples.basic.BasicInfraJupiterSharedConfigTests;
import infra.test.context.aot.samples.basic.BasicInfraJupiterTests;
import infra.test.context.aot.samples.basic.DisabledInAotProcessingTests;
import infra.test.context.aot.samples.basic.DisabledInAotRuntimeClassLevelTests;
import infra.test.context.aot.samples.basic.DisabledInAotRuntimeMethodLevelTests;
import infra.util.ClassUtils;
import infra.test.app.context.InfraTestAotProcessor;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

/**
 * Tests for {@link TestAotProcessor}.
 *
 * @author Sam Brannen
 * @since 1.0
 */
class TestAotProcessorTests extends AbstractAotTests {

  @Test
  void commandLineProcessorRequiresAllArguments() {
    assertThatIllegalArgumentException().isThrownBy(() -> InfraTestAotProcessor.main(new String[0]))
            .withMessageContaining("<classpathRoots> <sourceOutput> <resourceOutput>");
  }

  @Test
  void commandLineProcessorGeneratesArtifacts(@TempDir Path directory) throws Exception {
    Path input = Files.createDirectories(directory.resolve("input"));
    copy(BasicInfraJupiterTests.class, input);
    Path sources = directory.resolve("sources");
    Path resources = directory.resolve("resources");
    Path classes = directory.resolve("classes");
    InfraTestAotProcessor.main(new String[] { input.toString(), sources.toString(), resources.toString(),
            classes.toString(), "org.example", "sample-tests" });
    assertThat(sources).isDirectory();
    assertThat(resources.resolve("META-INF/native-image/org.example/sample-tests/reachability-metadata.json")).exists();
  }

  @Test
  void process(@TempDir(cleanup = CleanupMode.ON_SUCCESS) Path tempDir) throws Exception {
    // Limit the scope of this test by creating a new classpath root on the fly.
    Path classpathRoot = Files.createDirectories(tempDir.resolve("build/classes"));
    Stream.of(
            BasicInfraJupiterImportedConfigTests.class,
            BasicInfraJupiterSharedConfigTests.class,
            BasicInfraJupiterTests.class,
            DisabledInAotProcessingTests.class,
            DisabledInAotRuntimeClassLevelTests.class,
            DisabledInAotRuntimeMethodLevelTests.class
    ).forEach(testClass -> copy(testClass, classpathRoot));

    Set<Path> classpathRoots = Set.of(classpathRoot);
    Path sourceOutput = tempDir.resolve("generated/sources");
    Path resourceOutput = tempDir.resolve("generated/resources");
    Path classOutput = tempDir.resolve("generated/classes");
    String groupId = "org.example";
    String artifactId = "app-tests";

    TestAotProcessor processor =
            new DemoTestAotProcessor(classpathRoots, sourceOutput, resourceOutput, classOutput, groupId, artifactId);
    processor.process();

    assertThat(findFiles(sourceOutput)).containsExactlyInAnyOrderElementsOf(expectedSourceFiles());

    assertThat(findFiles(resourceOutput.resolve("META-INF/native-image"))).contains(
            Path.of(groupId, artifactId, "reachability-metadata.json"));
  }

  private void copy(Class<?> testClass, Path destination) {
    String classFilename = ClassUtils.convertClassNameToResourcePath(testClass.getName()) + ".class";
    Path source = classpathRoot(testClass).resolve(classFilename);
    Path target = destination.resolve(classFilename);
    try {
      Files.createDirectories(target.getParent());
      Files.copy(source, target);
    }
    catch (IOException ex) {
      throw new UncheckedIOException(ex);
    }
  }

  private static Stream<Path> findFiles(Path directory) throws IOException {
    return Files.walk(directory).filter(Files::isRegularFile)
            .map(path -> path.subpath(directory.getNameCount(), path.getNameCount()));
  }

  private static List<Path> expectedSourceFiles() {
    return Arrays.stream(expectedSourceFilesForBasicInfraTests).map(Path::of).toList();
  }

  private static class DemoTestAotProcessor extends TestAotProcessor {

    DemoTestAotProcessor(Set<Path> classpathRoots, Path sourceOutput, Path resourceOutput, Path classOutput,
            String groupId, String artifactId) {
      super(classpathRoots, createSettings(sourceOutput, resourceOutput, classOutput, groupId, artifactId));
    }

    private static Settings createSettings(Path sourceOutput, Path resourceOutput, Path classOutput, String groupId,
            String artifactId) {
      return Settings.builder()
              .sourceOutput(sourceOutput)
              .resourceOutput(resourceOutput)
              .classOutput(classOutput)
              .artifactId(artifactId)
              .groupId(groupId)
              .build();
    }
  }

}
