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

package infra.test.app.json;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

import infra.core.io.Resource;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.mock;

class JsonLoaderTests {

  @Test
  void distinguishesInlineJsonFromPackageRelativeResources() {
    var loader = new JsonLoader(getClass(), null);

    assertThat(loader.getResourceLoadClass()).isEqualTo(getClass());
    assertThat(loader.getJson((CharSequence) null)).isNull();
    assertThat(loader.getJson(new StringBuilder("{}"))).isEqualTo("{}");
    assertThat(loader.getJson("json-loader-sample.json")).isEqualTo("{\"value\":42}\n");
    assertThat(loader.getJson("json-loader-sample.json", getClass())).isEqualTo("{\"value\":42}\n");
  }

  @Test
  void readsBytesAndFilesWithTheConfiguredCharset(@TempDir Path directory) throws IOException {
    var loader = new JsonLoader(getClass(), StandardCharsets.UTF_16LE);
    String json = "{\"city\":\"杭州\"}";
    byte[] bytes = json.getBytes(StandardCharsets.UTF_16LE);
    var file = Files.write(directory.resolve("sample.json"), bytes).toFile();

    assertThat(loader.getJson(bytes)).isEqualTo(json);
    assertThat(loader.getJson(file)).isEqualTo(json);
    assertThatIllegalStateException().isThrownBy(() -> loader.getJson(directory.resolve("missing.json").toFile()))
            .withMessageContaining("missing.json").withCauseInstanceOf(IOException.class);
  }

  @Test
  void preservesOpenAndReadFailures() throws IOException {
    var loader = new JsonLoader(getClass(), null);
    var failure = new IOException("resource unavailable");
    Resource resource = mock();
    InputStream stream = mock();
    given(resource.getInputStream()).willThrow(failure);
    given(stream.read(any(byte[].class), anyInt(), anyInt())).willThrow(failure);

    assertThatIllegalStateException().isThrownBy(() -> loader.getJson(resource)).withCause(failure);
    assertThatIllegalStateException().isThrownBy(() -> loader.getJson(stream))
            .withMessage("Unable to load JSON from InputStream").withCause(failure);
  }
}
