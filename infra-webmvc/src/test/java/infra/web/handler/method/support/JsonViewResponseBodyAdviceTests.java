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

package infra.web.handler.method.support;

import com.fasterxml.jackson.annotation.JsonView;

import org.junit.jupiter.api.Test;

import infra.core.MethodParameter;
import infra.http.MediaType;
import infra.http.converter.StringHttpMessageConverter;
import infra.http.converter.json.JacksonJsonHttpMessageConverter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class JsonViewResponseBodyAdviceTests {

  private final JsonViewResponseBodyAdvice advice = new JsonViewResponseBodyAdvice();

  private final JacksonJsonHttpMessageConverter jackson = new JacksonJsonHttpMessageConverter();

  @Test
  void supportsOnlyAnnotatedMethodsWithJackson() throws Exception {
    MethodParameter annotated = returnType("singleView");

    assertThat(advice.supports("body", annotated, jackson)).isTrue();
    assertThat(advice.supports("body", returnType("noView"), jackson)).isFalse();
    assertThat(advice.supports("body", null, jackson)).isFalse();
    assertThat(advice.supports("body", annotated, new StringHttpMessageConverter())).isFalse();
  }

  @Test
  void exposesTheViewAsAWriteHintAndOmitsHintsWithoutAReturnType() throws Exception {
    assertThat(advice.determineWriteHints("body", returnType("singleView"), MediaType.APPLICATION_JSON, jackson))
            .hasSize(1).containsEntry(JsonView.class.getName(), PublicView.class);
    assertThat(advice.determineWriteHints("body", null, MediaType.APPLICATION_JSON, jackson)).isNull();
  }

  @Test
  void rejectsMultipleViews() throws Exception {
    MethodParameter returnType = returnType("multipleViews");

    assertThatIllegalArgumentException()
            .isThrownBy(() -> advice.determineWriteHints("body", returnType, MediaType.APPLICATION_JSON, jackson))
            .withMessageContaining("exactly 1 class argument");
  }

  private MethodParameter returnType(String methodName) throws NoSuchMethodException {
    return MethodParameter.forExecutable(getClass().getDeclaredMethod(methodName), -1);
  }

  @JsonView(PublicView.class)
  String singleView() {
    return "body";
  }

  @JsonView({ PublicView.class, InternalView.class })
  String multipleViews() {
    return "body";
  }

  String noView() {
    return "body";
  }

  interface PublicView {
  }

  interface InternalView {
  }

}
