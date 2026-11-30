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

package infra.util;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;

/**
 * A simple {@link UuidGenerator} that starts at 1, increments up to
 * {@link Long#MAX_VALUE}, and then rolls over.
 *
 * @author Rossen Stoyanchev
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
public class SimpleUuidGenerator implements UuidGenerator {

  private final long mostSigBits;

  private final AtomicLong leastSigBits = new AtomicLong();

  public SimpleUuidGenerator() {
    this(0);
  }

  public SimpleUuidGenerator(long mostSigBits) {
    this.mostSigBits = mostSigBits;
  }

  @Override
  public UUID generateId() {
    return new UUID(mostSigBits, this.leastSigBits.incrementAndGet());
  }

  public long getMostSigBits() {
    return mostSigBits;
  }

}
