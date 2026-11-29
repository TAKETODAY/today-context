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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Stream;

import infra.expression.spel.standard.SpelExpression;
import infra.expression.spel.standard.SpelExpressionParser;
import infra.expression.spel.support.StandardEvaluationContext;

import static org.assertj.core.api.Assertions.assertThat;

class ComparisonOperatorTests {

  private final SpelExpressionParser parser = new SpelExpressionParser();

  @ParameterizedTest
  @MethodSource("operands")
  void comparisonsPreserveOrderingAndEquality(Object lower, Object higher) {
    var context = new StandardEvaluationContext();
    context.setVariable("lower", lower);
    context.setVariable("higher", higher);

    assertThat(this.parser.parseExpression("#higher >= #lower").getValue(context)).isEqualTo(true);
    assertThat(this.parser.parseExpression("#lower >= #higher").getValue(context)).isEqualTo(false);
    assertThat(this.parser.parseExpression("#lower >= #lower").getValue(context)).isEqualTo(true);
    assertThat(this.parser.parseExpression("#lower <= #higher").getValue(context)).isEqualTo(true);
    assertThat(this.parser.parseExpression("#higher <= #lower").getValue(context)).isEqualTo(false);
    assertThat(this.parser.parseExpression("#lower <= #lower").getValue(context)).isEqualTo(true);
    assertThat(this.parser.parseExpression("#higher > #lower").getValue(context)).isEqualTo(true);
    assertThat(this.parser.parseExpression("#lower > #higher").getValue(context)).isEqualTo(false);
    assertThat(this.parser.parseExpression("#lower > #lower").getValue(context)).isEqualTo(false);
  }

  static Stream<Arguments> operands() {
    return Stream.of(Arguments.of((byte) 1, (byte) 2), Arguments.of((short) 1, (short) 2),
            Arguments.of(1, 2), Arguments.of(1L, 2L), Arguments.of(1.0f, 2.0f), Arguments.of(1.0, 2.0),
            Arguments.of(new BigInteger("9007199254740992"), new BigInteger("9007199254740993")),
            Arguments.of(new BigDecimal("0.10000000000000001"), new BigDecimal("0.10000000000000002")),
            Arguments.of(new AtomicInteger(1), new AtomicInteger(2)), Arguments.of("a", "b"));
  }

  @ParameterizedTest
  @ValueSource(strings = { "2 >= 2", "1 <= 2", "2 > 1" })
  void compiledComparisonsHaveTheSameResult(String text) {
    var expression = (SpelExpression) this.parser.parseExpression(text);
    assertThat(expression.getValue()).isEqualTo(true);
    assertThat(expression.compileExpression()).isTrue();
    assertThat(expression.getValue()).isEqualTo(true);
  }

}
