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

package infra.test.web.mock.setup;

import org.jspecify.annotations.Nullable;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;

import infra.util.Assert;
import infra.web.Filter;
import infra.web.FilterChain;
import infra.web.ServerHttpExchange;
import infra.web.mock.MockUtils;
import infra.web.mock.api.MockDispatchType;

/**
 * A Filter that invokes a delegate {@link Filter} only if the request URL
 * matches the pattern it is mapped to using pattern matching as defined in the
 * Web spec.
 *
 * @author Rob Winch
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0
 */
final class MockMvcFilterDecorator implements Filter {

  private static final String ALL_MAPPING_PATTERN = "*";

  private static final String EXTENSION_MAPPING_PATTERN = "*.";

  private static final String PATH_MAPPING_PATTERN = "/*";

  private final Filter delegate;

  @Nullable
  private final EnumSet<MockDispatchType> dispatchTypes;

  private final boolean hasPatterns;

  /** Patterns that require an exact match, e.g. "/test" */
  private final List<String> exactMatches = new ArrayList<>();

  /** Patterns that require the URL to have a specific prefix, e.g. "/test/*" */
  private final List<String> startsWithMatches = new ArrayList<>();

  /** Patterns that require the request URL to have a specific suffix, e.g. "*.html" */
  private final List<String> endsWithMatches = new ArrayList<>();

  /**
   * Create instance with URL patterns only.
   * <p>Note: when this constructor is used, the Filter is not initialized.
   */
  public MockMvcFilterDecorator(Filter delegate, String[] urlPatterns) {
    Assert.notNull(delegate, "filter is required");
    Assert.notNull(urlPatterns, "urlPatterns is required");
    this.delegate = delegate;
    this.dispatchTypes = null;
    this.hasPatterns = initPatterns(urlPatterns);
  }

  /**
   * Create instance with init parameters to initialize the filter with,
   * as well as dispatcher types and URL patterns to match.
   */
  public MockMvcFilterDecorator(Filter delegate, @Nullable EnumSet<MockDispatchType> dispatchTypes, String... urlPatterns) {
    Assert.notNull(delegate, "filter is required");
    Assert.notNull(urlPatterns, "urlPatterns is required");
    this.delegate = delegate;
    this.dispatchTypes = dispatchTypes;
    this.hasPatterns = initPatterns(urlPatterns);
  }

  private boolean initPatterns(String... urlPatterns) {
    for (String urlPattern : urlPatterns) {
      Assert.notNull(urlPattern, "Found null URL Pattern");
      if (urlPattern.startsWith(EXTENSION_MAPPING_PATTERN)) {
        this.endsWithMatches.add(urlPattern.substring(1));
      }
      else if (urlPattern.equals(PATH_MAPPING_PATTERN) || urlPattern.equals(ALL_MAPPING_PATTERN)) {
        this.startsWithMatches.add("");
      }
      else if (urlPattern.endsWith(PATH_MAPPING_PATTERN)) {
        this.startsWithMatches.add(urlPattern.substring(0, urlPattern.length() - 1));
        this.exactMatches.add(urlPattern.substring(0, urlPattern.length() - 2));
      }
      else {
        if (urlPattern.isEmpty()) {
          urlPattern = "/";
        }
        this.exactMatches.add(urlPattern);
      }
    }
    return (urlPatterns.length != 0);
  }

  @Override
  public void doFilter(ServerHttpExchange exchange, FilterChain filterChain) throws Exception {
    String requestPath = exchange.getRequestURI();
    if (matchDispatchType(MockUtils.getMockRequest(exchange).getDispatchType())
            && matchRequestPath(requestPath)) {
      this.delegate.doFilter(exchange, filterChain);
    }
    else {
      filterChain.doFilter(exchange);
    }
  }

  private boolean matchDispatchType(MockDispatchType dispatchType) {
    return (this.dispatchTypes == null || this.dispatchTypes.contains(dispatchType));
  }

  private boolean matchRequestPath(String requestPath) {
    if (!this.hasPatterns) {
      return true;
    }
    for (String pattern : this.exactMatches) {
      if (pattern.equals(requestPath)) {
        return true;
      }
    }
    if (!requestPath.startsWith("/")) {
      return false;
    }
    for (String pattern : this.endsWithMatches) {
      if (requestPath.endsWith(pattern)) {
        return true;
      }
    }
    for (String pattern : this.startsWithMatches) {
      if (requestPath.startsWith(pattern)) {
        return true;
      }
    }
    return false;
  }

}
