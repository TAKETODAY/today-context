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

package infra.messaging.simp.broker;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Captor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.security.Principal;
import java.time.Duration;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ScheduledFuture;
import infra.context.ApplicationEventPublisher;
import infra.core.testfixture.security.TestPrincipal;
import infra.messaging.Message;
import infra.messaging.MessageChannel;
import infra.messaging.MessageHeaders;
import infra.messaging.SubscribableChannel;
import infra.messaging.simp.SimpMessageHeaderAccessor;
import infra.messaging.simp.SimpMessageType;
import infra.messaging.support.MessageBuilder;
import infra.scheduling.TaskScheduler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.atLeast;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

/**
 * Tests for {@link SimpleBrokerMessageHandler}.
 *
 * @author Rossen Stoyanchev
 * @since 1.0
 */
@ExtendWith(MockitoExtension.class)
@SuppressWarnings("unchecked")
class SimpleBrokerMessageHandlerTests {

  private SimpleBrokerMessageHandler messageHandler;

  @Mock
  private SubscribableChannel clientInChannel;

  @Mock
  private MessageChannel clientOutChannel;

  @Mock
  private SubscribableChannel brokerChannel;

  @Mock
  private TaskScheduler taskScheduler;

  @Captor
  ArgumentCaptor<Message<?>> messageCaptor;

  @BeforeEach
  void setup() {
    this.messageHandler = new SimpleBrokerMessageHandler(
            this.clientInChannel, this.clientOutChannel, this.brokerChannel, Collections.emptyList());
  }

