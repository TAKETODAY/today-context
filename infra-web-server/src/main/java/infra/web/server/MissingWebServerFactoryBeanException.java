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

package infra.web.server;

import infra.beans.factory.NoSuchBeanDefinitionException;
import infra.web.server.context.WebServerApplicationContext;

/**
 * Exception thrown when there is no {@link WebServerFactory} bean of the required type
 * defined in a {@link WebServerApplicationContext}.
 *
 * @author Guirong Hu
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public class MissingWebServerFactoryBeanException extends NoSuchBeanDefinitionException {

  private final Class<? extends WebServerFactory> webServerFactoryClass;

  /**
   * Create a new {@code MissingWebServerFactoryBeanException}.
   *
   * @param contextClass the class of the WebServerApplicationContext that required the WebServerFactory
   * @param webServerFactoryClass the class of the WebServerFactory that was missing
   */
  public MissingWebServerFactoryBeanException(Class<? extends WebServerApplicationContext> contextClass,
          Class<? extends WebServerFactory> webServerFactoryClass) {
    super(webServerFactoryClass, String.format("Unable to start %s due to missing %s bean",
            contextClass.getSimpleName(), webServerFactoryClass.getSimpleName()));
    this.webServerFactoryClass = webServerFactoryClass;
  }

  /**
   * Returns the type of {@link WebServerFactory} bean was missing.
   *
   * @return the type of WebServerFactory class
   */
  public Class<? extends WebServerFactory> getWebServerFactoryClass() {
    return webServerFactoryClass;
  }
}
