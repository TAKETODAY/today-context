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

package infra.web.annotation;

import infra.aot.hint.ReflectionHints;
import infra.core.MethodParameter;
import infra.http.ProblemDetail;

/**
 * {@link ControllerMappingReflectiveProcessor} specific implementation that
 * handles {@link ExceptionHandler @ExceptionHandler}-specific types.
 *
 * @author Stephane Nicoll
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ExceptionHandlerReflectiveProcessor extends ControllerMappingReflectiveProcessor {

  @Override
  protected void registerReturnTypeHints(ReflectionHints hints, MethodParameter returnTypeParameter) {
    Class<?> returnType = returnTypeParameter.getParameterType();
    if (ProblemDetail.class.isAssignableFrom(returnType)) {
      getBindingRegistrar().registerReflectionHints(hints, returnTypeParameter.getGenericParameterType());
    }
    super.registerReturnTypeHints(hints, returnTypeParameter);
  }

}
