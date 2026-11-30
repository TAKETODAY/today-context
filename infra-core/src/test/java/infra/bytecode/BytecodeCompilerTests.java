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

package infra.bytecode;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.security.ProtectionDomain;
import java.util.concurrent.atomic.AtomicReference;

import infra.bytecode.core.CodeGenerationException;
import infra.core.SmartClassLoader;
import infra.util.InfraStrategies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class BytecodeCompilerTests {

  @Test
  void compilesNextToANeighborAndNotifiesClassHandlers() throws Exception {
    String name = getClass().getPackageName() + ".CompilerGeneratedNeighbor";
    byte[] bytes = emptyClass(name);
    ClassLoader loader = getClass().getClassLoader();
    AtomicReference<byte[]> generated = new AtomicReference<>();
    AtomicReference<Class<?>> loaded = new AtomicReference<>();
    BytecodeCompiler.setGeneratedClassHandler((className, content) -> {
      if (name.equals(className)) {
        generated.set(content);
      }
    });
    BytecodeCompiler.setLoadedClassHandler(type -> {
      if (name.equals(type.getName())) {
        loaded.set(type);
      }
    });
    try {
      Class<?> compiled = BytecodeCompiler.compile(name, getClass(), loader, null, bytes);
      assertThat(compiled.getClassLoader()).isSameAs(loader);
      assertThat(generated.get()).containsExactly(bytes);
      assertThat(BytecodeCompiler.loadClass(name, loader)).isSameAs(compiled);
      assertThat(loaded.get()).isSameAs(compiled);
    }
    finally {
      BytecodeCompiler.setGeneratedClassHandler(null);
      BytecodeCompiler.setLoadedClassHandler(null);
    }
  }

  @Test
  void usesTheSmartClassLoaderWithTheSuppliedProtectionDomain() {
    String name = "example.CompilerGenerated";
    var loader = new DefiningClassLoader(getClass().getClassLoader());
    ProtectionDomain domain = new ProtectionDomain(null, null);

    Class<?> compiled = BytecodeCompiler.compile(name, null, loader, domain, emptyClass(name));

    assertThat(compiled.getClassLoader()).isSameAs(loader);
    assertThat(compiled.getProtectionDomain()).isSameAs(domain);
  }

  @Test
  void reportsInvalidBytecodeFromTheClassLoader() {
    String name = "example.CompilerMalformed";
    ClassLoader loader = new ClassLoader(getClass().getClassLoader()) { };

    assertThatExceptionOfType(CodeGenerationException.class)
            .isThrownBy(() -> BytecodeCompiler.compile(name, null, loader, null, new byte[0]))
            .withCauseInstanceOf(ClassFormatError.class);
  }

  @Test
  void reportsWhenTheNeighborsModuleDoesNotOpenItsPackage() {
    String name = "java.sql.CompilerGenerated";
    Class<?> neighbor = java.sql.Driver.class;

    assertThatExceptionOfType(CodeGenerationException.class)
            .isThrownBy(() -> BytecodeCompiler.compile(name, neighbor, neighbor.getClassLoader(), null, emptyClass(name)))
            .withMessageContaining(name)
            .withCauseInstanceOf(IllegalAccessException.class);
  }

  @Test
  void reportsWhenTheDefinedClassDoesNotMatchTheRequestedName() {
    String name = getClass().getPackageName() + ".RequestedClass";
    byte[] bytes = emptyClass(getClass().getPackageName() + ".DifferentClassInBytecode");

    assertThatExceptionOfType(CodeGenerationException.class)
            .isThrownBy(() -> BytecodeCompiler.compile(name, getClass(), getClass().getClassLoader(), null, bytes))
            .withMessageContaining(name)
            .withCauseInstanceOf(ClassNotFoundException.class);
  }

  @Test
  void fallsBackToTheTargetLoaderForBytecodeOutsideTheNeighborsPackage() {
    String name = "example.CompilerGeneratedOutsideNeighborPackage";
    ClassLoader loader = getClass().getClassLoader();

    Class<?> compiled = BytecodeCompiler.compile(name, getClass(), loader, null, emptyClass(name));

    assertThat(compiled.getName()).isEqualTo(name);
    assertThat(compiled.getClassLoader()).isSameAs(loader);
  }

  @Test
  void fallsBackWhenASmartClassLoaderDoesNotSupportPublicDefinition() {
    String name = "example.CompilerGeneratedFallback";
    var loader = new UnsupportedDefiningClassLoader(getClass().getClassLoader());

    Class<?> compiled = BytecodeCompiler.compile(name, null, loader, null, emptyClass(name));

    assertThat(compiled.getClassLoader()).isSameAs(loader);
  }

  @Test
  void rotatesTheChildLoaderAfterTheConfiguredNumberOfDefinitions() {
    int limit = InfraStrategies.getInt("infra.bytecode.classes.defined.limit", 100);
    ClassLoader parent = getClass().getClassLoader();
    BytecodeCompiler compiler = new BytecodeCompiler(parent) { };
    String firstName = "example.ChildClass0";
    ClassLoader first = compiler.loadClass(firstName, emptyClass(firstName)).getClassLoader();
    for (int i = 1; i < limit; i++) {
      String name = "example.ChildClass" + i;
      assertThat(compiler.loadClass(name, emptyClass(name)).getClassLoader()).isSameAs(first);
    }

    String nextName = "example.NextChildClass";
    ClassLoader replacement = compiler.loadClass(nextName, emptyClass(nextName)).getClassLoader();

    assertThat(replacement).isNotSameAs(first);
    assertThat(replacement.getParent()).isSameAs(parent);
  }

  private static byte[] emptyClass(String name) {
    ClassWriter writer = new ClassWriter(0);
    writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC | Opcodes.ACC_SUPER, name.replace('.', '/'),
            null, "java/lang/Object", null);
    writer.visitEnd();
    return writer.toByteArray();
  }

  private static class DefiningClassLoader extends ClassLoader implements SmartClassLoader {

    DefiningClassLoader(ClassLoader parent) {
      super(parent);
    }

    @Override
    public Class<?> publicDefineClass(String name, byte[] bytes, @Nullable ProtectionDomain domain) {
      return defineClass(name, bytes, 0, bytes.length, domain);
    }

  }

  private static class UnsupportedDefiningClassLoader extends ClassLoader implements SmartClassLoader {

    UnsupportedDefiningClassLoader(ClassLoader parent) {
      super(parent);
    }

  }

}
