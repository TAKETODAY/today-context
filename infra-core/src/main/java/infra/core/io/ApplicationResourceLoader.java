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

package infra.core.io;

import org.jspecify.annotations.Nullable;

import java.io.File;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;

import infra.util.Assert;
import infra.util.InfraStrategies;
import infra.util.StringUtils;

/**
 * Class can be used to obtain {@link ResourceLoader ResourceLoaders} supporting
 * additional {@link ProtocolResolver ProtocolResolvers} registered in
 * {@code infra.strategies}.
 * <p>
 * When not delegating to an existing resource loader, plain paths without a qualifier
 * will resolve to file system resources. This is different from
 * {@code DefaultResourceLoader}, which resolves unqualified paths to classpath resources.
 *
 * @author Scott Frederick
 * @author Moritz Halbritter
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class ApplicationResourceLoader extends DefaultResourceLoader {

  @Override
  protected Resource getResourceByPath(String path) {
    return new ApplicationResource(path);
  }

  /**
   * Return a {@link ResourceLoader} supporting additional {@link ProtocolResolver
   * ProtocolResolvers} registered in {@code infra.strategies}. The factories file will
   * be resolved using the default class loader at the time this call is made. Resources
   * will be resolved using the default class loader at the time they are resolved.
   *
   * @return a {@link ResourceLoader} instance
   */
  public static ResourceLoader of() {
    return of((ClassLoader) null);
  }

  /**
   * Return a {@link ResourceLoader} supporting additional {@link ProtocolResolver
   * ProtocolResolvers} registered in {@code infra.strategies}. The factories files and
   * resources will be resolved using the specified class loader.
   *
   * @param classLoader the class loader to use or {@code null} to use the default class
   * loader
   * @return a {@link ResourceLoader} instance
   */
  public static ResourceLoader of(@Nullable ClassLoader classLoader) {
    return of(classLoader, InfraStrategies.forDefaultResourceLocation(classLoader));
  }

  /**
   * Return a {@link ResourceLoader} supporting additional {@link ProtocolResolver
   * ProtocolResolvers} registered in {@code infra.strategies}.
   *
   * @param classLoader the class loader to use or {@code null} to use the default class
   * loader
   * @param strategies the {@link InfraStrategies} used to load
   * {@link ProtocolResolver ProtocolResolvers}
   * @return a {@link ResourceLoader} instance
   */
  public static ResourceLoader of(@Nullable ClassLoader classLoader, InfraStrategies strategies) {
    return of(classLoader, strategies, null);
  }

  /**
   * Return a {@link ResourceLoader} supporting additional {@link ProtocolResolver
   * ProtocolResolvers} registered in {@code infra.strategies}.
   *
   * @param classLoader the class loader to use or {@code null} to use the default class
   * loader
   * @param strategies the {@link InfraStrategies} used to load
   * {@link ProtocolResolver ProtocolResolvers}
   * @param workingDirectory the working directory
   * @return a {@link ResourceLoader} instance
   */
  public static ResourceLoader of(@Nullable ClassLoader classLoader, InfraStrategies strategies, @Nullable Path workingDirectory) {
    return of(ApplicationFileSystemResourceLoader.get(classLoader, workingDirectory), strategies);
  }

  /**
   * Return a {@link ResourceLoader} delegating to the given resource loader and
   * supporting additional {@link ProtocolResolver ProtocolResolvers} registered in
   * {@code infra.strategies}. The factories file will be resolved using the default
   * class loader at the time this call is made.
   *
   * @param resourceLoader the delegate resource loader
   * @return a {@link ResourceLoader} instance
   */
  public static ResourceLoader of(ResourceLoader resourceLoader) {
    return of(resourceLoader, false);
  }

  /**
   * Return a {@link ResourceLoader} delegating to the given resource loader and
   * supporting additional {@link ProtocolResolver ProtocolResolvers} registered in
   * {@code infra.strategies}. The factories file will be resolved using the default
   * class loader at the time this call is made.
   *
   * @param resourceLoader the delegate resource loader
   * @param preferFileResolution if file based resolution is preferred over
   * {@code ContextResource} or {@link ClassPathResource} when no resource prefix
   * is provided.
   * @return a {@link ResourceLoader} instance
   */
  public static ResourceLoader of(ResourceLoader resourceLoader, boolean preferFileResolution) {
    Assert.notNull(resourceLoader, "'resourceLoader' is required");
    return of(resourceLoader, InfraStrategies.forDefaultResourceLocation(resourceLoader.getClassLoader()), preferFileResolution);
  }

  /**
   * Return a {@link ResourceLoader} delegating to the given resource loader and
   * supporting additional {@link ProtocolResolver ProtocolResolvers} registered in
   * {@code infra.strategies}.
   *
   * @param resourceLoader the delegate resource loader
   * @param strategies the {@link InfraStrategies} used to load
   * {@link ProtocolResolver ProtocolResolvers}
   * @return a {@link ResourceLoader} instance
   */
  public static ResourceLoader of(ResourceLoader resourceLoader, InfraStrategies strategies) {
    return of(resourceLoader, strategies, false);
  }

  private static ResourceLoader of(ResourceLoader resourceLoader, InfraStrategies strategies, boolean preferFileResolution) {
    Assert.notNull(resourceLoader, "'resourceLoader' is required");
    Assert.notNull(strategies, "'strategies' is required");
    List<ProtocolResolver> protocolResolvers = strategies.load(ProtocolResolver.class);
    protocolResolvers.add(new Base64ProtocolResolver());

    List<FilePathResolver> filePathResolvers = Collections.emptyList();
    if (preferFileResolution) {
      filePathResolvers = strategies.load(FilePathResolver.class);
      filePathResolvers.add(new ClassPathResourceFilePathResolver());
    }
    return new ProtocolResolvingResourceLoader(resourceLoader, protocolResolvers, filePathResolvers);
  }

  /**
   * Internal {@link ResourceLoader} used to load {@link ApplicationResource}.
   */
  private static final class ApplicationFileSystemResourceLoader extends DefaultResourceLoader {

    private static final ResourceLoader shared = new ApplicationFileSystemResourceLoader(null, null);

    private final @Nullable Path workingDirectory;

    private ApplicationFileSystemResourceLoader(@Nullable ClassLoader classLoader, @Nullable Path workingDirectory) {
      super(classLoader);
      this.workingDirectory = workingDirectory;
    }

    @Override
    public Resource getResource(String location) {
      Resource resource = super.getResource(location);
      if (this.workingDirectory == null) {
        return resource;
      }
      if (!resource.isFile()) {
        return resource;
      }
      return resolveFile(resource, workingDirectory);
    }

    private Resource resolveFile(Resource resource, Path workingDirectory) {
      try {
        File file = resource.getFile();
        return new ApplicationResource(workingDirectory.resolve(file.toPath()));
      }
      catch (FileNotFoundException ex) {
        return resource;
      }
      catch (IOException ex) {
        throw new UncheckedIOException(ex);
      }
    }

    @Override
    protected Resource getResourceByPath(String path) {
      return new ApplicationResource(path);
    }

    static ResourceLoader get(@Nullable ClassLoader classLoader, @Nullable Path workingDirectory) {
      if (classLoader == null && workingDirectory != null) {
        throw new IllegalArgumentException(
                "It's not possible to use null as 'classLoader' but specify a 'workingDirectory'");
      }
      return classLoader != null
              ? new ApplicationFileSystemResourceLoader(classLoader, workingDirectory)
              : ApplicationFileSystemResourceLoader.shared;
    }

  }

  /**
   * An application {@link Resource}.
   */
  private static final class ApplicationResource extends FileSystemResource implements ContextResource {

    ApplicationResource(String path) {
      super(path);
    }

    ApplicationResource(Path path) {
      super(path);
    }

    @Override
    public String getPathWithinContext() {
      return getPath();
    }

  }

  /**
   * {@link ResourceLoader} decorator that adds support for additional
   * {@link ProtocolResolver ProtocolResolvers}.
   */
  private static class ProtocolResolvingResourceLoader implements ResourceLoader {

    private final ResourceLoader resourceLoader;

    private final List<ProtocolResolver> protocolResolvers;

    private final List<FilePathResolver> filePathResolvers;

    ProtocolResolvingResourceLoader(ResourceLoader resourceLoader, List<ProtocolResolver> protocolResolvers,
            List<FilePathResolver> filePathResolvers) {
      this.resourceLoader = resourceLoader;
      this.protocolResolvers = protocolResolvers;
      this.filePathResolvers = filePathResolvers;
    }

    @Override
    public @Nullable ClassLoader getClassLoader() {
      return this.resourceLoader.getClassLoader();
    }

    @Override
    public Resource getResource(String location) {
      if (StringUtils.isNotEmpty(location)) {
        for (ProtocolResolver protocolResolver : this.protocolResolvers) {
          Resource resource = protocolResolver.resolve(location, this);
          if (resource != null) {
            return resource;
          }
        }
      }
      Resource resource = this.resourceLoader.getResource(location);
      String filePath = getFilePath(location, resource);
      return filePath != null ? new ApplicationResource(filePath) : resource;
    }

    private @Nullable String getFilePath(String location, Resource resource) {
      for (FilePathResolver filePathResolver : this.filePathResolvers) {
        String filePath = filePathResolver.resolveFilePath(location, resource);
        if (filePath != null) {
          return filePath;
        }
      }
      return null;
    }

  }

}
