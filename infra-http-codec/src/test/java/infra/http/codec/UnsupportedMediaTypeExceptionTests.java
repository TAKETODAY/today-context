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

package infra.http.codec;

import org.junit.jupiter.api.Test;

import java.util.List;

import infra.core.NestedRuntimeException;
import infra.core.ResolvableType;
import infra.http.MediaType;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;

class UnsupportedMediaTypeExceptionTests {

  @Test
  void constructorWithContentTypeSupportedTypesAndBodyType() {
    MediaType contentType = MediaType.APPLICATION_XML;
    List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);
    ResolvableType bodyType = ResolvableType.forClass(String.class);

    UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, bodyType);

    assertThat(exception.getContentType()).isEqualTo(contentType);
    assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
    assertThat(exception.getBodyType()).isEqualTo(bodyType);
    assertThat(exception.getMessage()).contains("Content type '" + contentType + "' not supported for bodyType=" + bodyType.toString());
  }

  @Test
  void constructorWithNullContentType() {
    List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON);
    ResolvableType bodyType = ResolvableType.forClass(String.class);

    UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(null, supportedTypes, bodyType);

    assertThat(exception.getContentType()).isNull();
    assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
    assertThat(exception.getBodyType()).isEqualTo(bodyType);
    assertThat(exception.getMessage()).contains("Content type '' not supported for bodyType=" + bodyType.toString());
  }

  @Test
  void constructorWithNullBodyType() {
    MediaType contentType = MediaType.APPLICATION_XML;
    List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON, MediaType.TEXT_PLAIN);

    UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, null);

    assertThat(exception.getContentType()).isEqualTo(contentType);
    assertThat(exception.getSupportedMediaTypes()).containsExactlyElementsOf(supportedTypes);
    assertThat(exception.getBodyType()).isNull();
    assertThat(exception.getMessage()).isEqualTo("Content type '" + contentType + "' not supported");
  }

  @Test
  void getSupportedMediaTypesReturnsUnmodifiableList() {
    MediaType contentType = MediaType.APPLICATION_XML;
    List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON);
    ResolvableType bodyType = ResolvableType.forClass(String.class);

    UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, bodyType);
    List<MediaType> returnedTypes = exception.getSupportedMediaTypes();

    assertThat(returnedTypes).containsExactlyElementsOf(supportedTypes);
    assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(() -> returnedTypes.add(MediaType.TEXT_HTML));
  }

  @Test
  void exceptionExtendsNestedRuntimeException() {
    MediaType contentType = MediaType.APPLICATION_XML;
    List<MediaType> supportedTypes = List.of(MediaType.APPLICATION_JSON);
    ResolvableType bodyType = ResolvableType.forClass(String.class);

    UnsupportedMediaTypeException exception = new UnsupportedMediaTypeException(contentType, supportedTypes, bodyType);

    assertThat(exception).isInstanceOf(NestedRuntimeException.class);
  }

}
