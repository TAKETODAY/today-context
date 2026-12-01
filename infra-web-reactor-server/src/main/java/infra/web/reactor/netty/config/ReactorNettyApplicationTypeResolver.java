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

package infra.web.reactor.netty.config;

import org.jspecify.annotations.Nullable;

import infra.app.ApplicationType;
import infra.util.ClassUtils;
import infra.util.Feature;
import infra.util.FeatureDetector;

/**
 * Selects reactive web mode when Reactor Netty is installed as the embedded
 * server and MVC is not on the classpath.
 */
final class ReactorNettyApplicationTypeResolver implements ApplicationType.Resolver {

  @Override
  public @Nullable ApplicationType resolve() {
    if (FeatureDetector.isPresent(Feature.WEB_MVC, ClassUtils.getDefaultClassLoader())) {
      return null;
    }
    return ApplicationType.REACTIVE_WEB;
  }

}
