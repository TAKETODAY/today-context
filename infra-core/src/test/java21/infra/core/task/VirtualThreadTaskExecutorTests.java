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

package infra.core.task;

import org.junit.jupiter.api.Test;

import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 4.0 2023/7/21 13:55
 */
class VirtualThreadTaskExecutorTests {

  @Test
  void exposedThreadFactoryCreatesVirtualThreadsWithConfiguredPrefix() {
    var executor = new VirtualThreadTaskExecutor("worker-");
    var thread = executor.getVirtualThreadFactory().newThread(() -> { });
    assertThat(thread.isVirtual()).isTrue();
    assertThat(thread.getName()).isEqualTo("worker-0");
    assertThat(thread.getState()).isEqualTo(Thread.State.NEW);
  }

  @Test
  void virtualThreadsWithoutName() throws Exception {
    Thread thread = executeAndGetThread(new VirtualThreadTaskExecutor());
    assertThat(thread.getName()).isEmpty();
    assertThat(thread.isVirtual()).isTrue();
  }

  @Test
  void virtualThreadsWithNamePrefix() throws Exception {
    VirtualThreadTaskExecutor executor = new VirtualThreadTaskExecutor("test-");
    Thread first = executeAndGetThread(executor);
    Thread second = executeAndGetThread(executor);
    assertThat(first.getName()).isEqualTo("test-0");
    assertThat(second.getName()).isEqualTo("test-1");
    assertThat(first.isVirtual()).isTrue();
    assertThat(second.isVirtual()).isTrue();
  }

  @Test
  void simpleWithVirtualThreadFactory() throws Exception {
    SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor(Thread.ofVirtual().name("test").factory());
    Thread thread = executeAndGetThread(executor);
    assertThat(thread.getName()).isEqualTo("test");
    assertThat(thread.isVirtual()).isTrue();
  }

  @Test
  void simpleWithVirtualThreadFlag() throws Exception {
    final String customPrefix = "chankPop#";
    SimpleAsyncTaskExecutor executor = new SimpleAsyncTaskExecutor(customPrefix);
    executor.setVirtualThreads(true);
    Thread thread = executeAndGetThread(executor);
    assertThat(thread.getName()).startsWith(customPrefix);
    assertThat(thread.isVirtual()).isTrue();
  }

  private static Thread executeAndGetThread(TaskExecutor executor) throws Exception {
    CompletableFuture<Thread> result = new CompletableFuture<>();
    executor.execute(() -> result.complete(Thread.currentThread()));
    return result.get(5, TimeUnit.SECONDS);
  }

}
