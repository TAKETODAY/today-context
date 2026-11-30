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

package infra.util;

import org.jspecify.annotations.Nullable;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.UndeclaredThrowableException;

import infra.core.NestedException;
import infra.util.function.ThrowingRunnable;
import infra.util.function.ThrowingSupplier;

/**
 * Utility methods for Exception
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class ExceptionUtils {

  /**
   * Unwrap first level {@link InvocationTargetException} and
   * {@link UndeclaredThrowableException}
   *
   * @param ex target {@link Throwable}
   * @return unwrapped {@link Throwable}
   * @see InvocationTargetException
   * @see UndeclaredThrowableException
   */
  @SuppressWarnings("NullAway")
  public static Throwable unwrapIfNecessary(Throwable ex) {
    Throwable unwrapped = ex;
    while (true) {
      if (unwrapped instanceof InvocationTargetException
              || unwrapped instanceof UndeclaredThrowableException) {
        unwrapped = unwrapped.getCause();
      }
      else {
        return unwrapped;
      }
    }
  }

  /**
   * Aggregate a failure while preserving the first failure as the primary one.
   * If no primary failure exists, the additional failure is returned. Otherwise,
   * the additional failure is added as suppressed unless it is the same instance.
   * No wrapping, flattening or duplicate detection is performed.
   *
   * @param failure the primary failure, or {@code null}
   * @param additionalFailure the additional failure (never {@code null})
   * @return the primary failure, or the additional failure if no primary exists
   */
  public static Throwable aggregate(@Nullable Throwable failure, Throwable additionalFailure) {
    Assert.notNull(additionalFailure, "Additional failure is required");
    if (failure == null) {
      return additionalFailure;
    }
    if (failure != additionalFailure) {
      failure.addSuppressed(additionalFailure);
    }
    return failure;
  }

  /**
   * Build a message for the given base message and root cause.
   *
   * @param message the base message
   * @param cause the root cause
   * @return the full exception message
   */
  @Nullable
  public static String getNestedMessage(@Nullable Throwable cause, @Nullable String message) {
    if (cause == null) {
      return message;
    }
    StringBuilder sb = new StringBuilder(64);
    if (message != null) {
      sb.append(message).append("; ");
    }
    sb.append("nested exception is ").append(cause);
    return sb.toString();
  }

  /**
   * Retrieve the innermost cause of the given exception, if any.
   *
   * @param original the original exception to introspect
   * @return the innermost exception, or {@code null} if none
   */
  @Nullable
  public static Throwable getRootCause(@Nullable Throwable original) {
    if (original == null) {
      return null;
    }
    Throwable rootCause = null;
    Throwable cause = original.getCause();
    while (cause != null && cause != rootCause) {
      rootCause = cause;
      cause = cause.getCause();
    }
    return rootCause;
  }

  /**
   * Retrieve the most specific cause of the given exception, that is,
   * either the innermost cause (root cause) or the exception itself.
   * <p>Differs from {@link #getRootCause} in that it falls back
   * to the original exception if there is no root cause.
   *
   * @param original the original exception to introspect
   * @return the most specific cause (never {@code null})
   */
  public static Throwable getMostSpecificCause(Throwable original) {
    Throwable rootCause = getRootCause(original);
    return rootCause != null ? rootCause : original;
  }

  /**
   * Retrieve the most specific cause of the given exception,
   *
   * @param original the original exception to introspect
   * @return the most specific cause, Maybe {@code null} if not found
   */
  @Nullable
  @SuppressWarnings("unchecked")
  public static <T extends Throwable> T getMostSpecificCause(@Nullable Throwable original, @Nullable Class<T> exType) {
    if (exType == null || original == null) {
      return null;
    }
    if (exType.isInstance(original)) {
      return (T) original;
    }
    Throwable cause = original.getCause();
    if (cause == original) {
      return null;
    }

    while (cause != null) {
      if (exType.isInstance(cause)) {
        return (T) cause;
      }
      if (cause.getCause() == cause) {
        break;
      }
      cause = cause.getCause();
    }
    return null;
  }

  /**
   * Check whether this exception contains an exception of the given type:
   * either it is of the given class itself or it contains a nested cause
   * of the given type.
   *
   * @param exType the exception type to look for
   * @return whether there is a nested exception of the specified type
   */
  public static boolean contains(Throwable ex, @Nullable Class<?> exType) {
    if (exType == null) {
      return false;
    }
    if (exType.isInstance(ex)) {
      return true;
    }
    Throwable cause = ex.getCause();
    if (cause == ex) {
      return false;
    }
    if (cause instanceof NestedException nested) {
      return nested.contains(exType);
    }
    else {
      while (cause != null) {
        if (exType.isInstance(cause)) {
          return true;
        }
        if (cause.getCause() == cause) {
          break;
        }
        cause = cause.getCause();
      }
      return false;
    }
  }

  /**
   * Throws any throwable 'sneakily' - you don't need to catch it, nor declare that you throw it onwards.
   * The exception is still thrown - javac will just stop whining about it.
   * <p>
   * Example usage:
   * <pre>
   *   public void run() {
   *     throw sneakyThrow(new IOException("You don't need to catch me!"));
   *   }
   * </pre>
   * <p>
   * NB: The exception is not wrapped, ignored, swallowed, or redefined. The JVM actually does not know or care
   * about the concept of a 'checked exception'. All this method does is hide the act of throwing a checked exception
   * from the java compiler.
   * <p>
   * Note that this method has a return type of {@code RuntimeException}; it is advised you always call this
   * method as argument to the {@code throw} statement to avoid compiler errors regarding no return
   * statement and similar problems. This method won't of course return an actual {@code RuntimeException} -
   * it never returns, it always throws the provided exception.
   *
   * @param t The throwable to throw without requiring you to catch its type.
   * @return A dummy RuntimeException; this method never returns normally, it <em>always</em> throws an exception!
   */
  public static RuntimeException sneakyThrow(@Nullable Throwable t) {
    if (t == null)
      throw new NullPointerException("t");
    return sneakyThrow0(t);
  }

  @SuppressWarnings("unchecked")
  private static <T extends Throwable> T sneakyThrow0(Throwable t) throws T {
    throw (T) t;
  }

  /**
   * Executes the given {@link ThrowingRunnable}, sneaking any checked exception thrown by it.
   * <p>This method allows you to call code that throws checked exceptions without having to
   * catch them or declare them in your method signature.
   *
   * @param action the {@link ThrowingRunnable} to execute
   * @throws RuntimeException if the action throws a throwable, which is rethrown sneakily
   */
  public static void sneakyThrow(ThrowingRunnable action) {
    try {
      action.run();
    }
    catch (Throwable e) {
      throw sneakyThrow(e);
    }
  }

  /**
   * Executes the given {@link ThrowingSupplier}, sneaking any checked exception thrown by it,
   * and returns the result.
   * <p>This method allows you to call code that throws checked exceptions without having to
   * catch them or declare them in your method signature.
   *
   * @param action the {@link ThrowingSupplier} to execute
   * @param <T> the type of the result produced by the supplier
   * @return the result produced by the supplier
   * @throws RuntimeException if the action throws a throwable, which is rethrown sneakily
   */
  public static <T extends @Nullable Object> T sneakyThrow(ThrowingSupplier<T> action) {
    try {
      return action.getWithException();
    }
    catch (Throwable e) {
      throw sneakyThrow(e);
    }
  }

  /**
   * Wraps the given {@link ThrowingRunnable} into a standard {@link Runnable}.
   * <p>Any checked exception thrown by the underlying action will be sneaked,
   * allowing the returned {@code Runnable} to be used in contexts that do not
   * allow declared checked exceptions.
   *
   * @param action the {@link ThrowingRunnable} to wrap
   * @return a {@link Runnable} that executes the given action with sneaky exception handling
   */
  public static Runnable sneaky(ThrowingRunnable action) {
    return () -> sneakyThrow(action);
  }

  /**
   * Gets the stack trace from a Throwable as a String.
   *
   * @param cause the {@link Throwable} to be examined
   * @return the stack trace as generated by {@link
   * Throwable#printStackTrace(java.io.PrintWriter)} method.
   */
  public static String stackTraceToString(Throwable cause) {
    ByteArrayOutputStream out = new ByteArrayOutputStream();
    PrintStream pout = new PrintStream(out);
    cause.printStackTrace(pout);
    pout.flush();
    try {
      return out.toString();
    }
    finally {
      try {
        out.close();
      }
      catch (IOException ignore) {
        // ignore as should never happen
      }
    }
  }

}