  @Test
  void subscribePublish() {
    startSession("sess1");
    startSession("sess2");

    this.messageHandler.handleMessage(createSubscriptionMessage("sess1", "sub1", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage("sess1", "sub2", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage("sess1", "sub3", "/bar"));

    this.messageHandler.handleMessage(createSubscriptionMessage("sess2", "sub1", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage("sess2", "sub2", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage("sess2", "sub3", "/bar"));

    this.messageHandler.handleMessage(createMessage("/foo", "message1"));
    this.messageHandler.handleMessage(createMessage("/bar", "message2"));

    verify(this.clientOutChannel, times(6)).send(this.messageCaptor.capture());
    assertThat(messageCaptured("sess1", "sub1", "/foo")).isTrue();
    assertThat(messageCaptured("sess1", "sub2", "/foo")).isTrue();
    assertThat(messageCaptured("sess2", "sub1", "/foo")).isTrue();
    assertThat(messageCaptured("sess2", "sub2", "/foo")).isTrue();
    assertThat(messageCaptured("sess1", "sub3", "/bar")).isTrue();
    assertThat(messageCaptured("sess2", "sub3", "/bar")).isTrue();
  }

  @Test
  void duplicateConnectKeepsSubscriptionsAndUnsubscribeOnlyRemovesTheRequestedSubscription() {
    startSession("sess1");
    this.messageHandler.handleMessage(createSubscriptionMessage("sess1", "sub1", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage("sess1", "sub2", "/foo"));

    this.messageHandler.handleMessage(createConnectMessage("sess1", new TestPrincipal("other"), new long[] { 0, 0 }));
    SimpMessageHeaderAccessor unsubscribe = SimpMessageHeaderAccessor.create(SimpMessageType.UNSUBSCRIBE);
    unsubscribe.setSessionId("sess1");
    unsubscribe.setSubscriptionId("sub1");
    this.messageHandler.handleMessage(MessageBuilder.createMessage(new byte[0], unsubscribe.getMessageHeaders()));
    this.messageHandler.handleMessage(createMessage("/foo", "body"));

    verify(this.clientOutChannel).send(this.messageCaptor.capture());
    assertThat(messageCaptured("sess1", "sub1", "/foo")).isFalse();
    assertThat(messageCaptured("sess1", "sub2", "/foo")).isTrue();
  }

  @Test
  void doesNotScheduleHeartbeatWhenBothIntervalsAreZero() {
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.setHeartbeatValue(new long[] { 0, 0 });

    this.messageHandler.start();
    this.messageHandler.stop();

    verifyNoMoreInteractions(this.taskScheduler);
  }

  @Test
  void configurationAndHeartbeatValidation() {
    DefaultSubscriptionRegistry registry = new DefaultSubscriptionRegistry();
    this.messageHandler.setSubscriptionRegistry(registry);
    this.messageHandler.setPathMatcher(new infra.util.AntPathMatcher());
    this.messageHandler.setCacheLimit(10);
    this.messageHandler.setSelectorHeaderName("selector");
    this.messageHandler.setHeaderInitializer(accessor -> accessor.setHeader("initialized", true));
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.setHeartbeatValue(new long[] { 0, 0 });

    assertThat(this.messageHandler.getSubscriptionRegistry()).isSameAs(registry);
    assertThat(this.messageHandler.getTaskScheduler()).isSameAs(this.taskScheduler);
    assertThat(this.messageHandler.getHeartbeatValue()).containsExactly(0, 0);
    assertThatIllegalArgumentException().isThrownBy(() -> this.messageHandler.setHeartbeatValue(new long[] { 1 }));
    assertThatIllegalArgumentException().isThrownBy(() -> this.messageHandler.setHeartbeatValue(new long[] { -1, 0 }));
  }

  @Test
  void subscribeDisconnectPublish() {
    String sess1 = "sess1";
    String sess2 = "sess2";

    startSession(sess1);
    startSession(sess2);

    this.messageHandler.handleMessage(createSubscriptionMessage(sess1, "sub1", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage(sess1, "sub2", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage(sess1, "sub3", "/bar"));

    this.messageHandler.handleMessage(createSubscriptionMessage(sess2, "sub1", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage(sess2, "sub2", "/foo"));
    this.messageHandler.handleMessage(createSubscriptionMessage(sess2, "sub3", "/bar"));

    SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.DISCONNECT);
    headers.setSessionId(sess1);
    headers.setUser(new TestPrincipal("joe"));
    Message<byte[]> message = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
    this.messageHandler.handleMessage(message);

    this.messageHandler.handleMessage(createMessage("/foo", "message1"));
    this.messageHandler.handleMessage(createMessage("/bar", "message2"));

    verify(this.clientOutChannel, times(4)).send(this.messageCaptor.capture());

    Message<?> captured = this.messageCaptor.getAllValues().get(2);
    assertThat(SimpMessageHeaderAccessor.getMessageType(captured.getHeaders())).isEqualTo(SimpMessageType.DISCONNECT_ACK);
    assertThat(captured.getHeaders().get(SimpMessageHeaderAccessor.DISCONNECT_MESSAGE_HEADER)).isSameAs(message);
    assertThat(SimpMessageHeaderAccessor.getSessionId(captured.getHeaders())).isEqualTo(sess1);
    assertThat(SimpMessageHeaderAccessor.getUser(captured.getHeaders()).getName()).isEqualTo("joe");

    assertThat(messageCaptured(sess2, "sub1", "/foo")).isTrue();
    assertThat(messageCaptured(sess2, "sub2", "/foo")).isTrue();
    assertThat(messageCaptured(sess2, "sub3", "/bar")).isTrue();
  }

  @Test
  void connect() {
    String id = "sess1";

    Message<String> connectMessage = startSession(id);
    Message<?> connectAckMessage = this.messageCaptor.getValue();

    SimpMessageHeaderAccessor connectAckHeaders = SimpMessageHeaderAccessor.wrap(connectAckMessage);
    assertThat(connectAckHeaders.getHeader(SimpMessageHeaderAccessor.CONNECT_MESSAGE_HEADER)).isEqualTo(connectMessage);
    assertThat(connectAckHeaders.getSessionId()).isEqualTo(id);
    assertThat(connectAckHeaders.getUser().getName()).isEqualTo("joe");
    assertThat(SimpMessageHeaderAccessor.getHeartbeat(connectAckHeaders.getMessageHeaders())).isEqualTo(new long[] { 10000, 10000 });
  }

  @Test
  void heartbeatValueWithAndWithoutTaskScheduler() {
    assertThat(this.messageHandler.getHeartbeatValue()).isNull();
    this.messageHandler.setTaskScheduler(this.taskScheduler);

    assertThat(this.messageHandler.getHeartbeatValue()).isNotNull();
    assertThat(this.messageHandler.getHeartbeatValue()).isEqualTo(new long[] { 10000, 10000 });
  }

  @Test
  void startWithHeartbeatValueWithoutTaskScheduler() {
    this.messageHandler.setHeartbeatValue(new long[] { 10000, 10000 });
    assertThatIllegalArgumentException().isThrownBy(
            this.messageHandler::start);
  }

  @Test
  @SuppressWarnings("rawtypes")
  void startAndStopWithHeartbeatValue() {
    ScheduledFuture future = mock();
    given(this.taskScheduler.scheduleWithFixedDelay(any(Runnable.class), eq(Duration.ofMillis(15000)))).willReturn(future);

    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.setHeartbeatValue(new long[] { 15000, 16000 });
    this.messageHandler.start();

    verify(this.taskScheduler).scheduleWithFixedDelay(any(Runnable.class), eq(Duration.ofMillis(15000)));
    verifyNoMoreInteractions(this.taskScheduler, future);

    this.messageHandler.stop();

    verify(future).cancel(true);
    verifyNoMoreInteractions(future);
  }

  @Test
  void startWithOneZeroHeartbeatValue() {
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.setHeartbeatValue(new long[] { 0, 10000 });
    this.messageHandler.start();

    verify(this.taskScheduler).scheduleWithFixedDelay(any(Runnable.class), eq(Duration.ofMillis(10000)));
  }

  @Test
  void readInactivity() throws Exception {
    this.messageHandler.setHeartbeatValue(new long[] { 0, 1 });
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.start();

    ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
    verify(this.taskScheduler).scheduleWithFixedDelay(taskCaptor.capture(), eq(Duration.ofMillis(1)));
    Runnable heartbeatTask = taskCaptor.getValue();
    assertThat(heartbeatTask).isNotNull();

    String id = "sess1";
    TestPrincipal user = new TestPrincipal("joe");
    Message<String> connectMessage = createConnectMessage(id, user, new long[] { 1, 0 });
    this.messageHandler.handleMessage(connectMessage);

    Thread.sleep(10);
    heartbeatTask.run();

    verify(this.clientOutChannel, atLeast(2)).send(this.messageCaptor.capture());
    List<Message<?>> messages = this.messageCaptor.getAllValues();
    assertThat(messages).hasSize(2);

    MessageHeaders headers = messages.get(0).getHeaders();
    assertThat(headers.get(SimpMessageHeaderAccessor.MESSAGE_TYPE_HEADER)).isEqualTo(SimpMessageType.CONNECT_ACK);
    headers = messages.get(1).getHeaders();
    assertThat(headers.get(SimpMessageHeaderAccessor.MESSAGE_TYPE_HEADER)).isEqualTo(SimpMessageType.DISCONNECT_ACK);
    assertThat(headers.get(SimpMessageHeaderAccessor.SESSION_ID_HEADER)).isEqualTo(id);
    assertThat(headers.get(SimpMessageHeaderAccessor.USER_HEADER)).isEqualTo(user);
  }

  @Test
  void writeInactivity() throws Exception {
    this.messageHandler.setHeartbeatValue(new long[] { 1, 0 });
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.start();

    ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
    verify(this.taskScheduler).scheduleWithFixedDelay(taskCaptor.capture(), eq(Duration.ofMillis(1)));
    Runnable heartbeatTask = taskCaptor.getValue();
    assertThat(heartbeatTask).isNotNull();

    String id = "sess1";
    TestPrincipal user = new TestPrincipal("joe");
    Message<String> connectMessage = createConnectMessage(id, user, new long[] { 0, 1 });
    this.messageHandler.handleMessage(connectMessage);

    Thread.sleep(10);
    heartbeatTask.run();

    verify(this.clientOutChannel, times(2)).send(this.messageCaptor.capture());
    List<Message<?>> messages = this.messageCaptor.getAllValues();
    assertThat(messages).hasSize(2);

    MessageHeaders headers = messages.get(0).getHeaders();
    assertThat(headers.get(SimpMessageHeaderAccessor.MESSAGE_TYPE_HEADER)).isEqualTo(SimpMessageType.CONNECT_ACK);
    headers = messages.get(1).getHeaders();
    assertThat(headers.get(SimpMessageHeaderAccessor.MESSAGE_TYPE_HEADER)).isEqualTo(SimpMessageType.HEARTBEAT);
    assertThat(headers.get(SimpMessageHeaderAccessor.SESSION_ID_HEADER)).isEqualTo(id);
    assertThat(headers.get(SimpMessageHeaderAccessor.USER_HEADER)).isEqualTo(user);
  }

  @Test
  void readWriteIntervalCalculation() throws Exception {
    this.messageHandler.setHeartbeatValue(new long[] { 1, 1 });
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.start();

    ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
    verify(this.taskScheduler).scheduleWithFixedDelay(taskCaptor.capture(), eq(Duration.ofMillis(1)));
    Runnable heartbeatTask = taskCaptor.getValue();
    assertThat(heartbeatTask).isNotNull();

    String id = "sess1";
    TestPrincipal user = new TestPrincipal("joe");
    Message<String> connectMessage = createConnectMessage(id, user, new long[] { 10000, 10000 });
    this.messageHandler.handleMessage(connectMessage);

    Thread.sleep(10);
    heartbeatTask.run();

    verify(this.clientOutChannel, times(1)).send(this.messageCaptor.capture());
    List<Message<?>> messages = this.messageCaptor.getAllValues();
    assertThat(messages).hasSize(1);
    assertThat(messages.get(0).getHeaders().get(SimpMessageHeaderAccessor.MESSAGE_TYPE_HEADER)).isEqualTo(SimpMessageType.CONNECT_ACK);
  }

  @Test
  void brokerLifecycleConfigurationAndDestinationFiltering() {
    assertThat(this.messageHandler.getClientInboundChannel()).isSameAs(this.clientInChannel);
    assertThat(this.messageHandler.getClientOutboundChannel()).isSameAs(this.clientOutChannel);
    assertThat(this.messageHandler.getBrokerChannel()).isSameAs(this.brokerChannel);
    assertThat(this.messageHandler.getDestinationPrefixes()).isEmpty();
    assertThat(this.messageHandler.isAutoStartup()).isTrue();
    assertThat(this.messageHandler.getPhase()).isEqualTo(Integer.MAX_VALUE);
    assertThat(this.messageHandler.isRunning()).isFalse();
    assertThat(this.messageHandler.isBrokerAvailable()).isFalse();

    this.messageHandler.setAutoStartup(false);
    this.messageHandler.setPhase(10);
    this.messageHandler.setUserDestinationPredicate(destination -> destination.startsWith("/user/"));
    ApplicationEventPublisher publisher = mock();
    this.messageHandler.setApplicationEventPublisher(publisher);
    assertThat(this.messageHandler.isAutoStartup()).isFalse();
    assertThat(this.messageHandler.getPhase()).isEqualTo(10);
    assertThat(this.messageHandler.isPreservePublishOrder()).isFalse();
    assertThat(this.messageHandler.getApplicationEventPublisher()).isSameAs(publisher);
    assertThat(checkDestination("/topic/foo")).isTrue();
    assertThat(checkDestination("/user/foo")).isFalse();
    assertThat(checkDestination(null)).isTrue();

    this.messageHandler.start();
    assertThat(this.messageHandler.isRunning()).isTrue();
    assertThat(this.messageHandler.isBrokerAvailable()).isTrue();
    this.messageHandler.handleMessage(createMessage("/topic/foo", "ignored"));
    this.messageHandler.stop(() -> { });
    assertThat(this.messageHandler.isRunning()).isFalse();
    assertThat(this.messageHandler.isBrokerAvailable()).isFalse();
    verify(this.clientInChannel).subscribe(this.messageHandler);
    verify(this.brokerChannel).subscribe(this.messageHandler);
    verify(this.clientInChannel).unsubscribe(this.messageHandler);
    verify(this.brokerChannel).unsubscribe(this.messageHandler);
  }

  @Test
  void heartbeatTaskDisconnectsInactiveSessionsAndInitializesHeaders() throws Exception {
    this.messageHandler.setHeartbeatValue(new long[] { 1, 1 });
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.setHeaderInitializer(accessor -> accessor.setHeader("initialized", true));
    this.messageHandler.start();

    ArgumentCaptor<Runnable> taskCaptor = ArgumentCaptor.forClass(Runnable.class);
    verify(this.taskScheduler).scheduleWithFixedDelay(taskCaptor.capture(), eq(Duration.ofMillis(1)));
    this.messageHandler.handleMessage(createConnectMessage("sess1", new TestPrincipal("joe"), new long[] { 1, 0 }));
    Thread.sleep(10);
    taskCaptor.getValue().run();

    verify(this.clientOutChannel, atLeast(2)).send(this.messageCaptor.capture());
    assertThat(this.messageCaptor.getAllValues()).anySatisfy(message ->
            assertThat(message.getHeaders().get("initialized")).isEqualTo(true));
  }

  @Test
  void ignoresFailureSendingToOneSubscriber() {
    startSession("sess1");
    this.messageHandler.handleMessage(createSubscriptionMessage("sess1", "sub1", "/foo"));
    reset(this.clientOutChannel);
    doThrow(new IllegalStateException("client disconnected")).when(this.clientOutChannel).send(any());

    this.messageHandler.handleMessage(createMessage("/foo", "body"));

    verify(this.clientOutChannel).send(any());
  }

  private boolean checkDestination(String destination) {
    return this.messageHandler.checkDestinationPrefix(destination);
  }

  private Message<String> startSession(String id) {
    this.messageHandler.start();

    Message<String> connectMessage = createConnectMessage(id, new TestPrincipal("joe"), null);
    this.messageHandler.setTaskScheduler(this.taskScheduler);
    this.messageHandler.handleMessage(connectMessage);

    verify(this.clientOutChannel, times(1)).send(this.messageCaptor.capture());
    reset(this.clientOutChannel);
    return connectMessage;
  }

  private Message<String> createSubscriptionMessage(String sessionId, String subscriptionId, String destination) {
    SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.SUBSCRIBE);
    headers.setSubscriptionId(subscriptionId);
    headers.setDestination(destination);
    headers.setSessionId(sessionId);
    return MessageBuilder.createMessage("", headers.getMessageHeaders());
  }

  private Message<String> createConnectMessage(String sessionId, Principal user, long[] heartbeat) {
    SimpMessageHeaderAccessor accessor = SimpMessageHeaderAccessor.create(SimpMessageType.CONNECT);
    accessor.setSessionId(sessionId);
    accessor.setUser(user);
    accessor.setHeader(SimpMessageHeaderAccessor.HEART_BEAT_HEADER, heartbeat);
    return MessageBuilder.createMessage("", accessor.getMessageHeaders());
  }

  private Message<String> createMessage(String destination, String payload) {
    SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.create(SimpMessageType.MESSAGE);
    headers.setDestination(destination);
    return MessageBuilder.createMessage(payload, headers.getMessageHeaders());
  }

  private boolean messageCaptured(String sessionId, String subscriptionId, String destination) {
    for (Message<?> message : this.messageCaptor.getAllValues()) {
      SimpMessageHeaderAccessor headers = SimpMessageHeaderAccessor.wrap(message);
      if (sessionId.equals(headers.getSessionId())) {
        if (subscriptionId.equals(headers.getSubscriptionId())) {
          if (destination.equals(headers.getDestination())) {
            return true;
          }
        }
      }
    }
    return false;
  }

}
