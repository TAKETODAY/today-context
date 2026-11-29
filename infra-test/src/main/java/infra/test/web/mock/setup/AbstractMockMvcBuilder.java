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
import java.util.ArrayList;
import java.util.List;

import infra.context.ApplicationContext;
import infra.test.web.mock.DispatcherCustomizer;
import infra.test.web.mock.MockMvc;
import infra.test.web.mock.MockMvcBuilder;
import infra.test.web.mock.MockMvcBuilderSupport;
import infra.test.web.mock.RequestBuilder;
import infra.test.web.mock.ResultHandler;
import infra.test.web.mock.ResultMatcher;
import infra.test.web.mock.TestMockDispatcherHandler;
import infra.test.web.mock.request.AbstractMockRequestBuilder;
import infra.test.web.mock.request.ConfigurableSmartRequestBuilder;
import infra.test.web.mock.request.MockMvcRequestBuilders;
import infra.test.web.mock.request.MockRequestCustomizer;
import infra.util.Assert;
import infra.web.Filter;
import infra.web.client.ApiVersionInserter;
import infra.web.mock.DefaultMockContext;
import infra.web.mock.api.MockContext;

/**
 * Abstract implementation of {@link MockMvcBuilder} with common methods for
 * configuring filters, default request properties, global expectations and
 * global result actions.
 *
 * <p>Subclasses can use different strategies to prepare the Infra
 * {@code WebApplicationContext} that will be passed to the
 * {@code DispatcherHandler}.
 *
 * @param <B> a self reference to the builder type
 * @author Rossen Stoyanchev
 * @author Stephane Nicoll
 * @author Sam Brannen
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class AbstractMockMvcBuilder<B extends AbstractMockMvcBuilder<B>>
        extends MockMvcBuilderSupport implements ConfigurableMockMvcBuilder<B> {

  private final List<Filter> filters = new ArrayList<>();

  private @Nullable RequestBuilder defaultRequestBuilder;

  private @Nullable ApiVersionInserter apiVersionInserter;

  private @Nullable Charset defaultResponseCharacterEncoding;

  private final List<ResultMatcher> globalResultMatchers = new ArrayList<>();

  private final List<ResultHandler> globalResultHandlers = new ArrayList<>();

  private final List<DispatcherCustomizer> dispatcherCustomizers = new ArrayList<>();

  private final List<MockMvcConfigurer> configurers = new ArrayList<>(4);

  @Override
  public final <T extends B> T addFilters(Filter... filters) {
    Assert.notNull(filters, "filters cannot be null");
    for (Filter filter : filters) {
      Assert.notNull(filter, "filters cannot contain null values");
      this.filters.add(filter);
    }
    return self();
  }

  @Override
  public final <T extends B> T addFilter(Filter filter, String... urlPatterns) {
    Assert.notNull(filter, "filter cannot be null");
    Assert.notNull(urlPatterns, "urlPatterns cannot be null");
    if (urlPatterns.length > 0) {
      filter = new MockMvcFilterDecorator(filter, urlPatterns);
    }
    this.filters.add(filter);
    return self();
  }

  @Override
  public final <T extends B> T defaultRequest(RequestBuilder requestBuilder) {
    this.defaultRequestBuilder = requestBuilder;
    return self();
  }

  @Override
  public <T extends B> T apiVersionInserter(@Nullable ApiVersionInserter versionInserter) {
    this.apiVersionInserter = versionInserter;
    return self();
  }

  /**
   * Define the default character encoding to be applied to every response.
   *
   * @param defaultResponseCharacterEncoding the default response character encoding
   */
  @Override
  public final <T extends B> T defaultResponseCharacterEncoding(Charset defaultResponseCharacterEncoding) {
    this.defaultResponseCharacterEncoding = defaultResponseCharacterEncoding;
    return self();
  }

  @Override
  public final <T extends B> T alwaysExpect(ResultMatcher resultMatcher) {
    this.globalResultMatchers.add(resultMatcher);
    return self();
  }

  @Override
  public final <T extends B> T alwaysDo(ResultHandler resultHandler) {
    this.globalResultHandlers.add(resultHandler);
    return self();
  }

  @Override
  public final <T extends B> T addDispatcherCustomizer(DispatcherCustomizer customizer) {
    this.dispatcherCustomizers.add(customizer);
    return self();
  }

  @Override
  public final <T extends B> T apply(MockMvcConfigurer configurer) {
    configurer.afterConfigurerAdded(this);
    this.configurers.add(configurer);
    return self();
  }

  @SuppressWarnings("unchecked")
  protected <T extends B> T self() {
    return (T) this;
  }

  /**
   * Build a {@link MockMvc} instance.
   */
  @Override
  @SuppressWarnings("rawtypes")
  public final MockMvc build() {
    ApplicationContext ctx = initApplicationContext();
    var dispatcherHandler = new TestMockDispatcherHandler(ctx);
    for (DispatcherCustomizer customizers : dispatcherCustomizers) {
      customizers.customize(dispatcherHandler);
    }

    dispatcherHandler.start();

    MockContext mockContext = new DefaultMockContext(ctx, dispatcherHandler);
    for (MockMvcConfigurer configurer : this.configurers) {
      MockRequestCustomizer processor = configurer.beforeMockMvcCreated(this, mockContext);
      if (processor != null) {
        if (this.defaultRequestBuilder == null) {
          this.defaultRequestBuilder = MockMvcRequestBuilders.get("/");
        }
        if (this.defaultRequestBuilder instanceof ConfigurableSmartRequestBuilder configurableBuilder) {
          configurableBuilder.with(processor);
        }
      }
    }

    Filter[] filterArray = this.filters.toArray(new Filter[0]);

    if (this.apiVersionInserter != null) {
      if (this.defaultRequestBuilder == null) {
        this.defaultRequestBuilder = MockMvcRequestBuilders.get("/");
      }
      if (this.defaultRequestBuilder instanceof AbstractMockRequestBuilder<?> srb) {
        srb.apiVersionInserter(this.apiVersionInserter);
      }
    }

    return super.createMockMvc(filterArray, mockContext, this.defaultRequestBuilder,
            this.defaultResponseCharacterEncoding, this.globalResultMatchers,
            this.globalResultHandlers);
  }

  /**
   * A method to obtain the {@code ApplicationContext} to be passed to the
   * {@code DispatcherHandler}. Invoked from {@link #build()} before the
   * {@link MockMvc} instance is created.
   */
  protected abstract ApplicationContext initApplicationContext();

}
