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

package infra.web.socket;

import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.UUID;

import infra.core.io.buffer.DefaultDataBufferFactory;
import infra.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.CALLS_REAL_METHODS;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.withSettings;

class WebSocketSessionTests {

  private final WebSocketSession session = mock(WebSocketSession.class,
          withSettings().useConstructor().defaultAnswer(CALLS_REAL_METHODS));

  @Test
  void sendsUtf8TextBinaryAndEmptyControlMessages() {
    var factory = DefaultDataBufferFactory.sharedInstance;
    var sent = Future.<Void>ok();
    given(this.session.bufferFactory()).willReturn(factory);
    given(this.session.send(any(WebSocketMessage.class))).willReturn(sent);
    byte[] bytes = { 1, 2 };

    assertThat(this.session.sendText("你好")).isSameAs(sent);
    assertThat(this.session.sendBinary(buffers -> buffers.wrap(bytes))).isSameAs(sent);
    assertThat(this.session.send(buffers -> WebSocketMessage.binary(buffers.wrap(bytes)))).isSameAs(sent);
    assertThat(this.session.sendPing()).isSameAs(sent);
    assertThat(this.session.sendPong()).isSameAs(sent);

    var messages = ArgumentCaptor.forClass(WebSocketMessage.class);
    then(this.session).should(times(5)).send(messages.capture());
    assertThat(messages.getAllValues()).extracting(WebSocketMessage::getType).containsExactly(
            WebSocketMessage.Type.TEXT, WebSocketMessage.Type.BINARY, WebSocketMessage.Type.BINARY,
            WebSocketMessage.Type.PING, WebSocketMessage.Type.PONG);
    assertThat(messages.getAllValues().get(0).getPayloadAsText()).isEqualTo("你好");
    assertThat(messages.getAllValues().subList(3, 5)).allSatisfy(message ->
            assertThat(message.getPayload().readableBytes()).isZero());
  }

  @Test
  void usesTheTransportOpenStateAndNormalCloseStatus() {
    var closed = Future.<Void>ok();
    given(this.session.isOpen()).willReturn(true, false);
    given(this.session.close(CloseStatus.NORMAL)).willReturn(closed);

    assertThat(this.session.isActive()).isTrue();
    assertThat(this.session.isActive()).isFalse();
    assertThat(this.session.close()).isSameAs(closed);
    String id = this.session.getId();
    assertThat(UUID.fromString(id).toString()).isEqualTo(id);
    assertThat(this.session.getId()).isEqualTo(id);
  }

}
