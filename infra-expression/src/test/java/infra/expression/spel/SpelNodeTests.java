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

package infra.expression.spel;

import org.junit.jupiter.api.Test;

import infra.bytecode.MethodVisitor;
import infra.expression.spel.ast.Identifier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class SpelNodeTests {

  @Test
  void identifierDoesNotSupportBytecodeGeneration() {
    SpelNode node = new Identifier("name", 0, 4);
    MethodVisitor visitor = mock(MethodVisitor.class);
    CodeFlow flow = mock(CodeFlow.class);

    assertThat(node.isCompilable()).isFalse();
    assertThatIllegalStateException().isThrownBy(() -> node.generateCode(visitor, flow))
            .withMessageContaining("does not support bytecode generation");
    verifyNoInteractions(visitor, flow);
  }

}
