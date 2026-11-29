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

import org.jspecify.annotations.Nullable;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;
import java.util.function.Consumer;

import infra.util.Assert;
import infra.web.mock.MockRequest;

/**
 * Byte input for mock requests, with optional notifications driven by test streams.
 *
 * @see MockRequest#getInputStream()
 */
public abstract class MockInputStream extends InputStream {

  private volatile @Nullable ReadCallbacks callbacks;

  /** Initialize a mock input stream without callbacks. */
  protected MockInputStream() {
  }

  /**
   * Read into the requested byte range, stopping after the first LF byte or
   * when the range is full. The LF byte, if read, is included in the result.
   *
   * @return bytes stored, {@code 0} for a nonpositive length, or {@code -1}
   * if the input ends before a byte is stored
   * @throws IndexOutOfBoundsException if a positive-length range does not fit the buffer
   * @throws IOException if reading fails
   */
  public int readLine(byte[] buffer, int offset, int length) throws IOException {
    if (length <= 0) {
      return 0;
    }
    Objects.checkFromIndexSize(offset, length, buffer.length);
    for (int count = 0; count < length; count++) {
      int next = read();
      if (next == -1) {
        return count == 0 ? -1 : count;
      }
      buffer[offset + count] = (byte) next;
      if (next == '\n') {
        return count + 1;
      }
    }
    return length;
  }

  /** Return whether the stream has reached the end of input. */
  public abstract boolean isFinished();

  /** Return whether the mock currently allows a read to proceed. */
  public abstract boolean isReady();

  /**
   * Replace the actions used by this stream to notify the consumer.
   * Installing callbacks neither reads input nor sends a notification.
   *
   * @param readable action to invoke when reading may proceed
   * @param endOfInput action to invoke when the input is exhausted
   * @param failureHandler action to receive an input failure
   * @see #signalReadable()
   * @see #signalEndOfInput()
   * @see #signalReadFailure(Throwable)
   */
  public void setReadCallbacks(Runnable readable, Runnable endOfInput, Consumer<Throwable> failureHandler) {
    Assert.notNull(readable, "Readable callback is required");
    Assert.notNull(endOfInput, "End of input callback is required");
    Assert.notNull(failureHandler, "Failure handler is required");
    this.callbacks = new ReadCallbacks(readable, endOfInput, failureHandler);
  }

  /** Notify the registered consumer that input is ready to be read. */
  protected final void signalReadable() {
    ReadCallbacks callbacks = this.callbacks;
    if (callbacks != null) {
      callbacks.readable().run();
    }
  }

  /** Notify the registered consumer that no further input will arrive. */
  protected final void signalEndOfInput() {
    ReadCallbacks callbacks = this.callbacks;
    if (callbacks != null) {
      callbacks.endOfInput().run();
    }
  }

  /** Deliver a simulated input failure to the registered handler. */
  protected final void signalReadFailure(Throwable failure) {
    Assert.notNull(failure, "Failure is required");
    ReadCallbacks callbacks = this.callbacks;
    if (callbacks != null) {
      callbacks.failureHandler().accept(failure);
    }
  }

  private record ReadCallbacks(Runnable readable, Runnable endOfInput, Consumer<Throwable> failureHandler) { }

}
