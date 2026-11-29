// ASM: a very small and fast Java bytecode manipulation framework
// Copyright (c) 2000-2011 INRIA, France Telecom
// All rights reserved.
//
// Redistribution and use in source and binary forms, with or without
// modification, are permitted provided that the following conditions
// are met:
// 1. Redistributions of source code must retain the above copyright
//    notice, this list of conditions and the following disclaimer.
// 2. Redistributions in binary form must reproduce the above copyright
//    notice, this list of conditions and the following disclaimer in the
//    documentation and/or other materials provided with the distribution.
// 3. Neither the name of the copyright holders nor the names of its
//    contributors may be used to endorse or promote products derived from
//    this software without specific prior written permission.
//
// THIS SOFTWARE IS PROVIDED BY THE COPYRIGHT HOLDERS AND CONTRIBUTORS "AS IS"
// AND ANY EXPRESS OR IMPLIED WARRANTIES, INCLUDING, BUT NOT LIMITED TO, THE
// IMPLIED WARRANTIES OF MERCHANTABILITY AND FITNESS FOR A PARTICULAR PURPOSE
// ARE DISCLAIMED. IN NO EVENT SHALL THE COPYRIGHT OWNER OR CONTRIBUTORS BE
// LIABLE FOR ANY DIRECT, INDIRECT, INCIDENTAL, SPECIAL, EXEMPLARY, OR
// CONSEQUENTIAL DAMAGES (INCLUDING, BUT NOT LIMITED TO, PROCUREMENT OF
// SUBSTITUTE GOODS OR SERVICES; LOSS OF USE, DATA, OR PROFITS; OR BUSINESS
// INTERRUPTION) HOWEVER CAUSED AND ON ANY THEORY OF LIABILITY, WHETHER IN
// CONTRACT, STRICT LIABILITY, OR TORT (INCLUDING NEGLIGENCE OR OTHERWISE)
// ARISING IN ANY WAY OUT OF THE USE OF THIS SOFTWARE, EVEN IF ADVISED OF
// THE POSSIBILITY OF SUCH DAMAGE.

// Modifications Copyright 2017 - 2026 the TODAY authors.

package infra.bytecode;

import org.jspecify.annotations.Nullable;

import java.lang.invoke.MethodHandles;
import java.lang.reflect.InaccessibleObjectException;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.net.URL;
import java.net.URLClassLoader;
import java.security.ProtectionDomain;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import infra.bytecode.core.CodeGenerationException;
import infra.core.SmartClassLoader;
import infra.util.InfraStrategies;
import infra.util.ReflectionUtils;

