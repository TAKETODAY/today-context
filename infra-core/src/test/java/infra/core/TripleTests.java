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

package infra.core;

import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Set;

import infra.util.CollectionUtils;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class TripleTests {

  @Test
  void test() {
    Triple<Integer, Integer, String> triple = Triple.of(1, 2, "3");
    assertThat(triple.first).isEqualTo(1);
    assertThat(triple.second).isEqualTo(2);
    assertThat(triple.third).isEqualTo("3");

    Triple<Integer, Integer, String> triple2 = Triple.of(1, 2, "3");

    assertThat(triple.third).isEqualTo(triple2.third);
    assertThat(triple.first).isEqualTo(triple2.first);
    assertThat(triple.second).isEqualTo(triple2.second);

    assertThat(triple.withFirst(1)).isSameAs(triple);
    assertThat(triple.withFirst(2)).isNotEqualTo(triple);

    assertThat(triple.withSecond(2)).isSameAs(triple);
    assertThat(triple.withSecond(1)).isNotEqualTo(triple);

    assertThat(triple.withThird("3")).isSameAs(triple);
    assertThat(triple.withThird("1")).isNotEqualTo(triple);

    assertThat(triple).isNotEqualTo(1);
    assertThat(triple).isEqualTo(triple);

    var triplePair = Triple.of(1, Pair.of(1, 2), 3);

    assertThat(triplePair.second).isEqualTo(Pair.of(1, 2)).isNotEqualTo(Pair.of(2, 2));

    Set<Triple<Integer, ?, ?>> tripleSet = CollectionUtils.newHashSet(triple, triple2, triplePair, triplePair.withFirst(1));

    assertThat(tripleSet).hasSize(2);

    assertThat(triplePair.second.first).isEqualTo(1);

    //
    Pair<Integer, Integer> pair = Pair.of(1, 2);

    assertThat(pair.first).isEqualTo(1);
    assertThat(pair.second).isEqualTo(2);

    assertThat(pair.withFirst(1)).isEqualTo(Pair.of(1, 2)).isSameAs(pair);
    assertThat(pair.withFirst(2)).isEqualTo(Pair.of(2, 2));

    assertThat(pair.withSecond(2)).isEqualTo(Pair.of(1, 2)).isSameAs(pair);
    assertThat(pair.withSecond(3)).isEqualTo(Pair.of(1, 3)).isNotEqualTo(pair);

    assertThat(pair).isNotEqualTo(triple);
    assertThat(pair).isEqualTo(pair);

    HashSet<Pair<Integer, Integer>> pairs = CollectionUtils.newHashSet(pair, pair.withFirst(1), pair.withFirst(2), pair.withSecond(1));

    assertThat(pairs).hasSize(3);

    assertThat(pair.toString()).contains("1", "2");
    assertThat(triple.toString()).contains("1", "2");
  }

}