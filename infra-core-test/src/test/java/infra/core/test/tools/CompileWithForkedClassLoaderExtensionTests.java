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

package infra.core.test.tools;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.InvocationInterceptor.Invocation;
import org.junit.jupiter.api.extension.ReflectiveInvocationContext;

import java.lang.reflect.Method;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.then;
import static org.mockito.BDDMockito.willReturn;
import static org.mockito.Mockito.mock;

class CompileWithForkedClassLoaderExtensionTests {

  @Test
  @CompileWithForkedClassLoader
  void usesTheForkAsTheContextClassLoaderDuringTheTest() {
    ClassLoader loader = getClass().getClassLoader();
    assertThat(loader.getClass().getName())
            .isEqualTo(CompileWithForkedClassLoaderClassLoader.class.getName());
    assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(loader);
  }

  @Test
  void relaysTheFailureFromTheForkedTestLifecycleAndRestoresTheContextClassLoader() throws NoSuchMethodException {
    ExtensionContext context = mock(ExtensionContext.class);
    ReflectiveInvocationContext<Method> method = mock();
    Invocation<Void> invocation = mock();
    willReturn(LifecycleFixture.class).given(context).getRequiredTestClass();
    given(method.getExecutable()).willReturn(LifecycleFixture.class.getDeclaredMethod("failsInsideTheFork"));
    var loader = Thread.currentThread().getContextClassLoader();
    var extension = new CompileWithForkedClassLoaderExtension();

    assertThatIllegalStateException().isThrownBy(() -> extension.interceptTestMethod(invocation, method, context))
            .withMessage("failure from the forked test");

    assertThat(Thread.currentThread().getContextClassLoader()).isSameAs(loader);
    then(invocation).should().skip();
  }

  @CompileWithForkedClassLoader
  static class LifecycleFixture {

    private static int all;

    private int each;

    @BeforeAll
    static void beforeAll() {
      all++;
    }

    @BeforeEach
    void beforeEach() {
      each++;
    }

    @Test
    void failsInsideTheFork() {
      assertThat(all).isOne();
      assertThat(each).isOne();
      throw new IllegalStateException("failure from the forked test");
    }

    @AfterEach
    void afterEach() {
      assertThat(each).isOne();
      each--;
    }

    @AfterAll
    static void afterAll() {
      assertThat(all).isOne();
      all--;
    }

  }

}
