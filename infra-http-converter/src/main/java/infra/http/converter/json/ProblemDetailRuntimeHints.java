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

package infra.http.converter.json;

import org.jspecify.annotations.Nullable;

import infra.aot.hint.BindingReflectionHintsRegistrar;
import infra.aot.hint.RuntimeHints;
import infra.aot.hint.RuntimeHintsRegistrar;
import infra.http.ProblemDetail;
import infra.http.support.ProblemDetailJacksonMixin;
import infra.util.Feature;

import static infra.util.FeatureDetector.isPresent;

/**
 * {@link RuntimeHintsRegistrar} implementation that registers binding reflection entries
 * for {@link ProblemDetail} serialization support with Jackson.
 *
 * @author Brian Clozel
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ProblemDetailRuntimeHints implements RuntimeHintsRegistrar {

  @Override
  public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
    BindingReflectionHintsRegistrar bindingRegistrar = new BindingReflectionHintsRegistrar();
    bindingRegistrar.registerReflectionHints(hints.reflection(), ProblemDetail.class);
    if (isPresent(Feature.JACKSON_XML, classLoader)) {
      bindingRegistrar.registerReflectionHints(hints.reflection(), infra.http.support.ProblemDetailJacksonXmlMixin.class);
    }
    else if (isPresent(Feature.JACKSON_ANNOTATION, classLoader)) {
      bindingRegistrar.registerReflectionHints(hints.reflection(), ProblemDetailJacksonMixin.class);
    }
  }

}
