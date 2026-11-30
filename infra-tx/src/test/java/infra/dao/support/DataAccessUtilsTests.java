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

package infra.dao.support;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collection;
import java.util.Date;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.stream.Stream;

import infra.dao.EmptyResultDataAccessException;
import infra.dao.IncorrectResultSizeDataAccessException;
import infra.dao.InvalidDataAccessApiUsageException;
import infra.dao.TypeMismatchDataAccessException;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

/**
 * @author Juergen Hoeller
 * @since 1.0
 */
public class DataAccessUtilsTests {

  @Test
  void withEmptyCollection() {
    Collection<String> col = new HashSet<>();

    assertThat(DataAccessUtils.uniqueResult(col)).isNull();

    assertThat(DataAccessUtils.singleResult(col)).isNull();
    assertThat(DataAccessUtils.singleResult(col.stream())).isNull();
    assertThat(DataAccessUtils.singleResult(col.iterator())).isNull();
    assertThat(DataAccessUtils.optionalResult(col)).isEmpty();
    assertThat(DataAccessUtils.optionalResult(col.stream())).isEmpty();
    assertThat(DataAccessUtils.optionalResult(col.iterator())).isEmpty();

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredSingleResult(col))
            .satisfies(sizeRequirements(1, 0));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredUniqueResult(col))
            .satisfies(sizeRequirements(1, 0));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.objectResult(col, String.class))
            .satisfies(sizeRequirements(1, 0));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.intResult(col))
            .satisfies(sizeRequirements(1, 0));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.longResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void withTooLargeCollection() {
    Collection<String> col = new HashSet<>(2);
    col.add("test1");
    col.add("test2");

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.uniqueResult(col))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredUniqueResult(col))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.objectResult(col, String.class))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.intResult(col))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.longResult(col))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredSingleResult(col))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.singleResult(col))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.singleResult(col.stream()))
            .satisfies(sizeRequirements(1));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.singleResult(col.iterator()))
            .satisfies(sizeRequirements(1));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.optionalResult(col))
            .satisfies(sizeRequirements(1, 2));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.optionalResult(col.stream()))
            .satisfies(sizeRequirements(1));

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.optionalResult(col.iterator()))
            .satisfies(sizeRequirements(1));
  }

  @Test
  void withNullValueInCollection() {
    Collection<String> col = new HashSet<>();
    col.add(null);

    assertThat(DataAccessUtils.uniqueResult(col)).isNull();

    assertThat(DataAccessUtils.singleResult(col)).isNull();
    assertThat(DataAccessUtils.singleResult(col.stream())).isNull();
    assertThat(DataAccessUtils.singleResult(col.iterator())).isNull();
    assertThat(DataAccessUtils.optionalResult(col)).isEmpty();
    assertThat(DataAccessUtils.optionalResult(col.stream())).isEmpty();
    assertThat(DataAccessUtils.optionalResult(col.iterator())).isEmpty();

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredSingleResult(col));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredUniqueResult(col));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.objectResult(col, String.class));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.intResult(col));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.longResult(col));
  }

  @Test  // gh-37438
  void optionalResultWithSupertypeTargetType() {
    Collection<String> col = List.of("foo");

    // CharSequence is a supertype of String.
    Optional<CharSequence> fromCollection = DataAccessUtils.optionalResult(col);
    Optional<CharSequence> fromStream = DataAccessUtils.optionalResult(col.stream());
    Optional<CharSequence> fromIterator = DataAccessUtils.optionalResult(col.iterator());

    assertThat(fromCollection).contains("foo");
    assertThat(fromStream).contains("foo");
    assertThat(fromIterator).contains("foo");
  }

  @Test
  void withInteger() {
    Collection<Integer> col = new HashSet<>(1);
    col.add(5);

    assertThat(DataAccessUtils.uniqueResult(col)).isEqualTo(Integer.valueOf(5));
    assertThat(DataAccessUtils.requiredUniqueResult(col)).isEqualTo(Integer.valueOf(5));
    assertThat(DataAccessUtils.objectResult(col, Integer.class)).isEqualTo(Integer.valueOf(5));
    assertThat(DataAccessUtils.objectResult(col, String.class)).isEqualTo("5");
    assertThat(DataAccessUtils.intResult(col)).isEqualTo(5);
    assertThat(DataAccessUtils.longResult(col)).isEqualTo(5);
    assertThat(DataAccessUtils.requiredSingleResult(col)).isEqualTo(Integer.valueOf(5));
    assertThat(DataAccessUtils.singleResult(col)).isEqualTo(5);
    assertThat(DataAccessUtils.singleResult(col.stream())).isEqualTo(5);
    assertThat(DataAccessUtils.singleResult(col.iterator())).isEqualTo(5);
    assertThat(DataAccessUtils.optionalResult(col)).isEqualTo(Optional.of(5));
    assertThat(DataAccessUtils.optionalResult(col.stream())).isEqualTo(Optional.of(5));
    assertThat(DataAccessUtils.optionalResult(col.iterator())).isEqualTo(Optional.of(5));
  }

  @Test
  void withSameIntegerInstanceTwice() {
    Integer i = 5;
    Collection<Integer> col = new ArrayList<>(1);
    col.add(i);
    col.add(i);

    assertThat(DataAccessUtils.uniqueResult(col)).isEqualTo(Integer.valueOf(5));
    assertThat(DataAccessUtils.requiredUniqueResult(col)).isEqualTo(Integer.valueOf(5));
    assertThat(DataAccessUtils.objectResult(col, Integer.class)).isEqualTo(Integer.valueOf(5));
    assertThat(DataAccessUtils.objectResult(col, String.class)).isEqualTo("5");
    assertThat(DataAccessUtils.intResult(col)).isEqualTo(5);
    assertThat(DataAccessUtils.longResult(col)).isEqualTo(5);
  }

  @Test
  void withEquivalentIntegerInstanceTwice() {
    Collection<Integer> col = Arrays.asList(555, 555);

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.uniqueResult(col))
            .satisfies(sizeRequirements(1, 2));
  }

  @Test
  void withLong() {
    Collection<Long> col = new HashSet<>(1);
    col.add(5L);

    assertThat(DataAccessUtils.uniqueResult(col)).isEqualTo(Long.valueOf(5L));
    assertThat(DataAccessUtils.requiredUniqueResult(col)).isEqualTo(Long.valueOf(5L));
    assertThat(DataAccessUtils.objectResult(col, Long.class)).isEqualTo(Long.valueOf(5L));
    assertThat(DataAccessUtils.objectResult(col, String.class)).isEqualTo("5");
    assertThat(DataAccessUtils.intResult(col)).isEqualTo(5);
    assertThat(DataAccessUtils.longResult(col)).isEqualTo(5);
    assertThat(DataAccessUtils.requiredSingleResult(col)).isEqualTo(Long.valueOf(5L));
    assertThat(DataAccessUtils.singleResult(col)).isEqualTo(Long.valueOf(5L));
    assertThat(DataAccessUtils.singleResult(col.stream())).isEqualTo(Long.valueOf(5L));
    assertThat(DataAccessUtils.singleResult(col.iterator())).isEqualTo(Long.valueOf(5L));
    assertThat(DataAccessUtils.optionalResult(col)).isEqualTo(Optional.of(5L));
    assertThat(DataAccessUtils.optionalResult(col.stream())).isEqualTo(Optional.of(5L));
    assertThat(DataAccessUtils.optionalResult(col.iterator())).isEqualTo(Optional.of(5L));
  }

  @Test
  void withString() {
    Collection<String> col = new HashSet<>(1);
    col.add("test1");

    assertThat(DataAccessUtils.uniqueResult(col)).isEqualTo("test1");
    assertThat(DataAccessUtils.requiredUniqueResult(col)).isEqualTo("test1");
    assertThat(DataAccessUtils.objectResult(col, String.class)).isEqualTo("test1");
    assertThat(DataAccessUtils.requiredSingleResult(col)).isEqualTo("test1");
    assertThat(DataAccessUtils.singleResult(col)).isEqualTo("test1");
    assertThat(DataAccessUtils.singleResult(col.stream())).isEqualTo("test1");
    assertThat(DataAccessUtils.singleResult(col.iterator())).isEqualTo("test1");
    assertThat(DataAccessUtils.optionalResult(col)).isEqualTo(Optional.of("test1"));
    assertThat(DataAccessUtils.optionalResult(col.stream())).isEqualTo(Optional.of("test1"));
    assertThat(DataAccessUtils.optionalResult(col.iterator())).isEqualTo(Optional.of("test1"));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.intResult(col));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.longResult(col));
  }

  @Test
  void withDate() {
    Date date = new Date();
    Collection<Date> col = new HashSet<>(1);
    col.add(date);

    assertThat(DataAccessUtils.uniqueResult(col)).isEqualTo(date);
    assertThat(DataAccessUtils.requiredUniqueResult(col)).isEqualTo(date);
    assertThat(DataAccessUtils.objectResult(col, Date.class)).isEqualTo(date);
    assertThat(DataAccessUtils.objectResult(col, String.class)).isEqualTo(date.toString());
    assertThat(DataAccessUtils.requiredSingleResult(col)).isEqualTo(date);
    assertThat(DataAccessUtils.singleResult(col)).isEqualTo(date);
    assertThat(DataAccessUtils.singleResult(col.stream())).isEqualTo(date);
    assertThat(DataAccessUtils.singleResult(col.iterator())).isEqualTo(date);
    assertThat(DataAccessUtils.optionalResult(col)).isEqualTo(Optional.of(date));
    assertThat(DataAccessUtils.optionalResult(col.stream())).isEqualTo(Optional.of(date));
    assertThat(DataAccessUtils.optionalResult(col.iterator())).isEqualTo(Optional.of(date));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.intResult(col));

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.longResult(col));
  }

  @Test
  void exceptionTranslationWithNoTranslation() {
    MapPersistenceExceptionTranslator mpet = new MapPersistenceExceptionTranslator();
    RuntimeException in = new RuntimeException();
    assertThat(DataAccessUtils.translateIfNecessary(in, mpet)).isSameAs(in);
  }

  @Test
  void exceptionTranslationWithTranslation() {
    MapPersistenceExceptionTranslator mpet = new MapPersistenceExceptionTranslator();
    RuntimeException in = new RuntimeException("in");
    InvalidDataAccessApiUsageException out = new InvalidDataAccessApiUsageException("out");
    mpet.addTranslation(in, out);
    assertThat(DataAccessUtils.translateIfNecessary(in, mpet)).isSameAs(out);
  }

  @Test
  void nullableSingleResultWithEmptyCollection() {
    Collection<String> col = new HashSet<>();

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.nullableSingleResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void nullableSingleResultWithSingleNullValue() {
    Collection<String> col = new HashSet<>();
    col.add(null);

    assertThat(DataAccessUtils.nullableSingleResult(col)).isNull();
  }

  @Test
  void nullableSingleResultWithMultipleValues() {
    Collection<String> col = new HashSet<>();
    col.add("value1");
    col.add("value2");

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.nullableSingleResult(col))
            .satisfies(sizeRequirements(1, 2));
  }

  @Test
  void uniqueResultWithSingleValue() {
    Collection<String> col = new HashSet<>();
    col.add("uniqueValue");

    assertThat(DataAccessUtils.uniqueResult(col)).isEqualTo("uniqueValue");
  }

  @Test
  void uniqueResultWithSameInstanceMultipleTimes() {
    String value = "sameInstance";
    Collection<String> col = new ArrayList<>();
    col.add(value);
    col.add(value);

    assertThat(DataAccessUtils.uniqueResult(col)).isEqualTo("sameInstance");
  }

  @Test
  void uniqueResultWithEquivalentButNotSameInstances() {
    Collection<String> col = new ArrayList<>();
    col.add(new String("value"));
    col.add(new String("value")); // equals() == true, but !=

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.uniqueResult(col))
            .satisfies(sizeRequirements(1, 2));
  }

  @Test
  void requiredUniqueResultWithEmptyCollection() {
    Collection<String> col = new HashSet<>();

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredUniqueResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void requiredUniqueResultWithNullValue() {
    Collection<String> col = new HashSet<>();
    col.add(null);

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredUniqueResult(col));
  }

  @Test
  void objectResultWithValidConversionToString() {
    Collection<Integer> col = new HashSet<>();
    col.add(42);

    String result = DataAccessUtils.objectResult(col, String.class);
    assertThat(result).isEqualTo("42");
  }

  @Test
  void objectResultWithInvalidConversion() {
    Collection<String> col = new HashSet<>();
    col.add("notANumber");

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.objectResult(col, Integer.class));
  }

  @Test
  void objectResultWithNoConversionNeeded() {
    Collection<String> col = new HashSet<>();
    col.add("value");

    String result = DataAccessUtils.objectResult(col, String.class);
    assertThat(result).isEqualTo("value");
  }

  @Test
  void translateIfNecessaryWithNullTranslator() {
    RuntimeException ex = new RuntimeException("test");

    assertThatExceptionOfType(IllegalArgumentException.class)
            .isThrownBy(() -> DataAccessUtils.translateIfNecessary(ex, null));
  }

  @Test
  void singleResultWithStreamReturnsNullForEmptyStream() {
    Stream<String> stream = Stream.empty();

    String result = DataAccessUtils.singleResult(stream);
    assertThat(result).isNull();
  }

  @Test
  void singleResultWithStreamReturnsValueForSingleElement() {
    Stream<String> stream = Stream.of("single");

    String result = DataAccessUtils.singleResult(stream);
    assertThat(result).isEqualTo("single");
  }

  @Test
  void singleResultWithStreamThrowsExceptionForMultipleElements() {
    Stream<String> stream = Stream.of("first", "second");

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.singleResult(stream))
            .satisfies(sizeRequirements(1));
  }

  @Test
  void singleResultWithIteratorReturnsNullForEmptyIterator() {
    Iterator<String> iterator = new ArrayList<String>().iterator();

    String result = DataAccessUtils.singleResult(iterator);
    assertThat(result).isNull();
  }

  @Test
  void singleResultWithIteratorReturnsValueForSingleElement() {
    Iterator<String> iterator = List.of("single").iterator();

    String result = DataAccessUtils.singleResult(iterator);
    assertThat(result).isEqualTo("single");
  }

  @Test
  void singleResultWithIteratorThrowsExceptionForMultipleElements() {
    Iterator<String> iterator = List.of("first", "second").iterator();

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.singleResult(iterator))
            .satisfies(sizeRequirements(1));
  }

  @Test
  void optionalResultWithStreamReturnsEmptyForEmptyStream() {
    Stream<String> stream = Stream.empty();

    Optional<String> result = DataAccessUtils.optionalResult(stream);
    assertThat(result).isEmpty();
  }

  @Test
  void optionalResultWithStreamReturnsValueForSingleElement() {
    Stream<String> stream = Stream.of("single");

    Optional<String> result = DataAccessUtils.optionalResult(stream);
    assertThat(result).isEqualTo(Optional.of("single"));
  }

  @Test
  void optionalResultWithStreamThrowsExceptionForMultipleElements() {
    Stream<String> stream = Stream.of("first", "second");

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.optionalResult(stream))
            .satisfies(sizeRequirements(1));
  }

  @Test
  void optionalResultWithIteratorReturnsEmptyForEmptyIterator() {
    Iterator<String> iterator = new ArrayList<String>().iterator();

    Optional<String> result = DataAccessUtils.optionalResult(iterator);
    assertThat(result).isEmpty();
  }

  @Test
  void optionalResultWithIteratorReturnsValueForSingleElement() {
    Iterator<String> iterator = List.of("single").iterator();

    Optional<String> result = DataAccessUtils.optionalResult(iterator);
    assertThat(result).isEqualTo(Optional.of("single"));
  }

  @Test
  void optionalResultWithIteratorThrowsExceptionForMultipleElements() {
    Iterator<String> iterator = List.of("first", "second").iterator();

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.optionalResult(iterator))
            .satisfies(sizeRequirements(1));
  }

  @Test
  void objectResultWithNumberConversionFromDouble() {
    Collection<Double> col = new HashSet<>();
    col.add(42.5);

    Integer result = DataAccessUtils.objectResult(col, Integer.class);
    assertThat(result).isEqualTo(42);
  }

  @Test
  void objectResultWithInvalidTypeConversion() {
    Collection<Date> col = new HashSet<>();
    col.add(new Date());

    assertThatExceptionOfType(TypeMismatchDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.objectResult(col, Integer.class));
  }

  @Test
  void intResultWithValidInteger() {
    Collection<Integer> col = new HashSet<>();
    col.add(42);

    int result = DataAccessUtils.intResult(col);
    assertThat(result).isEqualTo(42);
  }

  @Test
  void intResultWithValidLong() {
    Collection<Long> col = new HashSet<>();
    col.add(42L);

    int result = DataAccessUtils.intResult(col);
    assertThat(result).isEqualTo(42);
  }

  @Test
  void intResultWithEmptyCollection() {
    Collection<Integer> col = new HashSet<>();

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.intResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void intResultWithMultipleValues() {
    Collection<Integer> col = new HashSet<>();
    col.add(42);
    col.add(43);

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.intResult(col))
            .satisfies(sizeRequirements(1, 2));
  }

  @Test
  void longResultWithValidInteger() {
    Collection<Integer> col = new HashSet<>();
    col.add(42);

    long result = DataAccessUtils.longResult(col);
    assertThat(result).isEqualTo(42L);
  }

  @Test
  void longResultWithValidLong() {
    Collection<Long> col = new HashSet<>();
    col.add(42L);

    long result = DataAccessUtils.longResult(col);
    assertThat(result).isEqualTo(42L);
  }

  @Test
  void longResultWithEmptyCollection() {
    Collection<Integer> col = new HashSet<>();

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.longResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void longResultWithMultipleValues() {
    Collection<Long> col = new HashSet<>();
    col.add(42L);
    col.add(43L);

    assertThatExceptionOfType(IncorrectResultSizeDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.longResult(col))
            .satisfies(sizeRequirements(1, 2));
  }

  @Test
  void singleResultWithNullCollection() {
    Collection<String> col = null;

    String result = DataAccessUtils.singleResult(col);
    assertThat(result).isNull();
  }

  @Test
  void singleResultWithNullStream() {
    Stream<String> stream = null;

    String result = DataAccessUtils.singleResult(stream);
    assertThat(result).isNull();
  }

  @Test
  void singleResultWithNullIterator() {
    Iterator<String> iterator = null;

    String result = DataAccessUtils.singleResult(iterator);
    assertThat(result).isNull();
  }

  @Test
  void optionalResultWithNullCollection() {
    Collection<String> col = null;

    Optional<String> result = DataAccessUtils.optionalResult(col);
    assertThat(result).isEmpty();
  }

  @Test
  void optionalResultWithNullStream() {
    Stream<String> stream = null;

    Optional<String> result = DataAccessUtils.optionalResult(stream);
    assertThat(result).isEmpty();
  }

  @Test
  void optionalResultWithNullIterator() {
    Iterator<String> iterator = null;

    Optional<String> result = DataAccessUtils.optionalResult(iterator);
    assertThat(result).isEmpty();
  }

  @Test
  void requiredSingleResultWithNullCollection() {
    Collection<String> col = null;

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredSingleResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void nullableSingleResultWithNullCollection() {
    Collection<String> col = null;

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.nullableSingleResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void uniqueResultWithNullCollection() {
    Collection<String> col = null;

    String result = DataAccessUtils.uniqueResult(col);
    assertThat(result).isNull();
  }

  @Test
  void requiredUniqueResultWithNullCollection() {
    Collection<String> col = null;

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.requiredUniqueResult(col))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void objectResultWithNullCollection() {
    Collection<String> col = null;

    assertThatExceptionOfType(EmptyResultDataAccessException.class)
            .isThrownBy(() -> DataAccessUtils.objectResult(col, String.class))
            .satisfies(sizeRequirements(1, 0));
  }

  @Test
  void objectResultWithNullRequiredType() {
    Collection<String> col = new HashSet<>();
    col.add("test");

    String result = DataAccessUtils.objectResult(col, null);
    assertThat(result).isEqualTo("test");
  }

  private <E extends IncorrectResultSizeDataAccessException> Consumer<E> sizeRequirements(
          int expectedSize, int actualSize) {

    return ex -> {
      assertThat(ex.getExpectedSize()).as("expected size").isEqualTo(expectedSize);
      assertThat(ex.getActualSize()).as("actual size").isEqualTo(actualSize);
    };
  }

  private <E extends IncorrectResultSizeDataAccessException> Consumer<E> sizeRequirements(int expectedSize) {
    return ex -> assertThat(ex.getExpectedSize()).as("expected size").isEqualTo(expectedSize);
  }

}
