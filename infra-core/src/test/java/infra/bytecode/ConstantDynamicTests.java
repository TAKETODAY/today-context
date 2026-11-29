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

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ConstantDynamicTests {

  private final Handle bootstrap = new Handle(Opcodes.H_INVOKESTATIC,
          "java/lang/invoke/ConstantBootstraps", "explicitCast",
          "(Ljava/lang/invoke/MethodHandles$Lookup;Ljava/lang/String;Ljava/lang/Class;Ljava/lang/Object;)Ljava/lang/Object;",
          false);

  @Test
  void preservesMetadataWhenWritingAndReadingADynamicConstant() {
    var constant = new ConstantDynamic("answer", "J", bootstrap, 42L);
    var writer = new ClassWriter(0);
    writer.visit(Opcodes.V17, Opcodes.ACC_PUBLIC, "example/Sample", null, "java/lang/Object", null);
    int index = writer.newConst(constant);
    writer.visitEnd();

    var reader = new ClassReader(writer.toByteArray());
    assertThat(reader.readConst(index, new char[reader.getMaxStringLength()]))
            .isInstanceOfSatisfying(ConstantDynamic.class, decoded -> {
              assertThat(decoded.getName()).isEqualTo("answer");
              assertThat(decoded.getDescriptor()).isEqualTo("J");
              assertThat(decoded.getBootstrapMethod()).isEqualTo(bootstrap);
              assertThat(decoded.getBootstrapMethodArgumentCount()).isOne();
              assertThat(decoded.getBootstrapMethodArgument(0)).isEqualTo(42L);
              assertThat(decoded.getSize()).isEqualTo(2);
              assertThat(decoded).isEqualTo(constant).hasSameHashCodeAs(constant);
              assertThat(decoded.toString()).contains("answer : J", bootstrap.toString(), "[42]");
            });
  }

  @Test
  void distinguishesDifferentConstantsAndReportsTheirStackSizes() {
    var constant = new ConstantDynamic("answer", "I", bootstrap, 42);
    assertThat(constant.getSize()).isOne();
    assertThat(new ConstantDynamic("answer", "D", bootstrap, 42.0).getSize()).isEqualTo(2);
    assertThat(constant.equals(constant)).isTrue();
    assertThat(constant).isNotEqualTo("answer")
            .isNotEqualTo(new ConstantDynamic("other", "I", bootstrap, 42))
            .isNotEqualTo(new ConstantDynamic("answer", "J", bootstrap, 42))
            .isNotEqualTo(new ConstantDynamic("answer", "I", bootstrap, 43));
  }

}
