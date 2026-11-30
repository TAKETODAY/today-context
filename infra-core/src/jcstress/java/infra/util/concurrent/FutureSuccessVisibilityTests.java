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

package infra.util.concurrent;

import org.openjdk.jcstress.annotations.Actor;
import org.openjdk.jcstress.annotations.Description;
import org.openjdk.jcstress.annotations.Expect;
import org.openjdk.jcstress.annotations.JCStressTest;
import org.openjdk.jcstress.annotations.Outcome;
import org.openjdk.jcstress.annotations.State;
import org.openjdk.jcstress.infra.results.II_Result;

/**
 * Verifies the memory-model invariant of {@link AbstractFuture#trySuccess(Object)}:
 * <p>
 * Once {@link Future#isSuccess()} returns {@code true}, {@link Future#getNow()}
 * must never be {@code null} (given a non-{@code null} result was set) — otherwise
 * there is a publication window where the value stored in the non-volatile
 * {@code result} field is not yet visible to a reader that has already observed
 * {@code NORMAL}.
 *
 * <p>This relies on {@code trySuccess} transitioning through {@code COMPLETING} and
 * publishing {@code result} via the {@code NORMAL} terminal-state release write.
 *
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
@JCStressTest
@Description("成功完成后 getNow() 必须非 null（无可见性窗口）")
// 两次读都观察到尚未成功 —— 合法
@Outcome(id = "0, 0", expect = Expect.ACCEPTABLE, desc = "两次读都观察到未成功")
// 两次读之间成功完成：isSuccess() 读到旧值、getNow() 读到新值 —— 合法
@Outcome(id = "0, 1", expect = Expect.ACCEPTABLE, desc = "两次读之间成功完成")
// 已成功且 getNow 非 null —— 期望状态
@Outcome(id = "1, 1", expect = Expect.ACCEPTABLE, desc = "已成功且 getNow 非 null")
// 已成功但 getNow 为 null —— 唯一的可见性窗口 bug
@Outcome(id = "1, 0", expect = Expect.FORBIDDEN, desc = "已成功但 getNow 为 null —— 可见性窗口 bug！")
@State
public class FutureSuccessVisibilityTests {

  private static final Object VALUE = new Object();

  final Promise<Object> future = Future.forPromise();

  @Actor
  public void succeed() {
    future.trySuccess(VALUE);
  }

  @Actor
  public void read(II_Result r) {
    r.r1 = future.isSuccess() ? 1 : 0;
    r.r2 = future.getNow() != null ? 1 : 0;
  }

}