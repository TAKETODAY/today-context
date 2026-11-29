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

package infra.bytecode.core;

import org.junit.jupiter.api.Test;

import infra.bytecode.Type;

import static org.assertj.core.api.Assertions.assertThat;

class ClassInfoTests {

  @Test
  void describesTheTypeHierarchyAndDeclaredModifiers() {
    var info = ClassInfo.from(Task.class);

    assertThat(info.getType()).isEqualTo(Type.forClass(Task.class));
    assertThat(info.getSuperType()).isEqualTo(Type.forClass(Object.class));
    assertThat(info.getInterfaces()).containsExactly(Type.forClass(Runnable.class));
    assertThat(info.getModifiers()).isEqualTo(Task.class.getModifiers());
    assertThat(info).hasToString(Task.class.getName());
    assertThat(ClassInfo.from(Runnable.class).getSuperType()).isNull();
  }

  private abstract static class Task implements Runnable { }
}
