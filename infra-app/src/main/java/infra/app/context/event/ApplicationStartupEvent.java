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

package infra.app.context.event;

import java.io.Serial;

import infra.app.Application;
import infra.app.ApplicationArguments;
import infra.context.ApplicationEvent;

/**
 * Base class for {@link ApplicationEvent} related to a {@link Application}.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class ApplicationStartupEvent extends ApplicationEvent {
  @Serial
  private static final long serialVersionUID = 1L;

  private final ApplicationArguments arguments;

  public ApplicationStartupEvent(Application application, ApplicationArguments arguments) {
    super(application);
    this.arguments = arguments;
  }

  public Application getApplication() {
    return (Application) getSource();
  }

  public ApplicationArguments getArguments() {
    return arguments;
  }

  public final String[] getSourceArgs() {
    return arguments.getSourceArgs();
  }

}
