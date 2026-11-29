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

package infra.persistence;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class SliceTests {

  @Test
  void capturesASnapshotAndReportsPreviousPageAvailability() {
    var rows = new ArrayList<>(List.of("first"));
    var first = new Slice<>(rows, 1, 3, true);
    rows.clear();

    assertThat(first.rows()).containsExactly("first");
    assertThat(first.hasPrevious()).isFalse();
    assertThat(new Slice<>(rows, 2, 3, false).hasPrevious()).isTrue();
    assertThatIllegalArgumentException().isThrownBy(() -> new Slice<>(rows, 0, 3, false));
    assertThatIllegalArgumentException().isThrownBy(() -> new Slice<>(rows, 1, 0, false));
  }

  @Test
  void jsonRoundTrip() {
    JsonMapper mapper = JsonMapper.builder().build();
    Slice<String> slice = new Slice<>(List.of("first", "second"), 2, 2, true);

    String json = mapper.writeValueAsString(slice);

    assertThat(json).isEqualTo("{\"rows\":[\"first\",\"second\"],\"pageNumber\":2,\"pageSize\":2,\"hasNext\":true}");
    assertThat(mapper.readValue(json, new TypeReference<Slice<String>>() { })).isEqualTo(slice);
  }

}
