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

import org.jspecify.annotations.Nullable;

import java.io.Serial;
import java.io.Serializable;
import java.util.Objects;

import infra.util.CollectionUtils;

/**
 * A logger implementation inspired by SLF4J, providing logging capabilities at various levels
 * (TRACE, DEBUG, INFO, WARN, ERROR). This abstract class serves as the base for concrete logger
 * implementations, offering consistent logging APIs with format string support and exception handling.
 * <p>
 * The logger supports parameterized messages to avoid unnecessary string concatenation when
 * logging is disabled for a particular level. It also provides methods to log exceptions
 * (throwables) along with messages.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class Logger implements Serializable {

  @Serial
  private static final long serialVersionUID = 1L;

  protected static final String FQCN = Logger.class.getName();

  protected final boolean debugEnabled;

  protected Logger(boolean debugEnabled) {
    this.debugEnabled = debugEnabled;
  }

  /**
   * Return the name of this <code>Logger</code> instance.
   *
   * @return name of this logger instance
   */
  public abstract String getName();

  /**
   * Is the logger instance enabled for the TRACE level?
   *
   * @return True if this Logger is enabled for the TRACE level, false otherwise.
   */
  public abstract boolean isTraceEnabled();

  /**
   * Log a message at the TRACE level.
   *
   * @param msg the message string to be logged
   */
  public void trace(@Nullable String msg) {
    logInternal(Level.TRACE, msg, null, null);
  }

  /**
   * Log a message at the TRACE level according to the specified format and
   * argument.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the TRACE level.
   * </p>
   *
   * @param format the format string
   * @param arg the argument
   */
  public void trace(@Nullable String format, @Nullable Object arg) {
    logInternal(new @Nullable Object[] { arg }, Level.TRACE, format);
  }

  /**
   * Log a message at the TRACE level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the TRACE level.
   * </p>
   *
   * @param format the format string
   * @param arg1 the first argument
   * @param arg2 the second argument
   */
  public void trace(@Nullable String format, @Nullable Object arg1, @Nullable Object arg2) {
    logInternal(new @Nullable Object[] { arg1, arg2 }, Level.TRACE, format);
  }

  /**
   * Log a message at the TRACE level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous string concatenation when the logger is disabled
   * for the TRACE level. However, this variant incurs the hidden (and relatively
   * small) cost of creating an <code>Object[]</code> before invoking the method,
   * even if this logger is disabled for TRACE. The variants taking
   * {@link #trace(String, Object) one} and {@link #trace(String, Object, Object)
   * two} arguments exist solely in order to avoid this hidden cost.
   * </p>
   *
   * @param format the format string
   * @param arguments a list of 3 or more arguments
   */
  public void trace(@Nullable String format, @Nullable Object... arguments) {
    logInternal(arguments, Level.TRACE, format);
  }

  /**
   * Log an exception (throwable) at the TRACE level with an accompanying message.
   *
   * @param msg the message accompanying the exception
   * @param t the exception (throwable) to log
   */
  public void trace(@Nullable String msg, @Nullable Throwable t) {
    logInternal(Level.TRACE, msg, t);
  }

  /**
   * Is the logger instance enabled for the DEBUG level?
   *
   * @return True if this Logger is enabled for the DEBUG level, false otherwise.
   */
  public boolean isDebugEnabled() {
    return debugEnabled;
  }

  /**
   * Log a message at the DEBUG level.
   *
   * @param msg the message string to be logged
   */
  public void debug(@Nullable String msg) {
    logInternal(Level.DEBUG, msg, null, null);
  }

  /**
   * Log a message at the DEBUG level according to the specified format and
   * argument.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the DEBUG level.
   * </p>
   *
   * @param format the format string
   * @param arg the argument
   */
  public void debug(@Nullable String format, @Nullable Object arg) {
    logInternal(new @Nullable Object[] { arg }, Level.DEBUG, format);
  }

  /**
   * Log a message at the DEBUG level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the DEBUG level.
   * </p>
   *
   * @param format the format string
   * @param arg1 the first argument
   * @param arg2 the second argument
   */
  public void debug(@Nullable String format, @Nullable Object arg1, @Nullable Object arg2) {
    logInternal(new @Nullable Object[] { arg1, arg2 }, Level.DEBUG, format);
  }

  /**
   * Log a message at the DEBUG level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous string concatenation when the logger is disabled
   * for the DEBUG level. However, this variant incurs the hidden (and relatively
   * small) cost of creating an <code>Object[]</code> before invoking the method,
   * even if this logger is disabled for DEBUG. The variants taking
   * {@link #debug(String, Object) one} and {@link #debug(String, Object, Object)
   * two} arguments exist solely in order to avoid this hidden cost.
   * </p>
   *
   * @param format the format string
   * @param arguments a list of 3 or more arguments
   */
  public void debug(@Nullable String format, @Nullable Object @Nullable ... arguments) {
    logInternal(arguments, Level.DEBUG, format);
  }

  /**
   * Log an exception (throwable) at the DEBUG level with an accompanying message.
   *
   * @param msg the message accompanying the exception
   * @param t the exception (throwable) to log
   */
  public void debug(@Nullable String msg, @Nullable Throwable t) {
    logInternal(Level.DEBUG, msg, t);
  }

  /**
   * Is the logger instance enabled for the INFO level?
   *
   * @return True if this Logger is enabled for the INFO level, false otherwise.
   */
  public abstract boolean isInfoEnabled();

  /**
   * Log a message at the INFO level.
   *
   * @param msg the message string to be logged
   */
  public void info(@Nullable String msg) {
    logInternal(Level.INFO, msg, null, null);
  }

  /**
   * Log a message at the INFO level according to the specified format and
   * argument.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the INFO level.
   * </p>
   *
   * @param format the format string
   * @param arg the argument
   */
  public void info(@Nullable String format, @Nullable Object arg) {
    logInternal(new @Nullable Object[] { arg }, Level.INFO, format);
  }

  /**
   * Log a message at the INFO level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the INFO level.
   * </p>
   *
   * @param format the format string
   * @param arg1 the first argument
   * @param arg2 the second argument
   */
  public void info(@Nullable String format, @Nullable Object arg1, @Nullable Object arg2) {
    logInternal(new @Nullable Object[] { arg1, arg2 }, Level.INFO, format);
  }

  /**
   * Log a message at the INFO level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous string concatenation when the logger is disabled
   * for the INFO level. However, this variant incurs the hidden (and relatively
   * small) cost of creating an <code>Object[]</code> before invoking the method,
   * even if this logger is disabled for INFO. The variants taking
   * {@link #info(String, Object) one} and {@link #info(String, Object, Object)
   * two} arguments exist solely in order to avoid this hidden cost.
   * </p>
   *
   * @param format the format string
   * @param arguments a list of 3 or more arguments
   */
  public void info(@Nullable String format, @Nullable Object... arguments) {
    logInternal(arguments, Level.INFO, format);
  }

  /**
   * Log an exception (throwable) at the INFO level with an accompanying message.
   *
   * @param msg the message accompanying the exception
   * @param t the exception (throwable) to log
   */
  public void info(@Nullable String msg, @Nullable Throwable t) {
    logInternal(Level.INFO, msg, t, null);
  }

  /**
   * Is the logger instance enabled for the WARN level?
   *
   * @return True if this Logger is enabled for the WARN level, false otherwise.
   */
  public abstract boolean isWarnEnabled();

  /**
   * Log a message at the WARN level.
   *
   * @param msg the message string to be logged
   */
  public void warn(@Nullable String msg) {
    logInternal(Level.WARN, msg, null, null);
  }

  /**
   * Log a message at the WARN level according to the specified format and
   * argument.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the WARN level.
   * </p>
   *
   * @param format the format string
   * @param arg the argument
   */
  public void warn(@Nullable String format, @Nullable Object arg) {
    logInternal(new @Nullable Object[] { arg }, Level.WARN, format);
  }

  /**
   * Log a message at the WARN level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous string concatenation when the logger is disabled
   * for the WARN level. However, this variant incurs the hidden (and relatively
   * small) cost of creating an <code>Object[]</code> before invoking the method,
   * even if this logger is disabled for WARN. The variants taking
   * {@link #warn(String, Object) one} and {@link #warn(String, Object, Object)
   * two} arguments exist solely in order to avoid this hidden cost.
   * </p>
   *
   * @param format the format string
   * @param arguments a list of 3 or more arguments
   */
  public void warn(@Nullable String format, @Nullable Object... arguments) {
    logInternal(arguments, Level.WARN, format);
  }

  /**
   * Log a message at the WARN level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the WARN level.
   * </p>
   *
   * @param format the format string
   * @param arg1 the first argument
   * @param arg2 the second argument
   */
  public void warn(@Nullable String format, @Nullable Object arg1, @Nullable Object arg2) {
    logInternal(new @Nullable Object[] { arg1, arg2 }, Level.WARN, format);
  }

  /**
   * Log an exception (throwable) at the WARN level with an accompanying message.
   *
   * @param msg the message accompanying the exception
   * @param t the exception (throwable) to log
   */
  public void warn(@Nullable String msg, @Nullable Throwable t) {
    logInternal(Level.WARN, msg, t, null);
  }

  /**
   * Is the logger instance enabled for the ERROR level?
   *
   * @return True if this Logger is enabled for the ERROR level, false otherwise.
   */
  public abstract boolean isErrorEnabled();

  /**
   * Log a message at the ERROR level.
   *
   * @param msg the message string to be logged
   */
  public void error(@Nullable String msg) {
    logInternal(Level.ERROR, msg, null, null);
  }

  /**
   * Log a message at the ERROR level according to the specified format and
   * argument.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the ERROR level.
   * </p>
   *
   * @param format the format string
   * @param arg the argument
   */
  public void error(@Nullable String format, @Nullable Object arg) {
    logInternal(new @Nullable Object[] { arg }, Level.ERROR, format);
  }

  public void error(@Nullable String format, @Nullable Object arg, @Nullable Throwable throwable) {
    logInternal(Level.ERROR, format, throwable, new @Nullable Object[] { arg });
  }

  /**
   * Log a message at the ERROR level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous object creation when the logger is disabled for
   * the ERROR level.
   * </p>
   *
   * @param format the format string
   * @param arg1 the first argument
   * @param arg2 the second argument
   */
  public void error(@Nullable String format, @Nullable Object arg1, @Nullable Object arg2) {
    logInternal(new @Nullable Object[] { arg1, arg2 }, Level.ERROR, format);
  }

  public void error(@Nullable String format, @Nullable Object arg1, @Nullable Object arg2, @Nullable Throwable throwable) {
    logInternal(Level.ERROR, format, throwable, new @Nullable Object[] { arg1, arg2 });
  }

  /**
   * Log a message at the ERROR level according to the specified format and
   * arguments.
   * <p/>
   * <p>
   * This form avoids superfluous string concatenation when the logger is disabled
   * for the ERROR level. However, this variant incurs the hidden (and relatively
   * small) cost of creating an <code>Object[]</code> before invoking the method,
   * even if this logger is disabled for ERROR. The variants taking
   * {@link #error(String, Object) one} and {@link #error(String, Object, Object)
   * two} arguments exist solely in order to avoid this hidden cost.
   * </p>
   *
   * @param format the format string
   * @param arguments a list of 3 or more arguments
   */
  public void error(@Nullable String format, @Nullable Object... arguments) {
    logInternal(arguments, Level.ERROR, format);
  }

  /**
   * Log an exception (throwable) at the ERROR level with an accompanying message.
   *
   * @param msg the message accompanying the exception
   * @param t the exception (throwable) to log
   */
  public void error(@Nullable String msg, @Nullable Throwable t) {
    logInternal(Level.ERROR, msg, t, null);
  }

  //

  /**
   * Logs a message with error log level.
   *
   * @param message log this message
   */
  public void error(@Nullable Object message) {
    logInternal(Level.ERROR, message, null);
  }

  /**
   * Logs an error with error log level.
   *
   * @param message log this message
   * @param t log this cause
   */
  public void error(@Nullable Object message, @Nullable Throwable t) {
    logInternal(Level.ERROR, message, t);
  }

  /**
   * Logs a message with warn log level.
   *
   * @param message log this message
   */
  public void warn(@Nullable Object message) {
    logInternal(Level.WARN, message, null);
  }

  /**
   * Logs an error with warn log level.
   *
   * @param message log this message
   * @param t log this cause
   */
  public void warn(@Nullable Object message, @Nullable Throwable t) {
    logInternal(Level.WARN, message, t);
  }

  /**
   * Logs a message with info log level.
   *
   * @param message log this message
   */
  public void info(@Nullable Object message) {
    logInternal(Level.INFO, message, null);
  }

  /**
   * Logs an error with info log level.
   *
   * @param message log this message
   * @param t log this cause
   */
  public void info(@Nullable Object message, @Nullable Throwable t) {
    logInternal(Level.INFO, message, t);
  }

  /**
   * Logs a message with debug log level.
   *
   * @param message log this message
   */
  public void debug(@Nullable Object message) {
    logInternal(Level.DEBUG, message, null);
  }

  /**
   * Logs an error with debug log level.
   *
   * @param message log this message
   * @param t log this cause
   */
  public void debug(@Nullable Object message, @Nullable Throwable t) {
    logInternal(Level.DEBUG, message, t);
  }

  /**
   * Logs a message with trace log level.
   *
   * @param message log this message
   */
  public void trace(@Nullable Object message) {
    logInternal(Level.TRACE, message, null);
  }

  /**
   * Logs an error with trace log level.
   *
   * @param message log this message
   * @param t log this cause
   */
  public void trace(@Nullable Object message, @Nullable Throwable t) {
    logInternal(Level.TRACE, message, t);
  }

  // internal

  private void logInternal(@Nullable Object @Nullable [] arguments, Level level, @Nullable String format) {
    Object lastElement = CollectionUtils.lastElement(arguments);
    if (lastElement instanceof Throwable throwable) {
      logInternal(level, format, throwable, arguments);
    }
    else {
      logInternal(level, format, null, arguments);
    }
  }

  protected void logInternal(Level level, @Nullable Object msg, @Nullable Throwable t) {
    if (isEnabled(level)) {
      String message = String.valueOf(msg);
      logInternal(level, message, t, null);
    }
  }

  protected boolean isEnabled(Level level) {
    return switch (level) {
      case INFO -> isInfoEnabled();
      case WARN -> isWarnEnabled();
      case DEBUG -> isDebugEnabled();
      case ERROR -> isErrorEnabled();
      case TRACE -> isTraceEnabled();
    };
  }

  protected abstract void logInternal(Level level, @Nullable String msg,
          @Nullable Throwable t, @Nullable Object @Nullable [] args);

  @Override
  public boolean equals(@Nullable Object object) {
    if (this == object) {
      return true;
    }
    return object instanceof Logger logger
            && Objects.equals(getName(), logger.getName());
  }

  @Override
  public int hashCode() {
    return Objects.hashCode(getName());
  }

}
