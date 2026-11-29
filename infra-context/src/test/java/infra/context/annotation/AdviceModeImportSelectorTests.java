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

package infra.context.annotation;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

import infra.core.type.AnnotationMetadata;
import infra.scheduling.annotation.AsyncConfigurationSelector;
import infra.scheduling.annotation.EnableAsync;
import infra.scheduling.annotation.ProxyAsyncConfiguration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class AdviceModeImportSelectorTests {

  @Test
  void selectsProxyConfigurationUsingTheAnnotationDefault() {
    assertThat(new AsyncConfigurationSelector().selectImports(AnnotationMetadata.introspect(ProxyMode.class)))
            .contains(ProxyAsyncConfiguration.class.getName());
  }

  @Test
  void rejectsMetadataWithoutTheExpectedAnnotation() {
    AnnotationMetadata metadata = AnnotationMetadata.introspect(AdviceModeImportSelectorTests.class);

    assertThatIllegalArgumentException().isThrownBy(() -> new AsyncConfigurationSelector().selectImports(metadata))
            .withMessageContaining("@EnableAsync is not present")
            .withMessageContaining(metadata.getClassName());
  }

  @Test
  void rejectsModeNotHandledByTheSelector() {
    AdviceModeImportSelector<EnableAsync> proxyOnly = new AdviceModeImportSelector<EnableAsync>() {
      @Override
      protected String @Nullable [] selectImports(AdviceMode adviceMode) {
        return adviceMode == AdviceMode.PROXY ? new String[0] : null;
      }
    };

    assertThatIllegalArgumentException()
            .isThrownBy(() -> proxyOnly.selectImports(AnnotationMetadata.introspect(AspectJMode.class)))
            .withMessage("Unknown AdviceMode: ASPECTJ");
  }

  @EnableAsync
  static class ProxyMode {
  }

  @EnableAsync(mode = AdviceMode.ASPECTJ)
  static class AspectJMode {
  }

}
