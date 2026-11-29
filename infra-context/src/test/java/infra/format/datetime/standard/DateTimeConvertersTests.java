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

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.Calendar;
import java.util.GregorianCalendar;
import java.util.Locale;
import java.util.TimeZone;

import infra.core.conversion.support.GenericConversionService;

import static org.assertj.core.api.Assertions.assertThat;

class DateTimeConvertersTests {

  private static final ZonedDateTime SAMPLE = ZonedDateTime.of(
          2026, 7, 4, 1, 2, 3, 456_000_000, ZoneId.of("Asia/Tokyo"));

  private final GenericConversionService service = new GenericConversionService();

  @BeforeEach
  void registerConverters() {
    DateTimeConverters.registerConverters(service);
  }

  @Test
  void extractsLocalFieldsWithoutNormalizingTheTimeZone() {
    for (Object source : new Object[] { SAMPLE, SAMPLE.toOffsetDateTime(), SAMPLE.toLocalDateTime() }) {
      assertThat(service.convert(source, LocalDate.class)).isEqualTo(SAMPLE.toLocalDate());
      assertThat(service.convert(source, LocalTime.class)).isEqualTo(SAMPLE.toLocalTime());
      assertThat(service.convert(source, LocalDateTime.class)).isEqualTo(SAMPLE.toLocalDateTime());
    }
  }

  @Test
  void preservesTheInstantWhenChangingTheRepresentation() {
    OffsetDateTime offset = SAMPLE.toOffsetDateTime();
    Instant instant = SAMPLE.toInstant();
    assertThat(service.convert(SAMPLE, OffsetDateTime.class)).isEqualTo(offset);
    assertThat(service.convert(SAMPLE, Instant.class)).isEqualTo(instant);
    assertThat(service.convert(offset, ZonedDateTime.class)).isEqualTo(offset.toZonedDateTime());
    assertThat(service.convert(offset, Instant.class)).isEqualTo(instant);
    assertThat(service.convert(instant, Long.class)).isEqualTo(instant.toEpochMilli());
    assertThat(service.convert(instant.toEpochMilli(), Instant.class)).isEqualTo(instant);
  }

  @Test
  void retainsTheTimeZoneOfGregorianAndNonGregorianCalendars() {
    Calendar japanese = Calendar.getInstance(TimeZone.getTimeZone(SAMPLE.getZone()),
            Locale.forLanguageTag("ja-JP-u-ca-japanese"));
    japanese.setTimeInMillis(SAMPLE.toInstant().toEpochMilli());
    assertThat(japanese).isNotInstanceOf(GregorianCalendar.class);

    for (Calendar source : new Calendar[] { GregorianCalendar.from(SAMPLE), japanese }) {
      assertThat(service.convert(source, ZonedDateTime.class)).isEqualTo(SAMPLE);
      assertThat(service.convert(source, OffsetDateTime.class)).isEqualTo(SAMPLE.toOffsetDateTime());
      assertThat(service.convert(source, Instant.class)).isEqualTo(SAMPLE.toInstant());
      assertThat(service.convert(source, LocalDateTime.class)).isEqualTo(SAMPLE.toLocalDateTime());
      assertThat(service.convert(source, LocalDate.class)).isEqualTo(SAMPLE.toLocalDate());
      assertThat(service.convert(source, LocalTime.class)).isEqualTo(SAMPLE.toLocalTime());
    }
  }

}
