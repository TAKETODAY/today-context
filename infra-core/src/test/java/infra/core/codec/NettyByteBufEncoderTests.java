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

import infra.core.ResolvableType;
import infra.core.io.buffer.NettyDataBuffer;
import infra.core.io.buffer.NettyDataBufferFactory;
import infra.core.testfixture.codec.AbstractEncoderTests;
import infra.logging.Logger;
import infra.util.MimeType;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.Unpooled;
import reactor.core.publisher.Flux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.Mockito.mock;

/**
 * @author Vladislav Kisel
 */
class NettyByteBufEncoderTests extends AbstractEncoderTests<NettyByteBufEncoder> {

  private final byte[] fooBytes = "foo".getBytes(StandardCharsets.UTF_8);

  private final byte[] barBytes = "bar".getBytes(StandardCharsets.UTF_8);

  NettyByteBufEncoderTests() {
    super(new NettyByteBufEncoder());
  }

  @Override
  @Test
  public void canEncode() {
    assertThat(this.encoder.canEncode(ResolvableType.forClass(ByteBuf.class), MimeType.TEXT_PLAIN)).isTrue();
    assertThat(this.encoder.canEncode(ResolvableType.forClass(Integer.class), MimeType.TEXT_PLAIN)).isFalse();
    assertThat(this.encoder.canEncode(ResolvableType.forClass(ByteBuf.class), MimeType.APPLICATION_JSON)).isTrue();

    // gh-20024
    assertThat(this.encoder.canEncode(ResolvableType.NONE, null)).isFalse();
  }

  @Override
  @Test
  public void encode() {
    Flux<ByteBuf> input = Flux.just(this.fooBytes, this.barBytes).map(Unpooled::copiedBuffer);

    testEncodeAll(input, ByteBuf.class, step -> step
            .consumeNextWith(expectBytes(this.fooBytes))
            .consumeNextWith(expectBytes(this.barBytes))
            .verifyComplete());
  }

  @Test
  void transfersTheNativeBufferAndLogsTheReadableSize() {
    Logger logger = mock(Logger.class);
    given(logger.isDebugEnabled()).willReturn(true);
    this.encoder.setLogger(logger);
    var factory = new NettyDataBufferFactory(ByteBufAllocator.DEFAULT);
    ByteBuf original = Unpooled.copiedBuffer(this.fooBytes);
    try {
      var output = (NettyDataBuffer) this.encoder.encodeValue(original, factory, ResolvableType.forClass(ByteBuf.class),
              null, Map.of(Hints.LOG_PREFIX_HINT, "request: "));

      assertThat(output.getNativeBuffer()).isSameAs(original);
      assertThat(original.refCnt()).isOne();
      then(logger).should().debug("{}Writing {} bytes", "request: ", 3);
    }
    finally {
      if (original.refCnt() > 0) {
        original.release();
      }
    }
  }
}
