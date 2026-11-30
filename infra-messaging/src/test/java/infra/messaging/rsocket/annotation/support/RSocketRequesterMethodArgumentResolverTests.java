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

package infra.messaging.rsocket.annotation.support;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.Map;

import infra.core.MethodParameter;
import infra.messaging.rsocket.RSocketRequester;
import infra.messaging.support.GenericMessage;
import io.rsocket.RSocket;

import static infra.messaging.rsocket.annotation.support.RSocketRequesterMethodArgumentResolver.RSOCKET_REQUESTER_HEADER;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class RSocketRequesterMethodArgumentResolverTests {

  private final RSocketRequesterMethodArgumentResolver resolver = new RSocketRequesterMethodArgumentResolver();

  @Test
  void resolvesTheRequesterOrItsUnderlyingSocket() throws NoSuchMethodException {
    var requester = mock(RSocketRequester.class);
    var socket = mock(RSocket.class);
    given(requester.rsocket()).willReturn(socket);
    var message = new GenericMessage<>("payload", Map.of(RSOCKET_REQUESTER_HEADER, requester));

    assertThat(resolver.supportsParameter(parameter(0))).isTrue();
    assertThat(resolver.supportsParameter(parameter(1))).isTrue();
    assertThat(resolver.resolveArgument(parameter(0), message).block(Duration.ofSeconds(1))).isSameAs(requester);
    assertThat(resolver.resolveArgument(parameter(1), message).block(Duration.ofSeconds(1))).isSameAs(socket);

    given(requester.rsocket()).willReturn(null);
    assertThat(resolver.resolveArgument(parameter(1), message).blockOptional(Duration.ofSeconds(1))).isEmpty();
  }

  @Test
  void rejectsMissingHeadersWrongHeaderTypesAndUnsupportedParameters() throws NoSuchMethodException {
    var requesterParameter = parameter(0);
    assertThatIllegalArgumentException()
            .isThrownBy(() -> resolver.resolveArgument(requesterParameter, new GenericMessage<>("payload")))
            .withMessageContaining("Missing 'rsocketRequester'");
    assertThatIllegalArgumentException()
            .isThrownBy(() -> resolver.resolveArgument(requesterParameter,
                    new GenericMessage<>("payload", Map.of(RSOCKET_REQUESTER_HEADER, "invalid"))))
            .withMessageContaining("Expected header value of type RSocketRequester");

    var unsupported = parameter(2);
    var message = new GenericMessage<>("payload", Map.of(RSOCKET_REQUESTER_HEADER, mock(RSocketRequester.class)));
    assertThat(resolver.supportsParameter(unsupported)).isFalse();
    assertThatIllegalArgumentException()
            .isThrownBy(() -> resolver.resolveArgument(unsupported, message).block(Duration.ofSeconds(1)))
            .withMessageContaining("Unexpected parameter type");
  }

  private static MethodParameter parameter(int index) throws NoSuchMethodException {
    return new MethodParameter(RSocketRequesterMethodArgumentResolverTests.class
            .getDeclaredMethod("handler", RSocketRequester.class, RSocket.class, String.class), index);
  }

  private void handler(RSocketRequester requester, RSocket socket, String payload) { }

}
