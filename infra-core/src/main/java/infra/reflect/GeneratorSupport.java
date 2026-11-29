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

package infra.reflect;

import org.jspecify.annotations.Nullable;

import java.lang.reflect.Constructor;
import java.lang.reflect.Executable;
import java.lang.reflect.InvocationTargetException;

import infra.bytecode.BytecodeCompiler;
import infra.bytecode.ClassVisitor;
import infra.bytecode.Opcodes;
import infra.bytecode.Type;
import infra.bytecode.core.ClassEmitter;
import infra.bytecode.core.ClassGenerator;
import infra.bytecode.core.CodeEmitter;
import infra.bytecode.core.CodeGenerationException;
import infra.bytecode.core.DefaultGeneratorStrategy;
import infra.bytecode.core.EmitUtils;
import infra.core.NativeDetector;
import infra.core.NestedRuntimeException;
import infra.util.Assert;
import infra.util.ClassUtils;
import infra.util.MapCache;
import infra.util.ReflectionUtils;

import static infra.bytecode.Opcodes.ACC_FINAL;
import static infra.bytecode.Opcodes.ACC_PUBLIC;
import static infra.bytecode.Opcodes.INVOKESTATIC;

/**
 * Base class for generating dynamic classes using bytecode manipulation.
 * <p>
 * This class provides common functionality for creating subclasses of {@link Accessor}
 * at runtime. It handles class generation, caching, and fallback mechanisms when
 * dynamic generation is not possible (e.g., in native images or due to security restrictions).
 *
 * @param <T> the type of the generated Accessor subclass
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class GeneratorSupport<T extends Accessor> {

  static final String DEFAULT_SUPER = "Ljava/lang/Object;";

  private static final boolean inNativeImage = NativeDetector.inNativeImage(NativeDetector.Context.RUN);

  protected @Nullable String className;

  protected @Nullable ClassLoader classLoader;

  protected final Class<?> targetClass;

  protected GeneratorSupport(Class<?> targetClass) {
    Assert.notNull(targetClass, "targetClass is required");
    this.targetClass = targetClass;
  }

  public T generate() {
    if (inNativeImage) {
      return create();
    }
    return Cache.compute(cacheKey(), this);
  }

  private T create() {
    try {
      return createInternal();
    }
    catch (Exception e) {
      return fallbackIfNecessary(e);
    }
  }

  protected T fallbackIfNecessary(Exception exception) {
    if (exception instanceof InvocationTargetException) {
      if (((InvocationTargetException) exception).getTargetException() instanceof SecurityException) {
        return fallbackInstance(exception);
      }
    }
    else if (exception instanceof SecurityException) {
      return fallbackInstance(exception);
    }
    else if (exception instanceof NestedRuntimeException &&
            ((NestedRuntimeException) exception).getRootCause() instanceof SecurityException) {
      return fallbackInstance(exception);
    }
    if (exception instanceof CodeGenerationException ge) {
      throw ge;
    }
    throw new CodeGenerationException(exception);
  }

  /**
   * @throws Exception cannot generate class
   * @see ReflectionUtils#invokeConstructor(Constructor, Object[])
   */
  private T createInternal() throws Exception {
    if (cannotAccess()) {
      return fallbackInstance(null);
    }
    Class<T> accessorClass = generateIfNecessary(getClassLoader());
    return newInstance(accessorClass);
  }

  protected T newInstance(Class<T> accessorClass) throws Exception {
    return ReflectionUtils.accessibleConstructor(accessorClass).newInstance();
  }

  @SuppressWarnings("unchecked")
  private Class<T> generateIfNecessary(ClassLoader classLoader) throws Exception {
    try {
      return (Class<T>) classLoader.loadClass(getClassName());
    }
    catch (ClassNotFoundException ignored) {
    }
    byte[] classFile = DefaultGeneratorStrategy.INSTANCE.generate(getClassGenerator());
    return BytecodeCompiler.compile(getClassName(), targetClass,
            classLoader, ReflectionUtils.getProtectionDomain(targetClass), classFile);
  }

  protected abstract Object cacheKey();

  protected abstract T fallbackInstance(@Nullable Throwable exception);

  protected abstract boolean cannotAccess();

  @SuppressWarnings("NullAway")
  protected ClassLoader getClassLoader() {
    if (classLoader == null) {
      classLoader = targetClass.getClassLoader();
      if (classLoader == null) {
        classLoader = ClassUtils.getDefaultClassLoader();
      }
    }
    return classLoader;
  }

  protected abstract ClassGenerator getClassGenerator();

  protected String getClassName() {
    if (className == null) {
      String name = targetClass.getName();
      StringBuilder builder = new StringBuilder(name.length() + 16);
      if (name.startsWith("java.")) {
        builder.append("system.");
      }
      builder.append(name);
      appendClassName(builder);
      this.className = builder.toString();
    }
    return className;
  }

  protected abstract void appendClassName(StringBuilder builder);

  protected void appendClassNameSuffix(StringBuilder builder, Executable target) {
    if (target.getParameterCount() != 0) {
      for (Class<?> parameterType : target.getParameterTypes()) {
        builder.append('$');
        if (parameterType.isArray()) {
          builder.append("A$");
          // fix Multidimensional Arrays bugs
          Class<?> componentType = parameterType;
          do {
            String simpleName = componentType.getSimpleName();
            // first char
            builder.append(simpleName, 0, simpleName.indexOf('['));
            componentType = componentType.getComponentType();
          }
          while (componentType != null && componentType.isArray());
        }
        else {
          builder.append(parameterType.getSimpleName());
        }
      }
    }
  }

  protected int getArgsIndex() {
    return 2;
  }

  protected void prepareParameters(CodeEmitter codeEmitter, Executable targetExecutable) {

    if (targetExecutable.getParameterCount() == 0) {
      return;
    }

    Class<?>[] parameterTypes = targetExecutable.getParameterTypes();
    int argsIndex = getArgsIndex();
    for (int i = 0; i < parameterTypes.length; i++) {
      codeEmitter.visitVarInsn(Opcodes.ALOAD, argsIndex);
      codeEmitter.aaload(i);

      Type parameterType = Type.forClass(parameterTypes[i]);
      checkCast(codeEmitter, parameterType);
    }
  }

  protected final void checkCast(CodeEmitter code, Type parameterType) {
    if (parameterType.isPrimitive()) {
      unbox(code, parameterType);
    }
    else {
      code.checkCast(parameterType);
    }
  }

  // nullable unbox
  protected final void unbox(CodeEmitter code, Type parameterType) {
    Type boxedType = parameterType.getBoxedType(); // java.lang.Long ...
    code.checkCast(boxedType);

    // use "convert" method
    String descriptor = boxedType.getDescriptor();
    code.visitMethodInsn(INVOKESTATIC, Type.forClass(GeneratorSupport.class).getInternalName(),
            "convert", '(' + descriptor + ')' + parameterType.getDescriptor(), false);
  }

  protected ClassEmitter beginClass(ClassVisitor v) {
    ClassEmitter ce = new ClassEmitter(v);
    ce.beginClass(ACC_PUBLIC | ACC_FINAL, getClassName().replace('.', '/'), getSuperType(), getInterfaces());
    generateConstructor(ce);
    return ce;
  }

  protected void generateConstructor(ClassEmitter ce) {
    EmitUtils.nullConstructor(ce);
  }

  protected String @Nullable [] getInterfaces() {
    return null;
  }

  public String getSuperType() {
    return DEFAULT_SUPER;
  }

  public void setClassLoader(ClassLoader classLoader) {
    this.classLoader = classLoader;
  }

  // converter

  public static long convert(@Nullable Long value) {
    return value == null ? 0 : value;
  }

  public static int convert(@Nullable Integer value) {
    return value == null ? 0 : value;
  }

  public static short convert(@Nullable Short value) {
    return value == null ? 0 : value;
  }

  public static byte convert(@Nullable Byte value) {
    return value == null ? 0 : value;
  }

  public static float convert(@Nullable Float value) {
    return value == null ? 0 : value;
  }

  public static double convert(@Nullable Double value) {
    return value == null ? 0 : value;
  }

  public static boolean convert(@Nullable Boolean value) {
    return value != null && value;
  }

  public static char convert(@Nullable Character value) {
    return value == null ? 0 : value;
  }

  protected static final class Cache {

    @SuppressWarnings("unchecked")
    public static <T> T compute(Object cacheKey, GeneratorSupport<?> generator) {
      return (T) Cache.mappings.get(cacheKey, generator);
    }

    private static final MapCache<Object, Accessor, GeneratorSupport<?>> mappings = new MapCache<>() {
      @Override
      protected Accessor createValue(Object key, GeneratorSupport<?> generator) {
        return generator.create();
      }
    };
  }

}
