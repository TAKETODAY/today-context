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

package infra.beans;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;

class BeanMetadataAttributeTests {

  @Test
  void exposesNameNullableValueAndSource() {
    BeanMetadataAttribute attribute = new BeanMetadataAttribute("timeout", null);

    assertThat(attribute.getName()).isEqualTo("timeout");
    assertThat(attribute.getValue()).isNull();
    assertThat(attribute.getSource()).isNull();
    attribute.setSource("settings.xml");
    assertThat(attribute.getSource()).isEqualTo("settings.xml");
    assertThat(attribute).hasToString("metadata attribute: name='timeout'; value=null");
  }

  @Test
  void equalityIncludesNameValueAndSource() {
    BeanMetadataAttribute attribute = new BeanMetadataAttribute("timeout", 30);
    BeanMetadataAttribute equivalent = new BeanMetadataAttribute("timeout", 30);
    attribute.setSource("settings.xml");
    equivalent.setSource("settings.xml");

    assertThat(attribute.equals(attribute)).isTrue();
    assertThat(attribute).isEqualTo(equivalent).hasSameHashCodeAs(equivalent);
    assertThat(attribute).isNotEqualTo("timeout")
            .isNotEqualTo(new BeanMetadataAttribute("delay", 30))
            .isNotEqualTo(new BeanMetadataAttribute("timeout", 60))
            .isNotEqualTo(new BeanMetadataAttribute("timeout", 30));
  }

  @Test
  @SuppressWarnings("NullAway")
  void nameIsRequired() {
    assertThatIllegalArgumentException().isThrownBy(() -> new BeanMetadataAttribute(null, 30))
            .withMessage("Name is required");
  }

}
