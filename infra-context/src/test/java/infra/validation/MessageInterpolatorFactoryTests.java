/*
 * Copyright 2012-present the original author or authors.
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

package infra.validation;

import org.hibernate.validator.messageinterpolation.ResourceBundleMessageInterpolator;
import org.junit.jupiter.api.Test;

import infra.beans.DirectFieldAccessor;
import infra.context.MessageSource;
import jakarta.validation.MessageInterpolator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class MessageInterpolatorFactoryTests {

  @Test
  void getObjectShouldReturnResourceBundleMessageInterpolator() {
    MessageInterpolator interpolator = new MessageInterpolatorFactory().get();
    assertThat(interpolator).isInstanceOf(ResourceBundleMessageInterpolator.class);
  }

  @Test
  void getObjectShouldReturnMessageSourceMessageInterpolatorDelegateWithResourceBundleMessageInterpolator() {
    MessageSource messageSource = mock(MessageSource.class);
    MessageInterpolatorFactory interpolatorFactory = new MessageInterpolatorFactory(messageSource);
    MessageInterpolator interpolator = interpolatorFactory.get();
    assertThat(interpolator).isInstanceOf(MessageSourceMessageInterpolator.class);
    assertThat(interpolator).hasFieldOrPropertyWithValue("messageSource", messageSource);
    Object messageInterpolator = new DirectFieldAccessor(interpolator).getPropertyValue("messageInterpolator");
    assertThat(messageInterpolator)
            .isInstanceOf(ResourceBundleMessageInterpolator.class);
  }

}
