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

package infra.bytecode.core;

import org.junit.jupiter.api.Test;

import java.lang.ref.Reference;

import static org.assertj.core.api.Assertions.assertThat;

class WeakCacheKeyTests {

  @Test
  void liveKeysCompareByReferentAndRejectOtherObjectTypes() {
    String first = new String(new char[] { 'k', 'e', 'y' });
    String second = new String(new char[] { 'k', 'e', 'y' });
    WeakCacheKey<String> key = new WeakCacheKey<>(first);
    WeakCacheKey<String> equivalent = new WeakCacheKey<>(second);

    assertThat(key).isEqualTo(equivalent).hasSameHashCodeAs(equivalent);
    assertThat(key).isNotEqualTo(first).hasToString("key");
    Reference.reachabilityFence(first);
    Reference.reachabilityFence(second);
  }

  @Test
  void clearingTheReferenceKeepsTheHashButStopsEqualityWithLiveKeys() {
    String value = "key";
    WeakCacheKey<String> key = new WeakCacheKey<>(value);
    WeakCacheKey<String> liveKey = new WeakCacheKey<>(value);
    int hash = key.hashCode();

    key.clear();

    assertThat(key.get()).isNull();
    assertThat(key.hashCode()).isEqualTo(hash);
    assertThat(key).isNotEqualTo(liveKey).hasToString("Clean WeakIdentityKey, hash: " + hash);
    assertThat(liveKey).isNotEqualTo(key);
  }

}
