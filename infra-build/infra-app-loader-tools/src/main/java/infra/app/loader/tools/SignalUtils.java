/*
 * Copyright 2012-present the original author or authors.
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

package infra.app.loader.tools;

import java.lang.reflect.Proxy;

/**
 * Utilities for working with signal handling.
 *
 * <p>Uses reflection to access {@code sun.misc.Signal} so that no reference to a
 * JDK internal API is required at compile time.
 *
 * @author Dave Syer
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class SignalUtils {

  private static final String SIGNAL_CLASS_NAME = "sun.misc.Signal";

  private static final String SIGNAL_HANDLER_CLASS_NAME = "sun.misc.SignalHandler";

  /**
   * Handle {@literal INT} signals by calling the specified {@link Runnable}.
   *
   * @param runnable the runnable to call on SIGINT.
   */
  public static void attachSignalHandler(Runnable runnable) {
    try {
      Class<?> signalClass = Class.forName(SIGNAL_CLASS_NAME);
      Class<?> signalHandlerClass = Class.forName(SIGNAL_HANDLER_CLASS_NAME);
      Object sigInt = signalClass.getConstructor(String.class).newInstance("INT");
      Object signalHandler = Proxy.newProxyInstance(SignalUtils.class.getClassLoader(),
              new Class<?>[] { signalHandlerClass },
              (proxy, method, args) -> switch (method.getName()) {
                case "handle" -> {
                  runnable.run();
                  yield null;
                }
                case "equals" -> proxy == args[0];
                case "hashCode" -> System.identityHashCode(proxy);
                case "toString" -> "SignalUtils signal handler";
                default -> null;
              });
      signalClass.getMethod("handle", signalClass, signalHandlerClass).invoke(null, sigInt, signalHandler);
    }
    catch (ReflectiveOperationException ex) {
      throw new IllegalStateException("Unable to attach SIGINT handler", ex);
    }
  }

}
