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

package infra.expression.common;

import org.junit.jupiter.api.Test;

import infra.expression.EvaluationException;
import infra.expression.TypedValue;
import infra.expression.spel.support.StandardEvaluationContext;
import infra.expression.spel.support.StandardTypeConverter;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;

class ExpressionUtilsTests {

  @Test
  void convertsThroughTheContextAndPreservesAssignableValuesWithoutOne() {
    var text = new TypedValue("42");

    assertThat(ExpressionUtils.<Object>convertTypedValue(null, text, null)).isSameAs(text.getValue());
    assertThat(ExpressionUtils.convertTypedValue(null, text, CharSequence.class)).isSameAs(text.getValue());
    assertThat(ExpressionUtils.convertTypedValue(new StandardEvaluationContext(), text, Integer.class)).isEqualTo(42);
    assertThatExceptionOfType(EvaluationException.class)
            .isThrownBy(() -> ExpressionUtils.convertTypedValue(null, text, Integer.class))
            .withMessageContaining("java.lang.Integer");
  }

  @Test
  void convertsTypedValuesToPrimitives() {
    var converter = new StandardTypeConverter();
    var number = new TypedValue("42");

    assertThat(ExpressionUtils.toInt(converter, number)).isEqualTo(42);
    assertThat(ExpressionUtils.toLong(converter, number)).isEqualTo(42L);
    assertThat(ExpressionUtils.toShort(converter, number)).isEqualTo((short) 42);
    assertThat(ExpressionUtils.toByte(converter, number)).isEqualTo((byte) 42);
    assertThat(ExpressionUtils.toFloat(converter, number)).isEqualTo(42.0f);
    assertThat(ExpressionUtils.toDouble(converter, number)).isEqualTo(42.0);
    assertThat(ExpressionUtils.toChar(converter, new TypedValue("x"))).isEqualTo('x');
    assertThat(ExpressionUtils.toBoolean(converter, new TypedValue("true"))).isTrue();
  }

  @Test
  void rejectsNullResultsForPrimitiveConversion() {
    assertThatIllegalStateException().isThrownBy(() -> ExpressionUtils.toInt(new StandardTypeConverter(), TypedValue.NULL))
            .withMessageContaining("Null conversion result");
  }
}
