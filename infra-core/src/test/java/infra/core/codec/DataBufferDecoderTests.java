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

package infra.core.codec;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Consumer;

import infra.core.ResolvableType;
import infra.core.io.buffer.DataBuffer;
import infra.core.testfixture.codec.AbstractDecoderTests;
import infra.logging.Logger;
import infra.util.MimeType;
import reactor.core.publisher.Flux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * @author Sebastien Deleuze
 */
class DataBufferDecoderTests extends AbstractDecoderTests<DataBufferDecoder> {

  private final byte[] fooBytes = "foo".getBytes(StandardCharsets.UTF_8);

  private final byte[] barBytes = "bar".getBytes(StandardCharsets.UTF_8);

  DataBufferDecoderTests() {
    super(new DataBufferDecoder());
  }

  @Override
  @Test
  public void canDecode() {
    assertThat(this.decoder.canDecode(ResolvableType.forClass(DataBuffer.class),
            MimeType.TEXT_PLAIN)).isTrue();
    assertThat(this.decoder.canDecode(ResolvableType.forClass(Integer.class),
            MimeType.TEXT_PLAIN)).isFalse();
    assertThat(this.decoder.canDecode(ResolvableType.forClass(DataBuffer.class),
            MimeType.APPLICATION_JSON)).isTrue();
  }

  @Override
  @Test
  public void decode() {
    Flux<DataBuffer> input = Flux.just(
            this.bufferFactory.wrap(this.fooBytes),
            this.bufferFactory.wrap(this.barBytes));

    testDecodeAll(input, DataBuffer.class, step -> step
            .consumeNextWith(expectDataBuffer(this.fooBytes))
            .consumeNextWith(expectDataBuffer(this.barBytes))
            .verifyComplete());
  }

  @Override
  @Test
  public void decodeToMono() throws Exception {
    Flux<DataBuffer> input = Flux.concat(
            dataBuffer(this.fooBytes),
            dataBuffer(this.barBytes));

    byte[] expected = new byte[this.fooBytes.length + this.barBytes.length];
    System.arraycopy(this.fooBytes, 0, expected, 0, this.fooBytes.length);
    System.arraycopy(this.barBytes, 0, expected, this.fooBytes.length, this.barBytes.length);

    testDecodeToMonoAll(input, DataBuffer.class, step -> step
            .consumeNextWith(expectDataBuffer(expected))
            .verifyComplete());
  }

  @Test
  void passesThroughTheBufferAndLogsItsReadableSizeWithTheHintPrefix() {
    Logger logger = mock(Logger.class);
    given(logger.isDebugEnabled()).willReturn(true);
    this.decoder.setLogger(logger);
    DataBuffer input = this.bufferFactory.wrap(this.fooBytes);
    try {
      assertThat(this.decoder.decode(input, ResolvableType.forClass(DataBuffer.class), null,
              Map.of(Hints.LOG_PREFIX_HINT, "request: "))).isSameAs(input);
      then(logger).should().debug("{}Read {} bytes", "request: ", 3);
    }
    finally {
      input.release();
    }
  }

  private Consumer<DataBuffer> expectDataBuffer(byte[] expected) {
    return actual -> {
      byte[] actualBytes = new byte[actual.readableBytes()];
      actual.read(actualBytes);
      assertThat(actualBytes).isEqualTo(expected);

      actual.release();
    };
  }

}
