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

package infra.messaging.handler.annotation.reactive;

import org.jspecify.annotations.Nullable;

import java.util.Map;

import infra.core.MethodParameter;
import infra.core.conversion.ConversionService;
import infra.util.Assert;
import infra.messaging.Message;
import infra.messaging.MessageHandlingException;
import infra.messaging.MessageHeaders;
import infra.messaging.handler.annotation.DestinationVariable;
import infra.messaging.handler.annotation.ValueConstants;

/**
 * Resolve for {@link DestinationVariable @DestinationVariable} method parameters.
 *
 * @author Rossen Stoyanchev
 * @since 1.0
 */
public class DestinationVariableMethodArgumentResolver extends AbstractNamedValueMethodArgumentResolver {

  /** The name of the header used to for template variables. */
  public static final String DESTINATION_TEMPLATE_VARIABLES_HEADER =
          DestinationVariableMethodArgumentResolver.class.getSimpleName() + ".templateVariables";

  public DestinationVariableMethodArgumentResolver(ConversionService conversionService) {
    super(conversionService, null);
  }

  @Override
  public boolean supportsParameter(MethodParameter parameter) {
    return parameter.hasParameterAnnotation(DestinationVariable.class);
  }

  @Override
  protected NamedValueInfo createNamedValueInfo(MethodParameter parameter) {
    DestinationVariable annot = parameter.getParameterAnnotation(DestinationVariable.class);
    Assert.state(annot != null, "No DestinationVariable annotation");
    return new DestinationVariableNamedValueInfo(annot);
  }

  @Override
  @SuppressWarnings("unchecked")
  protected @Nullable Object resolveArgumentInternal(MethodParameter parameter, Message<?> message, String name) {
    MessageHeaders headers = message.getHeaders();
    Map<String, String> vars = (Map<String, String>) headers.get(DESTINATION_TEMPLATE_VARIABLES_HEADER);
    return vars != null ? vars.get(name) : null;
  }

  @Override
  protected void handleMissingValue(String name, MethodParameter parameter, Message<?> message) {
    throw new MessageHandlingException(message, "Missing path template variable '" + name + "' " +
            "for method parameter type [" + parameter.getParameterType() + "]");
  }

  private static final class DestinationVariableNamedValueInfo extends NamedValueInfo {

    private DestinationVariableNamedValueInfo(DestinationVariable annotation) {
      super(annotation.value(), true, ValueConstants.DEFAULT_NONE);
    }
  }

}
