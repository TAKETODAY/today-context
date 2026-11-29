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

package infra.web.mock.api;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import infra.web.mock.DelegatingMockInputStream;
import infra.web.mock.DelegatingMockOutputStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class MockStreamCallbacksTests {

  @Test
  void inputCallbacksAreExplicitAndCanBeReplaced() throws IOException {
    byte[] content = { 1, 2, 3 };
    var input = new DelegatingMockInputStream(new ByteArrayInputStream(content));
    Runnable original = mock(Runnable.class);
    Runnable readable = mock(Runnable.class);
    Runnable endOfInput = mock(Runnable.class);
    List<Throwable> failures = new ArrayList<>();
    IOException failure = new IOException("input failed");

    input.signalReadable();
    input.signalEndOfInput();
    input.signalReadFailure(failure);
    input.setReadCallbacks(original, original, ex -> { });
    input.setReadCallbacks(readable, endOfInput, failures::add);
    verifyNoInteractions(original, readable, endOfInput);

    input.signalReadable();
    assertThat(input.readAllBytes()).containsExactly(content);
    assertThat(input.isFinished()).isTrue();
    input.signalEndOfInput();
    input.signalReadFailure(failure);

    verify(readable).run();
    verify(endOfInput).run();
    assertThat(failures).containsExactly(failure);
    verifyNoInteractions(original);
    verifyNoMoreInteractions(readable, endOfInput);
  }

  @Test
  void outputCallbacksAreExplicitAndCanBeReplaced() throws IOException {
    var target = new ByteArrayOutputStream();
    var output = new DelegatingMockOutputStream(target);
    Runnable original = mock(Runnable.class);
    Runnable writable = mock(Runnable.class);
    List<Throwable> failures = new ArrayList<>();
    IOException failure = new IOException("output failed");

    output.signalWritable();
    output.signalWriteFailure(failure);
    output.setWriteCallbacks(original, ex -> { });
    output.setWriteCallbacks(writable, failures::add);
    verifyNoInteractions(original, writable);

    output.signalWritable();
    output.write(42);
    output.signalWriteFailure(failure);

    assertThat(target.toByteArray()).containsExactly(42);
    verify(writable).run();
    assertThat(failures).containsExactly(failure);
    verifyNoInteractions(original);
    verifyNoMoreInteractions(writable);
  }

}
