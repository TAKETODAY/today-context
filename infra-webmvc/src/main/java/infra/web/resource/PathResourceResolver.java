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

package infra.web.resource;

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.nio.charset.Charset;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.StringTokenizer;

import infra.core.io.Resource;
import infra.core.io.UrlResource;
import infra.util.LogFormatUtils;
import infra.util.StringUtils;
import infra.web.ServerHttpExchange;
import infra.web.util.UriUtils;

/**
 * A simple {@code ResourceResolver} that tries to find a resource under the given
 * locations matching to the request path.
 *
 * <p>Security model: the resource location check protects against
 * path traversal through the request path but does not inspect the
 * filesystem layout under a configured location. This is the responsibility
 * of the application developer and operator. Following symbolic links inside
 * a location is supported by design.
 *
 * <p>This resolver does not delegate to the {@code ResourceResolverChain} and is
 * expected to be configured at the end in a chain of resolvers.
 *
 * @author Jeremy Grelle
 * @author Rossen Stoyanchev
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class PathResourceResolver extends AbstractResourceResolver {

  private Resource @Nullable [] allowedLocations;

  private boolean urlDecode = false;

  private final HashMap<Resource, Charset> locationCharsets = new HashMap<>(4);

  /**
   * By default, when a Resource is found, the path of the resolved resource is
   * compared to ensure it's under the input location where it was found.
   * However sometimes that may not be the case, e.g. when
   * {@link infra.web.resource.CssLinkResourceTransformer}
   * resolves public URLs of links it contains, the CSS file is the location
   * and the resources being resolved are css files, images, fonts and others
   * located in adjacent or parent directories.
   * <p>This property allows configuring a complete list of locations under
   * which resources must be so that if a resource is not under the location
   * relative to which it was found, this list may be checked as well.
   * <p>By default {@link ResourceHttpRequestHandler} initializes this property
   * to match its list of locations.
   *
   * @param locations the list of allowed locations
   * @see ResourceHttpRequestHandler#initAllowedLocations()
   */
  public void setAllowedLocations(Resource @Nullable ... locations) {
    this.allowedLocations = locations;
  }

  public Resource @Nullable [] getAllowedLocations() {
    return this.allowedLocations;
  }

  /**
   * Configure charsets associated with locations. If a static resource is found
   * under a {@link UrlResource URL resource}
   * location the charset is used to encode the relative path
   */
  public void setLocationCharsets(Map<Resource, Charset> locationCharsets) {
    this.locationCharsets.clear();
    this.locationCharsets.putAll(locationCharsets);
  }

  /**
   * Whether the resource-path should be decoded
   *
   * @see java.net.URLDecoder#decode(String, String)
   */
  public void setUrlDecode(boolean urlDecode) {
    this.urlDecode = urlDecode;
  }

  /**
   * Whether to decode the request URI when determining the lookup path.
   */
  public boolean isUrlDecode() {
    return urlDecode;
  }

  /**
   * Return charsets associated with static resource locations.
   */
  public Map<Resource, Charset> getLocationCharsets() {
    return Collections.unmodifiableMap(this.locationCharsets);
  }

  @Nullable
  @Override
  protected Resource resolveResourceInternal(@Nullable ServerHttpExchange request,
          String requestPath, List<? extends Resource> locations, ResourceResolvingChain chain) {

    return getResource(requestPath, request, locations);
  }

  @Nullable
  @Override
  protected String resolveUrlPathInternal(String resourcePath,
          List<? extends Resource> locations, ResourceResolvingChain chain) {
    return StringUtils.hasText(resourcePath)
            && getResource(resourcePath, null, locations) != null ? resourcePath : null;
  }

  @Nullable
  private Resource getResource(String resourcePath, @Nullable ServerHttpExchange request, List<? extends Resource> locations) {
    for (Resource location : locations) {
      try {
        String pathToUse = encodeOrDecodeIfNecessary(resourcePath, request, location);
        Resource resource = getResource(pathToUse, location);
        if (resource != null) {
          return resource;
        }
      }
      catch (IOException ex) {
        if (logger.isDebugEnabled()) {
          String error = "Skip location [%s] due to error".formatted(location);
          if (logger.isTraceEnabled()) {
            logger.trace(error, ex);
          }
          else {
            logger.debug("{}: {}", error, ex.getMessage());
          }
        }
      }
    }
    return null;
  }

  /**
   * Find the resource under the given location.
   * <p>The default implementation checks if there is a readable
   * {@code Resource} for the given path relative to the location.
   *
   * @param resourcePath the path to the resource
   * @param location the location to check
   * @return the resource, or {@code null} if none found
   */
  @Nullable
  protected Resource getResource(String resourcePath, Resource location) throws IOException {
    Resource resource = location.createRelative(resourcePath);
    if (resource.isReadable()) {
      if (checkResource(resource, location)) {
        return resource;
      }
      else if (logger.isWarnEnabled()) {
        Resource[] allowed = getAllowedLocations();
        logger.warn(LogFormatUtils.formatValue(
                "Resource path \"%s\" was successfully resolved but resource \"%s\" is neither under the current location \"%s\" nor under any of the allowed locations %s"
                        .formatted(resourcePath, resource.getURL(), location.getURL(),
                                allowed != null ? Arrays.asList(allowed) : "[]"), -1, true));
      }
    }
    return null;
  }

  /**
   * Perform additional checks on a resolved resource beyond checking whether the
   * resource exists and is readable. The default implementation also verifies
   * the resource is either under the location relative to which it was found or
   * is under one of the {@linkplain #setAllowedLocations allowed locations}.
   *
   * @param resource the resource to check
   * @param location the location relative to which the resource was found
   * @return "true" if resource is in a valid location, "false" otherwise
   */
  protected boolean checkResource(Resource resource, Resource location) throws IOException {
    if (ResourceHandlerUtils.isResourceUnderLocation(location, resource)) {
      return true;
    }
    Resource[] allowedLocations = getAllowedLocations();
    if (allowedLocations != null) {
      for (Resource current : allowedLocations) {
        if (ResourceHandlerUtils.isResourceUnderLocation(current, resource)) {
          return true;
        }
      }
    }
    return false;
  }

  String encodeOrDecodeIfNecessary(String path, @Nullable ServerHttpExchange request, Resource location) {
    if (request != null) {
      if (shouldDecodeRelativePath(location)) {
        try {
          return UriUtils.decode(path, StandardCharsets.UTF_8);
        }
        catch (IllegalArgumentException e) {
          return path;
        }
      }
      else if (shouldEncodeRelativePath(location)) {
        Charset charset = this.locationCharsets.getOrDefault(location, StandardCharsets.UTF_8);
        StringBuilder sb = new StringBuilder();
        StringTokenizer tokenizer = new StringTokenizer(path, "/");
        while (tokenizer.hasMoreTokens()) {
          String value = UriUtils.encode(tokenizer.nextToken(), charset);
          sb.append(value);
          sb.append('/');
        }
        if (!path.endsWith("/")) {
          sb.setLength(sb.length() - 1);
        }
        return sb.toString();
      }
    }
    return path;
  }

  boolean shouldDecodeRelativePath(Resource location) {
    return !(location instanceof UrlResource);
  }

  /**
   * When the {@code HandlerMapping} is set to not decode the URL path, the
   * path needs to be decoded for non-{@code UrlResource} locations.
   */
  boolean shouldEncodeRelativePath(Resource location) {
    return urlDecode && location instanceof UrlResource;
  }

}
