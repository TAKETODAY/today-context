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

package infra.test.context.junit.jupiter.event;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;

import infra.context.annotation.Configuration;
import infra.test.context.event.ApplicationEvents;
import infra.test.context.event.BeforeTestExecutionEvent;
import infra.test.context.event.BeforeTestMethodEvent;
import infra.test.context.event.PrepareTestInstanceEvent;
import infra.test.context.event.RecordApplicationEvents;
import infra.test.context.event.TestContextEvent;
import infra.test.context.junit.jupiter.JUnitConfig;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Integration tests for the example {@link PublishedEvents} extension to the
 * {@link ApplicationEvents} feature.
 *
 * @author Sam Brannen
 * @since 1.0
 */
@JUnitConfig
@RecordApplicationEvents
@ExtendWith(PublishedEventsExtension.class)
class PublishedEventsIntegrationTests {

  @Test
  void test(PublishedEvents publishedEvents) {
    assertThat(publishedEvents).isNotNull();
    assertThat(publishedEvents.ofType(TestContextEvent.class)).hasSize(3);
    assertThat(publishedEvents.ofType(PrepareTestInstanceEvent.class)).hasSize(1);
    assertThat(publishedEvents.ofType(BeforeTestMethodEvent.class)).hasSize(1);
    assertThat(publishedEvents.ofType(BeforeTestExecutionEvent.class)).hasSize(1);
    assertThat(publishedEvents.ofType(TestContextEvent.class).ofSubType(BeforeTestExecutionEvent.class)).hasSize(1);
  }

  @Configuration
  static class Config {
  }

}
