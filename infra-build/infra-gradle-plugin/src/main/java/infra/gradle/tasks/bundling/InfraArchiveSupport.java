/*
 * Copyright 2012-present the original author or authors.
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

package infra.gradle.tasks.bundling;

import org.gradle.api.GradleException;
import org.gradle.api.file.CopySpec;
import org.gradle.api.file.FileCopyDetails;
import org.jspecify.annotations.Nullable;
import org.gradle.api.file.FileTreeElement;
import org.gradle.api.file.RelativePath;
import org.gradle.api.internal.file.copy.CopyAction;
import org.gradle.api.internal.file.copy.CopyActionProcessingStream;
import org.gradle.api.internal.file.copy.FileCopyDetailsInternal;
import org.gradle.api.java.archives.Attributes;
import org.gradle.api.java.archives.Manifest;
import org.gradle.api.provider.Property;
import org.gradle.api.specs.Spec;
import org.gradle.api.specs.Specs;
import org.gradle.api.tasks.WorkResult;
import org.gradle.api.tasks.bundling.Jar;
import org.gradle.api.tasks.util.PatternSet;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;

import infra.lang.Version;

/**
 * Support class for implementations of {@link InfraArchive}.
 *
 * @author Andy Wilkinson
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @see InfraJar
 * @see InfraWar
 * @since 1.0
 */
class InfraArchiveSupport {

  private static final byte[] ZIP_FILE_HEADER = new byte[] { 'P', 'K', 3, 4 };

  private static final String UNSPECIFIED_VERSION = "unspecified";

  private static final Set<String> DEFAULT_LAUNCHER_CLASSES = Set.of(
          "infra.app.loader.JarLauncher",
          "infra.app.loader.PropertiesLauncher",
          "infra.app.loader.WarLauncher"
  );

  private final PatternSet requiresUnpack = new PatternSet();

  private final PatternSet exclusions = new PatternSet();

  private final String loaderMainClass;

  private final Spec<FileCopyDetails> librarySpec;

  private final Function<FileCopyDetails, ZipCompression> compressionResolver;

  private LaunchScriptConfiguration launchScript;

  InfraArchiveSupport(String loaderMainClass, Spec<FileCopyDetails> librarySpec,
          Function<FileCopyDetails, ZipCompression> compressionResolver) {
    this.loaderMainClass = loaderMainClass;
    this.librarySpec = librarySpec;
    this.compressionResolver = compressionResolver;
    this.requiresUnpack.include(Specs.satisfyNone());
    this.exclusions.exclude("**/META-INF/additional-infra-configuration-metadata.json");
  }

  void configureManifest(Manifest manifest, String mainClass, String classes, String lib, @Nullable String libProvided,
          String classPathIndex, String layersIndex, String jdkVersion, String implementationTitle,
          Object implementationVersion) {
    Attributes attributes = manifest.getAttributes();
    attributes.putIfAbsent("Main-Class", this.loaderMainClass);
    attributes.putIfAbsent("Start-Class", mainClass);
    attributes.computeIfAbsent("Infra-Version", (name) -> determineInfraVersion());
    attributes.putIfAbsent("Infra-App-Classes", classes);
    attributes.putIfAbsent("Infra-App-Lib", lib);
    if (libProvided != null) {
      attributes.putIfAbsent("Infra-App-Lib-Provided", libProvided);
    }
    if (classPathIndex != null) {
      attributes.putIfAbsent("Infra-App-Classpath-Index", classPathIndex);
    }
    if (layersIndex != null) {
      attributes.putIfAbsent("Infra-App-Layers-Index", layersIndex);
    }
    attributes.putIfAbsent("Build-Jdk-Spec", jdkVersion);
    attributes.putIfAbsent("Implementation-Title", implementationTitle);
    if (implementationVersion != null) {
      String versionString = implementationVersion.toString();
      if (!UNSPECIFIED_VERSION.equals(versionString)) {
        attributes.putIfAbsent("Implementation-Version", versionString);
      }
    }
  }

  private String determineInfraVersion() {
    return Version.get().implementationVersion();
  }

  CopyAction createCopyAction(Jar jar, ResolvedDependencies resolvedDependencies) {
    return createCopyAction(jar, resolvedDependencies, null, null);
  }

