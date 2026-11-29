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

package infra.scheduling.annotation;

import org.junit.jupiter.api.Test;

import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;

import infra.aop.interceptor.AsyncUncaughtExceptionHandler;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Unit tests for {@link AnnotationAsyncExecutionInterceptor}.
 *
 * @author Chris Beams
 * @since 4.0
 */
public class AnnotationAsyncExecutionInterceptorTests {

  @Test
  void unannotatedMethodHasNoExecutorQualifier() throws NoSuchMethodException {
    var interceptor = new AnnotationAsyncExecutionInterceptor(Runnable::run, mock(AsyncUncaughtExceptionHandler.class));

    assertThat(interceptor.getExecutorQualifier(Object.class.getMethod("toString"))).isNull();
  }

  @Test
  @SuppressWarnings("unused")
  public void testGetExecutorQualifier() throws SecurityException, NoSuchMethodException {
    AnnotationAsyncExecutionInterceptor i = new AnnotationAsyncExecutionInterceptor(null);
    { // method level
      class C {
        @Async("qMethod")
        void m() { }
      }
      assertThat(i.getExecutorQualifier(C.class.getDeclaredMethod("m"))).isEqualTo("qMethod");
    }
    { // class level
      @Async("qClass")
      class C {
        void m() { }
      }
      assertThat(i.getExecutorQualifier(C.class.getDeclaredMethod("m"))).isEqualTo("qClass");
    }
    { // method and class level -> method value overrides
      @Async("qClass")
      class C {
        @Async("qMethod")
        void m() { }
      }
      assertThat(i.getExecutorQualifier(C.class.getDeclaredMethod("m"))).isEqualTo("qMethod");
    }
    { // method and class level -> method value, even if empty, overrides
      @Async("qClass")
      class C {
        @Async
        void m() { }
      }
      assertThat(i.getExecutorQualifier(C.class.getDeclaredMethod("m"))).isEqualTo("");
    }
    { // meta annotation with qualifier
      @MyAsync
      class C {
        void m() { }
      }
      assertThat(i.getExecutorQualifier(C.class.getDeclaredMethod("m"))).isEqualTo("qMeta");
    }
  }

  @Async("qMeta")
  @Retention(RetentionPolicy.RUNTIME)
  @interface MyAsync { }
}
