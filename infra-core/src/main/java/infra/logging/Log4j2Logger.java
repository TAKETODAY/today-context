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

package infra.logging;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.message.Message;
import org.apache.logging.log4j.spi.ExtendedLogger;
import org.apache.logging.log4j.spi.LoggerContext;
import org.jspecify.annotations.Nullable;

import java.io.Serial;

/**
 * @author TODAY
 * @since 1.0
 */
final class Log4j2Logger extends Logger {

  @Serial
  private static final long serialVersionUID = 1L;

  static final LoggerContext loggerContext =
          LogManager.getContext(Log4j2Logger.class.getClassLoader(), false);

  private final ExtendedLogger logger;

  Log4j2Logger(ExtendedLogger logger) {
    super(logger.isDebugEnabled());
    this.logger = logger;
  }

  @Override
  public String getName() {
    return logger.getName();
  }

  @Override
  public boolean isTraceEnabled() {
    return debugEnabled && logger.isTraceEnabled();
  }

  @Override
  public boolean isInfoEnabled() {
    return logger.isInfoEnabled();
  }

  @Override
  public boolean isWarnEnabled() {
    return logger.isWarnEnabled();
  }

  @Override
  public boolean isErrorEnabled() {
    return logger.isErrorEnabled();
  }

  private org.apache.logging.log4j.Level getLevel(Level level) {
    return switch (level) {
      case INFO -> org.apache.logging.log4j.Level.INFO;
      case WARN -> org.apache.logging.log4j.Level.WARN;
      case DEBUG -> org.apache.logging.log4j.Level.DEBUG;
      case TRACE -> org.apache.logging.log4j.Level.TRACE;
      case ERROR -> org.apache.logging.log4j.Level.ERROR;
    };
  }

  @Override
  protected void logInternal(Level level, @Nullable Object message, @Nullable Throwable t) {
    if (message instanceof String) {
      // Explicitly pass a String argument, avoiding Log4j's argument expansion
      // for message objects in case of "{}" sequences
      if (t != null) {
        this.logger.logIfEnabled(FQCN, getLevel(level), null, (String) message, t);
      }
      else {
        this.logger.logIfEnabled(FQCN, getLevel(level), null, (String) message);
      }
    }
    else {
      this.logger.logIfEnabled(FQCN, getLevel(level), null, message, t);
    }
  }

  @Override
  protected void logInternal(Level level, @Nullable String format, @Nullable Throwable t, @Nullable Object @Nullable [] args) {
    final Message message = new Message() {

      @Serial
      private static final long serialVersionUID = 1L;

      @Nullable
      private String msg;

      @Nullable
      @Override
      public Throwable getThrowable() {
        return t;
      }

      @SuppressWarnings("NullAway")
      @Nullable
      @Override
      public Object @Nullable [] getParameters() {
        return args;
      }

      @Nullable
      @Override
      @SuppressWarnings("NullAway")
      public String getFormattedMessage() {
        if (msg == null) {
          msg = MessageFormatter.format(format, args);
        }
        return msg;
      }

      @Nullable
      @Override
      @Deprecated  // Retain the implementation for Log4j versions without a default method.
      public String getFormat() {
        return msg;
      }
    };

    this.logger.logIfEnabled(FQCN, getLevel(level), null, message, t);
  }

}
