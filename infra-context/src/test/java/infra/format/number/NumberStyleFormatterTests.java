/*
 * Copyright 2002-present the original author or authors.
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

package infra.format.number;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.text.NumberFormat;
import java.text.ParseException;
import java.util.Locale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.mockStatic;

/**
 * @author Keith Donald
 */
public class NumberStyleFormatterTests {

  private final NumberStyleFormatter formatter = new NumberStyleFormatter();

  @Test
  public void formatValue() {
    assertThat(formatter.print(new BigDecimal("23.56"), Locale.US)).isEqualTo("23.56");
  }

  @Test
  public void parseValue() throws ParseException {
    assertThat(formatter.parse("23.56", Locale.US)).isEqualTo(new BigDecimal("23.56"));
  }

  @Test
  public void parseBogusValue() throws ParseException {
    assertThatExceptionOfType(ParseException.class).isThrownBy(() ->
            formatter.parse("bogus", Locale.US));
  }

  @Test
  public void parsePercentValueNotLenientFailure() throws ParseException {
    assertThatExceptionOfType(ParseException.class).isThrownBy(() ->
            formatter.parse("23.56bogus", Locale.US));
  }

  @Test
  void appliesPatternsFromTheConstructorAndSetterUsingTheRequestedLocale() throws ParseException {
    var patterned = new NumberStyleFormatter("#,##0.00");
    assertThat(patterned.print(new BigDecimal("1234.5"), Locale.GERMANY)).isEqualTo("1.234,50");
    assertThat(patterned.parse("1.234,50", Locale.GERMANY)).isEqualTo(new BigDecimal("1234.50"));

    patterned.setPattern("0.000");
    assertThat(patterned.print(new BigDecimal("1234.5"), Locale.GERMANY)).isEqualTo("1234,500");
  }

  @Test
  void acceptsAProviderSpecificNumberFormatOnlyWithoutAPattern() {
    var providerFormat = mock(NumberFormat.class);
    try (var formats = mockStatic(NumberFormat.class)) {
      formats.when(() -> NumberFormat.getInstance(Locale.US)).thenReturn(providerFormat);

      assertThat(formatter.getNumberFormat(Locale.US)).isSameAs(providerFormat);
      formatter.setPattern("0.00");
      assertThatIllegalStateException().isThrownBy(() -> formatter.getNumberFormat(Locale.US))
              .withMessageContaining("Cannot support pattern for non-DecimalFormat");
    }
  }

}
