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

package infra.validation.method;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

import infra.context.MessageSourceResolvable;
import infra.context.support.DefaultMessageSourceResolvable;
import infra.core.MethodParameter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ParameterValidationResultTests {

  private final MessageSourceResolvable error = new DefaultMessageSourceResolvable("NotBlank");

  @Test
  void retainsAnErrorSnapshotAndUnwrapsTheOriginalSource() throws Exception {
    var errors = new ArrayList<>(List.of(error));
    MethodParameter parameter = parameter(List.class);
    List<String> arguments = List.of("valid", " ");
    Object source = new Object();
    var result = new ParameterValidationResult(parameter, arguments.get(1), errors, arguments, 1, null,
            (candidate, type) -> {
              assertThat(candidate).isSameAs(error);
              assertThat(type).isSameAs(Object.class);
              return source;
            });
    errors.clear();

    assertThat(result.getMethodParameter()).isSameAs(parameter);
    assertThat(result.getArgument()).isEqualTo(" ");
    assertThat(result.getContainer()).isSameAs(arguments);
    assertThat(result.getContainerIndex()).isEqualTo(1);
    assertThat(result.getContainerKey()).isNull();
    assertThat(result.getResolvableErrors()).containsExactly(error);
    assertThatThrownBy(() -> result.getResolvableErrors().clear()).isInstanceOf(UnsupportedOperationException.class);
    assertThat(result.unwrap(error, Object.class)).isSameAs(source);
    assertThat(result.toString()).contains("containerIndex[1]", "NotBlank").doesNotContain("containerKey");
  }

  @Test
  void describesMapKeyAndKeepsIdentityForIndependentResults() throws Exception {
    MethodParameter parameter = parameter(Map.class);
    Map<String, String> arguments = Map.of("id", "");
    var result = new ParameterValidationResult(parameter, "", List.of(error), arguments, null, "id", (e, t) -> e);
    var another = new ParameterValidationResult(parameter, "", List.of(error), arguments, null, "id", (e, t) -> e);

    assertThat(result.getContainerIndex()).isNull();
    assertThat(result.getContainerKey()).isEqualTo("id");
    assertThat(result.toString()).contains("containerKey['id']").doesNotContain("containerIndex");
    assertThat(result.equals(result)).isTrue();
    assertThat(result).isNotEqualTo(another);
    var results = new HashSet<ParameterValidationResult>();
    assertThat(results.add(result)).isTrue();
    assertThat(results).containsExactly(result);
  }

  @Test
  void requiresAtLeastOneError() throws Exception {
    MethodParameter parameter = parameter(List.class);

    assertThatIllegalArgumentException()
            .isThrownBy(() -> new ParameterValidationResult(parameter, null, List.of(), null, null, null, (e, t) -> e))
            .withMessage("`resolvableErrors` must not be empty");
  }

  private static MethodParameter parameter(Class<?> parameterType) throws NoSuchMethodException {
    return MethodParameter.forExecutable(Target.class.getDeclaredMethod("accept", parameterType), 0);
  }

  static class Target {

    void accept(List<String> values) {
    }

    void accept(Map<String, String> values) {
    }

  }

}
