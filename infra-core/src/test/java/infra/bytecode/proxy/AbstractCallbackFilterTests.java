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

package infra.bytecode.proxy;

import org.junit.jupiter.api.Test;

import java.lang.reflect.Method;
import java.util.function.Function;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class AbstractCallbackFilterTests {

  @Test
  void dispatchesMethodsWithTheSameCallbackToTheSameIndex() throws NoSuchMethodException {
    var filter = filter(method -> NoOp.INSTANCE);
    var equivalent = filter(method -> NoOp.INSTANCE);
    int first = filter.accept(Service.class.getMethod("first"));
    int second = filter.accept(Service.class.getMethod("second"));

    assertThat(first).isEqualTo(second);
    assertThat(filter.getCallbacks()[first]).isSameAs(NoOp.INSTANCE);
    assertThat(filter).isEqualTo(equivalent).hasSameHashCodeAs(equivalent);
  }

  @Test
  void rejectsMissingInvalidOrMixedCallbackRepresentations() {
    assertThatIllegalStateException().isThrownBy(() -> filter(method -> null))
            .withMessageContaining("cannot return null");
    assertThatIllegalStateException().isThrownBy(() -> filter(method -> "invalid"))
            .withMessageContaining("must return a Callback or a Class");
    assertThatIllegalStateException().isThrownBy(() -> filter(method -> method.getName().equals("first") ? NoOp.INSTANCE : NoOp.class))
            .withMessageContaining("consistently");
    assertThatIllegalStateException().isThrownBy(() -> filter(method -> NoOp.class).getCallbacks())
            .withMessageContaining("returned classes, not callbacks");
  }

  private static AbstractCallbackFilter filter(Function<Method, Object> callbacks) {
    return new AbstractCallbackFilter(Object.class, new Class<?>[] { Service.class }) {
      @Override
      protected Object getCallback(Method method) {
        return callbacks.apply(method);
      }
    };
  }

  interface Service {

    void first();

    void second();

  }

}
