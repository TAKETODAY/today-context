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

package infra.messaging.support;

import org.junit.jupiter.api.Test;

import java.util.Map;

import infra.messaging.MessageHeaders;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author Gary Russell
 * @since 1.0
 */
class ErrorMessageTests {

  @Test
  void toStringOutput() {
    ErrorMessage em = new ErrorMessage(new RuntimeException("foo"));
    String emString = em.toString();
    assertThat(emString).doesNotContain("original");

    em = new ErrorMessage(new RuntimeException("foo"), new GenericMessage<>("bar"));
    emString = em.toString();
    assertThat(emString).contains("original");
    assertThat(emString).contains(em.getOriginalMessage().toString());
  }

  @Test
  void allConstructorsRetainHeadersAndOriginalMessage() {
    MessageHeaders headers = new MessageHeaders(Map.of("key", "value"));
    GenericMessage<String> original = new GenericMessage<>("original");
    RuntimeException cause = new RuntimeException("cause");

    assertThat(new ErrorMessage(cause, Map.of("key", "value")).getOriginalMessage()).isNull();
    assertThat(new ErrorMessage(cause, headers).getHeaders()).isSameAs(headers);
    assertThat(new ErrorMessage(cause, original).getOriginalMessage()).isSameAs(original);
    assertThat(new ErrorMessage(cause, Map.of("key", "value"), original).getOriginalMessage()).isSameAs(original);
    assertThat(new ErrorMessage(cause, headers, original).getOriginalMessage()).isSameAs(original);
  }

}
