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

package infra.format.datetime.standard;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import java.text.ParseException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.MonthDay;
import java.time.OffsetDateTime;
import java.time.OffsetTime;
import java.time.YearMonth;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeFormatterBuilder;
import java.time.format.DateTimeParseException;
import java.time.temporal.TemporalAccessor;
import java.util.Locale;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class TemporalAccessorParserTests {

  @ParameterizedTest
  @MethodSource("temporalValues")
  void parsesWithTheConfiguredFormatterOrFallsBackToIso(String text, TemporalAccessor value, DateTimeFormatter iso) throws ParseException {
    var prefixed = new DateTimeFormatterBuilder().appendLiteral("Date: ").append(iso).toFormatter(Locale.ROOT);
    var parser = new TemporalAccessorParser(value.getClass(), prefixed);

    assertThat(parser.parse("Date: " + text, Locale.ROOT)).isEqualTo(value);
    assertThat(parser.parse(text, Locale.ROOT)).isEqualTo(value);
  }

  static Stream<Arguments> temporalValues() {
    return Stream.of(
            Arguments.of("2026-11-29T12:00:00Z", Instant.parse("2026-11-29T12:00:00Z"), DateTimeFormatter.ISO_INSTANT),
            Arguments.of("2026-11-29T12:00+01:00[Europe/Paris]", ZonedDateTime.parse("2026-11-29T12:00+01:00[Europe/Paris]"), DateTimeFormatter.ISO_ZONED_DATE_TIME),
            Arguments.of("2026-11-29T12:00+01:00", OffsetDateTime.parse("2026-11-29T12:00+01:00"), DateTimeFormatter.ISO_OFFSET_DATE_TIME),
            Arguments.of("12:00+01:00", OffsetTime.parse("12:00+01:00"), DateTimeFormatter.ISO_OFFSET_TIME),
            Arguments.of("2026-11", YearMonth.of(2026, 11), DateTimeFormatter.ofPattern("uuuu-MM", Locale.ROOT)),
            Arguments.of("--11-29", MonthDay.of(11, 29), DateTimeFormatter.ofPattern("'--'MM-dd", Locale.ROOT)));
  }

  @Test
  void retainsTheOriginalParseFailureWithoutASource() {
    var parser = new TemporalAccessorParser(LocalDate.class, DateTimeFormatter.ISO_LOCAL_DATE);
    assertThatExceptionOfType(DateTimeParseException.class)
            .isThrownBy(() -> parser.parse("invalid", Locale.ROOT))
            .satisfies(error -> assertThat(error.getParsedString()).isEqualTo("invalid"));
  }

}
