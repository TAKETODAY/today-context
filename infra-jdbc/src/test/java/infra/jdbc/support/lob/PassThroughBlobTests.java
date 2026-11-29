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

package infra.jdbc.support.lob;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.InputStream;
import java.sql.Blob;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

class PassThroughBlobTests {

  @Test
  void byteArrayProvidesIndependentStreamsAndLength() throws Exception {
    byte[] bytes = { 1, 2, 3 };
    Blob blob = new PassThroughBlob(bytes);

    assertThat(blob.length()).isEqualTo(bytes.length);
    try (InputStream first = blob.getBinaryStream(); InputStream second = blob.getBinaryStream()) {
      assertThat(first.read()).isEqualTo(1);
      assertThat(second.readAllBytes()).containsExactly(bytes);
      assertThat(first.readAllBytes()).containsExactly(2, 3);
    }
  }

  @Test
  void streamIsReturnedUnchangedAndFreeDoesNotCloseIt() throws Exception {
    InputStream stream = mock(InputStream.class);
    Blob blob = new PassThroughBlob(stream, 3_000_000_000L);

    assertThat(blob.length()).isEqualTo(3_000_000_000L);
    assertThat(blob.getBinaryStream()).isSameAs(stream);
    blob.free();
    verifyNoInteractions(stream);
  }

  @Test
  void randomAccessSearchAndMutationAreUnsupported() {
    byte[] bytes = { 1 };
    Blob blob = new PassThroughBlob(new ByteArrayInputStream(bytes), bytes.length);
    Blob pattern = new PassThroughBlob(bytes);

    assertThatThrownBy(() -> blob.getBinaryStream(1, 1)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> blob.getBytes(1, 1)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> blob.position(bytes, 1)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> blob.position(pattern, 1)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> blob.setBinaryStream(1)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> blob.setBytes(1, bytes)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> blob.setBytes(1, bytes, 0, 1)).isInstanceOf(UnsupportedOperationException.class);
    assertThatThrownBy(() -> blob.truncate(0)).isInstanceOf(UnsupportedOperationException.class);
  }

}
