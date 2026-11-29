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

package infra.test.app.json;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;
import java.util.function.Supplier;

import infra.core.ResolvableType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

/**
 * Tests for {@link GsonTester}.
 *
 * @author Phillip Webb
 */
class GsonTesterTests extends AbstractJsonMarshalTesterTests {

  @Test
  void readsGenericValuesWithTestersInitializedByASupplier() throws IOException {
    var fields = new InitFieldsTestClass();
    var existing = fields.testSet;
    Supplier<Gson> gson = Gson::new;

    GsonTester.initFields(fields, gson);

    assertThat(fields.testSet).isSameAs(existing);
    assertThat(fields.test).isNotNull();
    assertThat(fields.test.parseObject("[{}]")).singleElement().isInstanceOf(ExampleObject.class);
  }

  @Test
  void subclassCanInitializeATesterWithASuppliedGson() throws IOException {
    var tester = new StringGsonTester(new Gson());
    assertThatIllegalStateException().isThrownBy(() -> tester.parseObject("\"sample\""))
            .withMessageContaining("Uninitialized JsonMarshalTester");

    tester.initialize(getClass(), ResolvableType.forClass(String.class));

    assertThat(tester.parseObject("\"sample\"")).isEqualTo("sample");
  }

  private static final class StringGsonTester extends GsonTester<String> {

    StringGsonTester(Gson gson) {
      super(gson);
    }
  }

  @Test
  @SuppressWarnings("NullAway")
    // Test null check
  void initFieldsWhenTestIsNullShouldThrowException() {
    assertThatIllegalArgumentException().isThrownBy(() -> GsonTester.initFields(null, new GsonBuilder().create()))
            .withMessageContaining("'testInstance' is required");
  }

  @Test
  @SuppressWarnings("NullAway")
    // Test null check
  void initFieldsWhenMarshallerIsNullShouldThrowException() {
    assertThatIllegalArgumentException()
            .isThrownBy(() -> GsonTester.initFields(new InitFieldsTestClass(), (Gson) null))
            .withMessageContaining("'marshaller' is required");
  }

  @Test
  void initFieldsShouldSetNullFields() {
    InitFieldsTestClass test = new InitFieldsTestClass();
    assertThat(test.test).isNull();
    assertThat(test.base).isNull();
    GsonTester.initFields(test, new GsonBuilder().create());
    assertThat(test.test).isNotNull();
    assertThat(test.base).isNotNull();
    ResolvableType type = test.test.getType();
    assertThat(type).isNotNull();
    assertThat(type.resolve()).isEqualTo(List.class);
    assertThat(type.resolveGeneric()).isEqualTo(ExampleObject.class);
  }

  @Override
  protected AbstractJsonMarshalTester<Object> createTester(Class<?> resourceLoadClass, ResolvableType type) {
    return new GsonTester<>(resourceLoadClass, type, new GsonBuilder().create());
  }

  abstract static class InitFieldsBaseClass {

    public @Nullable GsonTester<ExampleObject> base;

    public GsonTester<ExampleObject> baseSet = new GsonTester<>(InitFieldsBaseClass.class,
            ResolvableType.forClass(ExampleObject.class), new GsonBuilder().create());

  }

  static class InitFieldsTestClass extends InitFieldsBaseClass {

    public @Nullable GsonTester<List<ExampleObject>> test;

    public GsonTester<ExampleObject> testSet = new GsonTester<>(InitFieldsBaseClass.class,
            ResolvableType.forClass(ExampleObject.class), new GsonBuilder().create());

  }

}
