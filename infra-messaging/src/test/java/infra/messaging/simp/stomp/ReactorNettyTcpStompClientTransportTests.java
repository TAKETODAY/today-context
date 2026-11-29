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

package infra.messaging.simp.stomp;

import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.util.concurrent.CompletableFuture;

import infra.messaging.tcp.TcpOperations;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

class ReactorNettyTcpStompClientTransportTests {

  @Test
  void delegatesConnectionAndShutdownToTheConfiguredTransport() {
    TcpOperations<byte[]> transport = mock();
    var client = new ReactorNettyTcpStompClient(transport);
    var failure = new IllegalStateException("transport unavailable");
    var sessionHandler = mock(StompSessionHandler.class);
    given(transport.connectAsync(any())).willAnswer(invocation -> {
      invocation.<ConnectionHandlingStompSession>getArgument(0).afterConnectFailure(failure);
      return CompletableFuture.failedFuture(failure);
    });

    var headers = new StompHeaders();
    var session = client.connectAsync(headers, sessionHandler);

    assertThat(session).failsWithin(Duration.ofSeconds(1)).withThrowableThat().withCause(failure);
    assertThat(headers.getHeartbeat()).containsExactly(client.getDefaultHeartbeat());
    client.shutdown();
    then(transport).should().shutdownAsync();
  }

  @Test
  void configuresTheDefaultTransportAndRejectsAnExplicitNullTransport() {
    var client = new ReactorNettyTcpStompClient();
    try {
      assertThat(client.toString()).startsWith("ReactorNettyTcpStompClient[ReactorNettyTcpClient[");
    }
    finally {
      client.shutdown();
    }
    assertThatIllegalArgumentException().isThrownBy(() -> new ReactorNettyTcpStompClient(null))
            .withMessageContaining("'tcpClient' is required");
  }

}