  CopyAction createCopyAction(Jar jar, ResolvedDependencies resolvedDependencies,
          LayerResolver layerResolver, String layerToolsLocation) {
    File output = jar.getArchiveFile().get().getAsFile();
    Manifest manifest = jar.getManifest();
    boolean preserveFileTimestamps = jar.isPreserveFileTimestamps();
    Integer dirMode = getDirMode(jar);
    Integer fileMode = getFileMode(jar);
    boolean includeDefaultLoader = isUsingDefaultLoader(jar);
    Spec<FileTreeElement> requiresUnpack = this.requiresUnpack.getAsSpec();
    Spec<FileTreeElement> exclusions = this.exclusions.getAsExcludeSpec();
    LaunchScriptConfiguration launchScript = this.launchScript;
    Spec<FileCopyDetails> librarySpec = this.librarySpec;
    Function<FileCopyDetails, ZipCompression> compressionResolver = this.compressionResolver;
    String encoding = jar.getMetadataCharset();
    CopyAction action = new InfraZipCopyAction(output, manifest, preserveFileTimestamps, dirMode, fileMode,
            includeDefaultLoader, layerToolsLocation, requiresUnpack, exclusions, launchScript, librarySpec,
            compressionResolver, encoding, resolvedDependencies, layerResolver);
    return jar.isReproducibleFileOrder() ? new ReproducibleOrderingCopyAction(action) : action;
  }

  private Integer getDirMode(CopySpec copySpec) {
    return getMode(copySpec, "getDirPermissions");
  }

  private Integer getFileMode(CopySpec copySpec) {
    return getMode(copySpec, "getFilePermissions");
  }

  @SuppressWarnings("unchecked")
  private Integer getMode(CopySpec copySpec, String methodName) {
    try {
      Object filePermissions = ((Property<Object>) copySpec.getClass().getMethod(methodName).invoke(copySpec))
              .getOrNull();
      return (filePermissions != null)
              ? (int) filePermissions.getClass().getMethod("toUnixNumeric").invoke(filePermissions) : null;
    }
    catch (Exception ex) {
      throw new GradleException("Failed to get permissions", ex);
    }
  }

  private boolean isUsingDefaultLoader(Jar jar) {
    return DEFAULT_LAUNCHER_CLASSES.contains(String.valueOf(jar.getManifest().getAttributes().get("Main-Class")));
  }

  LaunchScriptConfiguration getLaunchScript() {
    return this.launchScript;
  }

  void setLaunchScript(LaunchScriptConfiguration launchScript) {
    this.launchScript = launchScript;
  }

  void requiresUnpack(String... patterns) {
    this.requiresUnpack.include(patterns);
  }

  void requiresUnpack(Spec<FileTreeElement> spec) {
    this.requiresUnpack.include(spec);
  }

  void excludeNonZipLibraryFiles(FileCopyDetails details) {
    if (this.librarySpec.isSatisfiedBy(details)) {
      excludeNonZipFiles(details);
    }
  }

  void excludeNonZipFiles(FileCopyDetails details) {
    if (!isZip(details.getFile())) {
      details.exclude();
    }
  }

  private boolean isZip(File file) {
    try {
      try (FileInputStream fileInputStream = new FileInputStream(file)) {
        return isZip(fileInputStream);
      }
    }
    catch (IOException ex) {
      return false;
    }
  }

  private boolean isZip(InputStream inputStream) throws IOException {
    for (byte headerByte : ZIP_FILE_HEADER) {
      if (inputStream.read() != headerByte) {
        return false;
      }
    }
    return true;
  }

  void moveModuleInfoToRoot(CopySpec spec) {
    spec.filesMatching("module-info.class", this::moveToRoot);
  }

  void moveToRoot(FileCopyDetails details) {
    details.setRelativePath(details.getRelativeSourcePath());
  }

  /**
   * {@link CopyAction} variant that sorts entries to ensure reproducible ordering.
   */
  private static final class ReproducibleOrderingCopyAction implements CopyAction {

    private final CopyAction delegate;

    private ReproducibleOrderingCopyAction(CopyAction delegate) {
      this.delegate = delegate;
    }

    @Override
    public WorkResult execute(CopyActionProcessingStream stream) {
      return this.delegate.execute((action) -> {
        Map<RelativePath, FileCopyDetailsInternal> detailsByPath = new TreeMap<>();
        stream.process((details) -> detailsByPath.put(details.getRelativePath(), details));
        detailsByPath.values().forEach(action::processFile);
      });
    }

  }

}
