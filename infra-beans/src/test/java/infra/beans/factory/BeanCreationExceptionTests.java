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

package infra.beans.factory;

import org.junit.jupiter.api.Test;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class BeanCreationExceptionTests {

  @Test
  void exposesSuppliedBeanMetadataAndCause() {
    var unspecified = new BeanCreationException("initialization failed");
    assertThat(unspecified).hasMessage("initialization failed");
    assertThat(unspecified.getBeanName()).isNull();
    assertThat(unspecified.getResourceDescription()).isNull();
    assertThat(unspecified.getRelatedCauses()).isNull();

    var cause = new IllegalStateException("missing dependency");
    var named = new BeanCreationException("app.xml", "service", "initialization failed", cause);
    assertThat(named.getBeanName()).isEqualTo("service");
    assertThat(named.getResourceDescription()).isEqualTo("app.xml");
    assertThat(named).hasMessage("Error creating bean with name 'service' defined in app.xml: initialization failed")
            .hasCause(cause);
    assertThat(named.contains(IllegalStateException.class)).isTrue();
  }

  @Test
  void includesRelatedFailuresInDiagnosticsAndSearchesTheirNestedCauses() {
    var failure = new BeanCreationException("service", "initialization failed");
    var plain = new IllegalArgumentException("earlier attempt");
    var nested = new BeanCreationException("fallback attempt", new IOException("read failed"));
    failure.addRelatedCause(plain);
    failure.addRelatedCause(nested);

    assertThat(failure.getRelatedCauses()).containsExactly(plain, nested);
    assertThat(failure.contains(IOException.class)).isTrue();
    assertThat(failure.contains(UnsupportedOperationException.class)).isFalse();
    assertThat(failure.toString()).contains("Related cause: " + plain, "Related cause: " + nested);

    var chars = new StringWriter();
    try (var writer = new PrintWriter(chars)) {
      failure.printStackTrace(writer);
    }
    var bytes = new ByteArrayOutputStream();
    try (var stream = new PrintStream(bytes, true, StandardCharsets.UTF_8)) {
      failure.printStackTrace(stream);
    }
    assertThat(chars.toString()).contains("initialization failed", "Related cause:", "earlier attempt", "read failed");
    assertThat(bytes.toString(StandardCharsets.UTF_8)).contains("initialization failed", "Related cause:",
            "earlier attempt", "read failed");
  }

}
