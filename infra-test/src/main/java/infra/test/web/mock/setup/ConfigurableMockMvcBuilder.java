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

import java.nio.charset.Charset;

import infra.test.web.mock.DispatcherCustomizer;
import infra.test.web.mock.MockMvcBuilder;
import infra.test.web.mock.RequestBuilder;
import infra.test.web.mock.ResultHandler;
import infra.test.web.mock.ResultMatcher;
import infra.test.web.mock.request.AbstractMockRequestBuilder;
import infra.test.web.mock.request.MockMvcRequestBuilders;
import infra.test.web.mock.result.MockMvcResultHandlers;
import infra.test.web.mock.result.MockMvcResultMatchers;
import infra.web.Filter;
import infra.web.client.ApiVersionInserter;
import infra.web.mock.MockDispatcherHandler;

/**
 * Defines common methods for building a {@code MockMvc}.
 *
 * @param <B> a self reference to the builder type
 * @author Rossen Stoyanchev
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public interface ConfigurableMockMvcBuilder<B extends ConfigurableMockMvcBuilder<B>> extends MockMvcBuilder {

  /**
   * Add filters mapped to all requests. Filters are invoked in the same order.
   *
   * @param filters the filters to add
   */
  <T extends B> T addFilters(Filter... filters);

  /**
   * Add a filter mapped to specific patterns.
   *
   * @param filter the filter to add
   * @param urlPatterns the URL patterns to map to; if empty, matches all requests
   */
  <T extends B> T addFilter(Filter filter, String... urlPatterns);

  /**
   * Define default request properties that should be merged into all
   * performed requests. In effect this provides a mechanism for defining
   * common initialization for all requests such as the content type, request
   * parameters, session attributes, and any other request property.
   *
   * <p>Properties specified at the time of performing a request override the
   * default properties defined here.
   *
   * @param requestBuilder a RequestBuilder; see static factory methods in
   * {@link MockMvcRequestBuilders}
   */
  <T extends B> T defaultRequest(RequestBuilder requestBuilder);

  /**
   * Set the {@link ApiVersionInserter} to use to apply to versions specified via
   * {@link AbstractMockRequestBuilder#apiVersion(Object)}.
   * <p>{@code ApiVersionInserter} exposes shortcut methods for several
   * built-in inserter implementation types. See the class-level Javadoc
   * of {@link ApiVersionInserter} for a list of choices.
   *
   * @param versionInserter the inserter to use
   */
  <T extends B> T apiVersionInserter(@Nullable ApiVersionInserter versionInserter);

  /**
   * Define the default character encoding to be applied to every response.
   * <p>The default implementation of this method throws an
   * {@link UnsupportedOperationException}. Concrete implementations are therefore
   * encouraged to override this method.
   *
   * @param defaultResponseCharacterEncoding the default response character encoding
   */
  default <T extends B> T defaultResponseCharacterEncoding(Charset defaultResponseCharacterEncoding) {
    throw new UnsupportedOperationException("defaultResponseCharacterEncoding is not supported by this MockMvcBuilder");
  }

  /**
   * Define a global expectation that should <em>always</em> be applied to
   * every response. For example, status code 200 (OK), content type
   * {@code "application/json"}, etc.
   *
   * @param resultMatcher a ResultMatcher; see static factory methods in
   * {@link MockMvcResultMatchers}
   */
  <T extends B> T alwaysExpect(ResultMatcher resultMatcher);

  /**
   * Define a global action that should <em>always</em> be applied to every
   * response. For example, writing detailed information about the performed
   * request and resulting response to {@code System.out}.
   *
   * @param resultHandler a ResultHandler; see static factory methods in
   * {@link MockMvcResultHandlers}
   */
  <T extends B> T alwaysDo(ResultHandler resultHandler);

  /**
   * A more advanced that allows
   * customizing any {@link MockDispatcherHandler}
   * property.
   */
  <T extends B> T addDispatcherCustomizer(DispatcherCustomizer customizer);

  /**
   * Add a {@code MockMvcConfigurer} that automates MockMvc setup and
   * configures it for some specific purpose (e.g. security).
   */
  <T extends B> T apply(MockMvcConfigurer configurer);

}
