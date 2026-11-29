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

import java.io.CharConversionException;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.ByteBuffer;
import java.nio.CharBuffer;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.util.function.Consumer;

import infra.util.Assert;
import infra.web.mock.MockResponse;

/**
 * Byte output for mock responses, with optional notifications driven by test streams.
 * The text convenience methods use ISO-8859-1 and CRLF line endings.
 *
 * @see MockResponse#getOutputStream()
 */
public abstract class MockOutputStream extends OutputStream {

  private static final String LINE_ENDING = "\r\n";

  private volatile @Nullable WriteCallbacks callbacks;

  /** Initialize a mock output stream without callbacks. */
  protected MockOutputStream() { }

  /**
   * Write text as ISO-8859-1 bytes, rendering a null reference as {@code "null"}.
   *
   * @throws CharConversionException if the text cannot be represented in ISO-8859-1
   * @throws IOException if writing fails
   */
  public void print(@Nullable String text) throws IOException {
    ByteBuffer encoded;
    try {
      encoded = StandardCharsets.ISO_8859_1.newEncoder().encode(CharBuffer.wrap(String.valueOf(text)));
    }
    catch (CharacterCodingException ex) {
      var failure = new CharConversionException("Text cannot be encoded as ISO-8859-1");
      failure.initCause(ex);
      throw failure;
    }
    byte[] bytes = new byte[encoded.remaining()];
    encoded.get(bytes);
    write(bytes, 0, bytes.length);
  }

  /** Write the textual representation of a boolean. */
  public void print(boolean value) throws IOException {
    print(String.valueOf(value));
  }

  /** Encode and write a single character. */
  public void print(char value) throws IOException {
    print(String.valueOf(value));
  }

  /** Write the textual representation of an integer. */
  public void print(int value) throws IOException {
    print(String.valueOf(value));
  }

  /** Write the textual representation of a long integer. */
  public void print(long value) throws IOException {
    print(String.valueOf(value));
  }

  /** Write the textual representation of a float. */
  public void print(float value) throws IOException {
    print(String.valueOf(value));
  }

  /** Write the textual representation of a double. */
  public void print(double value) throws IOException {
    print(String.valueOf(value));
  }

  /** Write an empty line. */
  public void println() throws IOException {
    print(LINE_ENDING);
  }

  /** Write text followed by CRLF. */
  public void println(@Nullable String text) throws IOException {
    print(String.valueOf(text) + LINE_ENDING);
  }

  /** Write a boolean followed by CRLF. */
  public void println(boolean value) throws IOException {
    println(String.valueOf(value));
  }

  /** Write a character followed by CRLF. */
  public void println(char value) throws IOException {
    println(String.valueOf(value));
  }

  /** Write an integer followed by CRLF. */
  public void println(int value) throws IOException {
    println(String.valueOf(value));
  }

  /** Write a long integer followed by CRLF. */
  public void println(long value) throws IOException {
    println(String.valueOf(value));
  }

  /** Write a float followed by CRLF. */
  public void println(float value) throws IOException {
    println(String.valueOf(value));
  }

  /** Write a double followed by CRLF. */
  public void println(double value) throws IOException {
    println(String.valueOf(value));
  }

  /** Return whether the mock currently allows a write to proceed. */
  public abstract boolean isReady();

  /**
   * Replace the actions used by this stream to notify the consumer.
   * Installing callbacks neither writes output nor sends a notification.
   *
   * @param writable action to invoke when writing may proceed
   * @param failureHandler action to receive an output failure
   * @see #signalWritable()
   * @see #signalWriteFailure(Throwable)
   */
  public void setWriteCallbacks(Runnable writable, Consumer<Throwable> failureHandler) {
    Assert.notNull(writable, "Writable callback is required");
    Assert.notNull(failureHandler, "Failure handler is required");
    this.callbacks = new WriteCallbacks(writable, failureHandler);
  }

  /** Notify the registered consumer that output is ready for another write. */
  protected final void signalWritable() {
    WriteCallbacks callbacks = this.callbacks;
    if (callbacks != null) {
      callbacks.writable().run();
    }
  }

  /** Deliver a simulated output failure to the registered handler. */
  protected final void signalWriteFailure(Throwable failure) {
    Assert.notNull(failure, "Failure is required");
    WriteCallbacks callbacks = this.callbacks;
    if (callbacks != null) {
      callbacks.failureHandler().accept(failure);
    }
  }

  private record WriteCallbacks(Runnable writable, Consumer<Throwable> failureHandler) { }

}
