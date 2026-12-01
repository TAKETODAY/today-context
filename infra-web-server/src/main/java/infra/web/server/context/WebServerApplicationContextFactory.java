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

package infra.web.server.context;

import org.jspecify.annotations.Nullable;

import infra.aot.AotDetector;
import infra.app.ApplicationContextFactory;
import infra.app.ApplicationType;
import infra.context.ConfigurableApplicationContext;
import infra.core.env.ConfigurableEnvironment;
import infra.core.io.MissingResource;

/**
 * {@link ApplicationContextFactory} registered in {@code infra.strategies} to support
 * {@link AnnotationConfigWebServerApplicationContext} and
 * {@link GenericWebServerApplicationContext}.
 *
 * @author Phillip Webb
 * @author Andy Wilkinson
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 */
class WebServerApplicationContextFactory implements ApplicationContextFactory {

  @Override
  public @Nullable Class<? extends ConfigurableEnvironment> getEnvironmentType(@Nullable ApplicationType applicationType) {
    return supports(applicationType) ? ApplicationWebEnvironment.class : null;
  }

  @Override
  public @Nullable ConfigurableEnvironment createEnvironment(@Nullable ApplicationType applicationType) {
    return supports(applicationType) ? new ApplicationWebEnvironment() : null;
  }

  @Override
  public @Nullable ConfigurableApplicationContext create(@Nullable ApplicationType applicationType) {
    if (!supports(applicationType)) {
      return null;
    }
    var context = AotDetector.useGeneratedArtifacts()
            ? new GenericWebServerApplicationContext() : new AnnotationConfigWebServerApplicationContext();
    if (applicationType == ApplicationType.REACTIVE_WEB) {
      context.setResourcePathResolver(MissingResource::new);
    }
    return context;
  }

  private static boolean supports(@Nullable ApplicationType applicationType) {
    return applicationType == ApplicationType.WEB || applicationType == ApplicationType.REACTIVE_WEB;
  }

}
