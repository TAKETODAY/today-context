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

package infra.test.web.mock.request;

import java.net.URI;

import infra.http.HttpMethod;
import infra.test.web.mock.MvcResult;
import infra.test.web.mock.RequestBuilder;
import infra.web.mock.DefaultMockContext;
import infra.web.mock.MockRequest;
import infra.web.mock.api.MockContext;

/**
 * Static factory methods for {@link RequestBuilder RequestBuilders}.
 *
 * <h3>Integration with the Infra TestContext Framework</h3>
 * <p>Methods in this class will reuse a
 * {@link DefaultMockContext MockContext}
 * that was created by the Infra TestContext Framework.
 *
 * <h3>Eclipse Users</h3>
 * <p>Consider adding this class as a Java editor favorite. To navigate to
 * this setting, open the Preferences and type "favorites".
 *
 * @author Arjen Poutsma
 * @author Rossen Stoyanchev
 * @author Greg Turnquist
 * @author Sebastien Deleuze
 * @author Sam Brannen
 * @author Kamill Sokol
 * @since 1.0
 */
public abstract class MockMvcRequestBuilders {

  /**
   * Create a {@link MockHttpRequestBuilder} for a GET request.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder get(String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(HttpMethod.GET, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a GET request.
   *
   * @param uri the URL
   */
  public static MockHttpRequestBuilder get(URI uri) {
    return new MockHttpRequestBuilder(HttpMethod.GET, uri);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a POST request.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder post(String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(HttpMethod.POST, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a POST request.
   *
   * @param uri the URL
   */
  public static MockHttpRequestBuilder post(URI uri) {
    return new MockHttpRequestBuilder(HttpMethod.POST, uri);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a PUT request.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder put(String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(HttpMethod.PUT, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a PUT request.
   *
   * @param uri the URL
   */
  public static MockHttpRequestBuilder put(URI uri) {
    return new MockHttpRequestBuilder(HttpMethod.PUT, uri);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a PATCH request.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder patch(String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(HttpMethod.PATCH, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a PATCH request.
   *
   * @param uri the URL
   */
  public static MockHttpRequestBuilder patch(URI uri) {
    return new MockHttpRequestBuilder(HttpMethod.PATCH, uri);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a DELETE request.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder delete(String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(HttpMethod.DELETE, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a DELETE request.
   *
   * @param uri the URL
   */
  public static MockHttpRequestBuilder delete(URI uri) {
    return new MockHttpRequestBuilder(HttpMethod.DELETE, uri);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for an OPTIONS request.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder options(String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(HttpMethod.OPTIONS, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for an OPTIONS request.
   *
   * @param uri the URL
   */
  public static MockHttpRequestBuilder options(URI uri) {
    return new MockHttpRequestBuilder(HttpMethod.OPTIONS, uri);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a HEAD request.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder head(String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(HttpMethod.HEAD, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a HEAD request.
   *
   * @param uri the URL
   */
  public static MockHttpRequestBuilder head(URI uri) {
    return new MockHttpRequestBuilder(HttpMethod.HEAD, uri);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a request with the given HTTP method.
   *
   * @param method the HTTP method (GET, POST, etc)
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockHttpRequestBuilder request(HttpMethod method, String urlTemplate, Object... uriVariables) {
    return new MockHttpRequestBuilder(method, urlTemplate, uriVariables);
  }

  /**
   * Create a {@link MockHttpRequestBuilder} for a request with the given HTTP method.
   *
   * @param httpMethod the HTTP method (GET, POST, etc)
   * @param uri the URL
   */
  public static MockHttpRequestBuilder request(HttpMethod httpMethod, URI uri) {
    return new MockHttpRequestBuilder(httpMethod, uri);
  }

  /**
   * Alternative factory method that allows for custom HTTP verbs (e.g. WebDAV).
   *
   * @param httpMethod the HTTP method
   * @param uri the URL
   */
  public static MockHttpRequestBuilder request(String httpMethod, URI uri) {
    return new MockHttpRequestBuilder(httpMethod, uri);
  }

  /**
   * Create a {@link MockMultipartHttpRequestBuilder} for a multipart request,
   * using POST as the HTTP method.
   *
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockMultipartHttpRequestBuilder multipart(String urlTemplate, Object... uriVariables) {
    return new MockMultipartHttpRequestBuilder(urlTemplate, uriVariables);
  }

  /**
   * Variant of {@link #multipart(String, Object...)} that also accepts an
   * {@link HttpMethod}.
   *
   * @param httpMethod the HTTP method to use
   * @param urlTemplate a URL template; the resulting URL will be encoded
   * @param uriVariables zero or more URI variables
   */
  public static MockMultipartHttpRequestBuilder multipart(HttpMethod httpMethod, String urlTemplate, Object... uriVariables) {
    return new MockMultipartHttpRequestBuilder(httpMethod, urlTemplate, uriVariables);
  }

  /**
   * Variant of {@link #multipart(String, Object...)} with a {@link URI}.
   *
   * @param uri the URL
   */
  public static MockMultipartHttpRequestBuilder multipart(URI uri) {
    return new MockMultipartHttpRequestBuilder(uri);
  }

  /**
   * Variant of {@link #multipart(String, Object...)} with a {@link URI} and
   * an {@link HttpMethod}.
   *
   * @param httpMethod the HTTP method to use
   * @param uri the URL
   */
  public static MockMultipartHttpRequestBuilder multipart(HttpMethod httpMethod, URI uri) {
    return new MockMultipartHttpRequestBuilder(httpMethod, uri);
  }

  /**
   * Create a {@link RequestBuilder} to resume processing on the exchange from the
   * {@link MvcResult} of the request that started async processing.
   * <p>Usage involves performing a request that starts async processing first:
   * <pre class="code">
   * MvcResult mvcResult = this.mockMvc.perform(get("/1"))
   * 	.andExpect(request().asyncStarted())
   * 	.andReturn();
   *  </pre>
   * <p>And then performing the async dispatch re-using the {@code MvcResult}:
   * <pre class="code">
   * this.mockMvc.perform(asyncDispatch(mvcResult))
   * 	.andExpect(status().isOk())
   * 	.andExpect(content().contentType(MediaType.APPLICATION_JSON))
   * 	.andExpect(content().string("{\"name\":\"Joe\",\"someDouble\":0.0,\"someBoolean\":false}"));
   * </pre>
   *
   * @param mvcResult the result from the request that started async processing
   */
  public static RequestBuilder asyncDispatch(MvcResult mvcResult) {
    mvcResult.getAsyncResult();
    return new AsyncDispatchRequestBuilder(mvcResult);
  }

  /**
   * Wait for the concurrent result and prepare it for resumption on the
   * exchange that started async processing.
   *
   * @param mvcResult the result from the request that started async processing
   * @param timeToWait the wait limit in milliseconds, or {@code -1} to use the request timeout
   */
  public static RequestBuilder asyncDispatch(MvcResult mvcResult, long timeToWait) {
    mvcResult.getAsyncResult(timeToWait);
    return new AsyncDispatchRequestBuilder(mvcResult);
  }

  /** A request builder that resumes processing on an existing exchange. */
  public static final class AsyncDispatchRequestBuilder implements RequestBuilder {

    private final MvcResult mvcResult;

    private AsyncDispatchRequestBuilder(MvcResult mvcResult) {
      this.mvcResult = mvcResult;
    }

    /** Return the result containing the exchange to resume. */
    public MvcResult getMvcResult() {
      return this.mvcResult;
    }

    @Override
    public MockRequest buildRequest(MockContext mockContext) {
      return this.mvcResult.getRequest();
    }
  }

}
