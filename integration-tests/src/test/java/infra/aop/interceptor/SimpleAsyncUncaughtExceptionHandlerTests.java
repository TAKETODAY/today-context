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

package infra.aop.interceptor;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.classic.spi.ThrowableProxy;
import ch.qos.logback.core.read.ListAppender;

import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;

import static org.assertj.core.api.Assertions.assertThat;

class SimpleAsyncUncaughtExceptionHandlerTests {

  @Test
  void logsTheFailedMethodAndOriginalExceptionOnlyWhenErrorLoggingIsEnabled() throws Exception {
    Logger logger = (Logger) LoggerFactory.getLogger(SimpleAsyncUncaughtExceptionHandler.class);
    Level previous = logger.getLevel();
    var appender = new ListAppender<ILoggingEvent>();
    appender.start();
    logger.addAppender(appender);
    try {
      var handler = new SimpleAsyncUncaughtExceptionHandler();
      var method = Runnable.class.getMethod("run");
      var failure = new IllegalStateException("async task failed");

      logger.setLevel(Level.OFF);
      handler.handleUncaughtException(failure, method);
      assertThat(appender.list).isEmpty();

      logger.setLevel(Level.ERROR);
      handler.handleUncaughtException(failure, method);
      assertThat(appender.list).singleElement().satisfies(event -> {
        assertThat(event.getLevel()).isEqualTo(Level.ERROR);
        assertThat(event.getFormattedMessage()).contains(method.toString());
        assertThat(event.getThrowableProxy()).isInstanceOfSatisfying(ThrowableProxy.class,
                proxy -> assertThat(proxy.getThrowable()).isSameAs(failure));
      });
    }
    finally {
      logger.detachAppender(appender);
      appender.stop();
      logger.setLevel(previous);
    }
  }

}