/**
 * Helper class for invoking {@link ClassLoader#defineClass(String, byte[], int, int)}.
 *
 * <p>This first tries to use {@code java.lang.invoke.MethodHandle} to load a class.
 * Otherwise, or if {@code neighbor} is null,
 * this tries to use {@code sun.misc.Unsafe} to load a class.
 * Then it tries to use a {@code protected} method in {@code java.lang.ClassLoader}
 * via {@code PrivilegedAction}.  Since the latter approach is not available
 * any longer by default in Java 9 or later, the JVM argument
 * {@code --add-opens java.base/java.lang=ALL-UNNAMED} must be given to the JVM.
 * </p>
 * <pre>
 * --add-opens java.base/java.lang=ALL-UNNAMED
 * --add-opens java.base/java.util=ALL-UNNAMED
 * --add-opens java.base/java.lang.reflect=ALL-UNNAMED
 * </pre>
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class BytecodeCompiler {

  private static final int CLASSES_DEFINED_LIMIT = InfraStrategies.getInt("infra.bytecode.classes.defined.limit", 100);

  private static final @Nullable Method classLoaderDefineClassMethod;

  private static final @Nullable Throwable THROWABLE;

  private static final @Nullable ProtectionDomain PROTECTION_DOMAIN;

  private static @Nullable Consumer<Class<?>> loadedClassHandler;

  private static @Nullable BiConsumer<String, byte[]> generatedClassHandler;

  static {
    // Resolve protected ClassLoader.defineClass method for fallback use
    // (even if JDK 9+ Lookup.defineClass is preferably used below)
    Method classLoaderDefineClass;
    Throwable throwable = null;
    try {
      classLoaderDefineClass = ClassLoader.class.getDeclaredMethod(
              "defineClass", String.class, byte[].class, int.class, int.class, ProtectionDomain.class);
      ReflectionUtils.makeAccessible(classLoaderDefineClass);
    }
    catch (Throwable t) {
      classLoaderDefineClass = null;
      throwable = t;
    }

    THROWABLE = throwable;
    classLoaderDefineClassMethod = classLoaderDefineClass;
    PROTECTION_DOMAIN = ReflectionUtils.getProtectionDomain(BytecodeCompiler.class);
  }

  public static void setGeneratedClassHandler(@Nullable BiConsumer<String, byte[]> handler) {
    generatedClassHandler = handler;
  }

  public static void setLoadedClassHandler(@Nullable Consumer<Class<?>> handler) {
    loadedClassHandler = handler;
  }

  // The child ClassLoader used to load the compiled classes
  protected volatile ChildClassLoader childClassLoader;

  protected BytecodeCompiler(@Nullable ClassLoader classloader) {
    this.childClassLoader = new ChildClassLoader(classloader);
  }

  /**
   * Load a class. Makes sure the classloaders aren't used too much
   * because they anchor compiled classes in memory and prevent GC. If you have expressions
   * continually recompiling over time then by replacing the classloader periodically
   * at least some of the older variants can be garbage collected.
   *
   * @param name the name of the class
   * @param classFile the bytecode for the class
   * @return the Class object for the compiled expression
   */
  @SuppressWarnings("unchecked")
  protected final <T> Class<T> loadClass(String name, byte[] classFile) {
    ChildClassLoader ccl = this.childClassLoader;
    if (ccl.getClassesDefinedCount() >= CLASSES_DEFINED_LIMIT) {
      synchronized(this) {
        ChildClassLoader currentCcl = this.childClassLoader;
        if (ccl == currentCcl) {
          // Still the same ClassLoader that needs to be replaced...
          ccl = new ChildClassLoader(ccl.getParent());
          this.childClassLoader = ccl;
        }
        else {
          // Already replaced by some other thread, let's pick it up.
          ccl = currentCcl;
        }
      }
    }
    return (Class<T>) ccl.defineClass(name, classFile);
  }

  /**
   * Loads a class file by a given class loader.
   *
   * <p>This first tries to use {@code java.lang.invoke.MethodHandle} to load a class.
   * Otherwise, or if {@code neighbor} is null,
   * this tries to use {@code sun.misc.Unsafe} to load a class.
   * Then it tries to use a {@code protected} method in {@code java.lang.ClassLoader}
   * via {@code PrivilegedAction}.  Since the latter approach is not available
   * any longer by default in Java 9 or later, the JVM argument
   * {@code --add-opens java.base/java.lang=ALL-UNNAMED} must be given to the JVM.
   * </p>
   * <pre>
   * --add-opens java.base/java.lang=ALL-UNNAMED
   * --add-opens java.base/java.util=ALL-UNNAMED
   * --add-opens java.base/java.lang.reflect=ALL-UNNAMED
   * </pre>
   *
   * @param className the name of the loaded class.
   * @param neighbor the class contained in the same package as the loaded class.
   * @param loader the class loader.  It can be null if {@code neighbor} is not null
   * and the JVM is Java 11 or later.
   * @param domain if it is null, a default domain is used.
   * @param classFile the bytecode for the loaded class.
   */
  @SuppressWarnings("unchecked")
  public static <T> Class<T> compile(String className, @Nullable Class<?> neighbor,
          ClassLoader loader, @Nullable ProtectionDomain domain, byte[] classFile) throws CodeGenerationException {

    Class<?> c = null;
    Throwable t = THROWABLE;

    BiConsumer<String, byte[]> handlerToUse = generatedClassHandler;
    if (handlerToUse != null) {
      handlerToUse.accept(className, classFile);
    }
    // Preferred option: JDK 9+ Lookup.defineClass API if ClassLoader matches
    if (neighbor != null && neighbor.getClassLoader() == loader) {
      try {
        MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(neighbor, MethodHandles.lookup());
        c = lookup.defineClass(classFile);
      }
      catch (LinkageError | IllegalArgumentException ex) {
        // in case of plain LinkageError (class already defined)
        // or IllegalArgumentException (class in different package):
        // fall through to traditional ClassLoader.defineClass below
        t = ex;
      }
      catch (Throwable ex) {
        throw newException(className, ex);
      }
    }

    // Direct defineClass attempt on the target Classloader
    if (c == null) {
      if (domain == null) {
        domain = PROTECTION_DOMAIN;
      }

      // Look for publicDefineClass(String name, byte[] b, ProtectionDomain protectionDomain)
      if (loader instanceof SmartClassLoader smartLoader) {
        try {
          c = smartLoader.publicDefineClass(className, classFile, domain);
        }
        catch (Throwable ex) {
          // publicDefineClass method not available -> fall through
          t = ex;
        }
      }
    }

    // Classic option: protected ClassLoader.defineClass method
    if (c == null && classLoaderDefineClassMethod != null) {
      try {
        c = (Class<?>) classLoaderDefineClassMethod.invoke(loader, new Object[] { className, classFile, 0, classFile.length, domain });
      }
      catch (InvocationTargetException ex) {
        throw new CodeGenerationException(ex.getTargetException());
      }
      catch (InaccessibleObjectException ex) {
        // Fall through if setAccessible fails with InaccessibleObjectException on JDK 9+
        // (on the module path and/or with a JVM bootstrapped with --illegal-access=deny)
        t = ex;
      }
      catch (Throwable ex) {
        throw newException(className, ex);
      }
    }

    // Fallback option: JDK 9+ Lookup.defineClass API even if ClassLoader does not match
    if (c == null && neighbor != null && neighbor.getClassLoader() != loader) {
      try {
        MethodHandles.Lookup lookup = MethodHandles.privateLookupIn(neighbor, MethodHandles.lookup());
        c = lookup.defineClass(classFile);
      }
      catch (LinkageError | IllegalAccessException ex) {
        throw new CodeGenerationException("ClassLoader mismatch for [" + neighbor.getName() +
                "]: JVM should be started with --add-opens=java.base/java.lang=ALL-UNNAMED " +
                "for ClassLoader.defineClass to be accessible on " + loader.getClass().getName() +
                "; consider co-locating the affected class in that target ClassLoader instead.", ex);
      }
      catch (Throwable ex) {
        throw newException(className, ex);
      }
    }

    // No defineClass variant available at all?
    if (c == null) {
      throw new CodeGenerationException("No compatible defineClass mechanism detected: " +
              "JVM should be started with --add-opens=java.base/java.lang=ALL-UNNAMED " +
              "for ClassLoader.defineClass to be accessible. On the module path, " +
              "you may not be able to define this CGLIB-generated class at all.", t);
    }

    // Force static initializers to run.
    try {
      Class.forName(className, true, loader);
    }
    catch (ClassNotFoundException e) {
      throw newException(className, e);
    }
    return (Class<T>) c;
  }

  public static Class<?> loadClass(String className, ClassLoader classLoader) throws ClassNotFoundException {
    // Force static initializers to run.
    Class<?> clazz = Class.forName(className, true, classLoader);
    Consumer<Class<?>> handlerToUse = loadedClassHandler;
    if (handlerToUse != null) {
      handlerToUse.accept(clazz);
    }
    return clazz;
  }

  private static CodeGenerationException newException(String className, Throwable ex) {
    return new CodeGenerationException("Class: '%s' define failed".formatted(className), ex);
  }

  /**
   * A ChildClassLoader will load the generated compiled classes.
   */
  private static class ChildClassLoader extends URLClassLoader {

    private static final URL[] NO_URLS = new URL[0];

    private final AtomicInteger classesDefinedCount = new AtomicInteger(0);

    public ChildClassLoader(@Nullable ClassLoader classLoader) {
      super("bytecode", NO_URLS, classLoader);
    }

    public Class<?> defineClass(String name, byte[] bytes) {
      Class<?> clazz = super.defineClass(name, bytes, 0, bytes.length);
      this.classesDefinedCount.incrementAndGet();
      return clazz;
    }

    public int getClassesDefinedCount() {
      return this.classesDefinedCount.get();
    }

  }

}
