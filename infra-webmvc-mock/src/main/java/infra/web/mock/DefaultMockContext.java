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

package infra.web.mock;

import infra.context.ApplicationContext;
import infra.core.DefaultAttributeAccessor;
import infra.web.mock.api.MockContext;
import infra.web.mock.support.GenericMockWebApplicationContext;

/**
 * Mock implementation of the {@link MockContext} interface.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class DefaultMockContext extends DefaultAttributeAccessor implements MockContext {

  private final ApplicationContext ctx;

  private final MockDispatcherHandler dispatcherHandler;

  public DefaultMockContext() {
    this(new GenericMockWebApplicationContext());
  }

  public DefaultMockContext(ApplicationContext ctx) {
    this(ctx, new MockDispatcherHandler(ctx));
  }

  public DefaultMockContext(ApplicationContext ctx, MockDispatcherHandler dispatcherHandler) {
    this.ctx = ctx;
    this.dispatcherHandler = dispatcherHandler;
  }

  @Override
  public ApplicationContext getApplicationContext() {
    return ctx;
  }

  @Override
  public MockDispatcherHandler getDispatcherHandler() {
    return dispatcherHandler;
  }
}
