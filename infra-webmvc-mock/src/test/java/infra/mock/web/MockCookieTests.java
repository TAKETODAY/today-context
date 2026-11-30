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

package infra.mock.web;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.ObjectInputStream;
import java.io.ObjectOutputStream;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

import infra.web.mock.MockCookie;
import infra.web.mock.api.Cookie;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatIllegalArgumentException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Unit tests for {@link MockCookie}.
 *
 * @author Vedran Pavic
 * @author Sam Brannen
 * @since 1.0
 */
class MockCookieTests {

  @Test
  void constructCookie() {
    MockCookie cookie = new MockCookie("SESSION", "123");

    assertCookie(cookie, "SESSION", "123");
    assertThat(cookie.getDomain()).isNull();
    assertThat(cookie.getMaxAge()).isEqualTo(-1);
    assertThat(cookie.getPath()).isNull();
    assertThat(cookie.isHttpOnly()).isFalse();
    assertThat(cookie.getSecure()).isFalse();
    assertThat(cookie.getSameSite()).isNull();
  }

  @Test
  void setSameSite() {
    MockCookie cookie = new MockCookie("SESSION", "123");
    cookie.setSameSite("Strict");

    assertThat(cookie.getSameSite()).isEqualTo("Strict");
  }

  @Test
  void parseHeaderWithoutAttributes() {
    MockCookie cookie = MockCookie.parse("SESSION=123");
    assertCookie(cookie, "SESSION", "123");

    cookie = MockCookie.parse("SESSION=123;");
    assertCookie(cookie, "SESSION", "123");
  }

  @SuppressWarnings("removal")
  @Test
  void parseHeaderWithAttributes() {
    MockCookie cookie = MockCookie.parse("SESSION=123; Domain=example.com; Max-Age=60; " +
            "Expires=Tue, 8 Oct 2019 19:50:00 GMT; Path=/; Secure; HttpOnly; SameSite=Lax");

    assertCookie(cookie, "SESSION", "123");
    assertThat(cookie.getDomain()).isEqualTo("example.com");
    assertThat(cookie.getMaxAge()).isEqualTo(60);
    assertThat(cookie.getPath()).isEqualTo("/");
    assertThat(cookie.getSecure()).isTrue();
    assertThat(cookie.isHttpOnly()).isTrue();
    assertThat(cookie.getExpires()).isEqualTo(ZonedDateTime.parse("Tue, 8 Oct 2019 19:50:00 GMT",
            DateTimeFormatter.RFC_1123_DATE_TIME));
    assertThat(cookie.getSameSite()).isEqualTo("Lax");
  }

  @ParameterizedTest
  @ValueSource(strings = { "0", "bogus" })
  void parseHeaderWithInvalidExpiresAttribute(String expiresValue) {
    MockCookie cookie = MockCookie.parse("SESSION=123; Expires=" + expiresValue);

    assertCookie(cookie, "SESSION", "123");
    assertThat(cookie.getExpires()).isNull();
  }

  private void assertCookie(MockCookie cookie, String name, String value) {
    assertThat(cookie.getName()).isEqualTo(name);
    assertThat(cookie.getValue()).isEqualTo(value);
  }

  @Test
  void parseNullHeader() {
    assertThatIllegalArgumentException()
            .isThrownBy(() -> MockCookie.parse(null))
            .withMessageContaining("Set-Cookie header is required");
  }

  @Test
  void parseInvalidHeader() {
    assertThatIllegalArgumentException()
            .isThrownBy(() -> MockCookie.parse("BOOM"))
            .withMessageContaining("Invalid Set-Cookie header 'BOOM'");
  }

  @Test
  void parseInvalidAttribute() {
    String header = "SESSION=123; Path=";

    assertThatIllegalArgumentException()
            .isThrownBy(() -> MockCookie.parse(header))
            .withMessageContaining("No value in attribute 'Path' for Set-Cookie header '" + header + "'");
  }

  @Test
  void parseHeaderWithAttributesCaseSensitivity() {
    MockCookie cookie = MockCookie.parse("SESSION=123; domain=example.com; max-age=60; " +
            "expires=Tue, 8 Oct 2019 19:50:00 GMT; path=/; secure; httponly; samesite=Lax");

    assertCookie(cookie, "SESSION", "123");
    assertThat(cookie.getDomain()).isEqualTo("example.com");
    assertThat(cookie.getMaxAge()).isEqualTo(60);
    assertThat(cookie.getPath()).isEqualTo("/");
    assertThat(cookie.getSecure()).isTrue();
    assertThat(cookie.isHttpOnly()).isTrue();
    assertThat(cookie.getExpires()).isEqualTo(ZonedDateTime.parse("Tue, 8 Oct 2019 19:50:00 GMT",
            DateTimeFormatter.RFC_1123_DATE_TIME));
    assertThat(cookie.getSameSite()).isEqualTo("Lax");
  }

  @Test
  void setSameSiteShouldSetAttribute() {
    MockCookie cookie = new MockCookie("SESSION", "123");
    cookie.setSameSite("Strict");

    assertThat(cookie.getAttribute("samesite")).isEqualTo("Strict");
  }

  @Test
  void setExpiresShouldSetAttribute() {
    String expiresText = "Tue, 8 Oct 2019 19:50:00 GMT";
    MockCookie cookie = new MockCookie("SESSION", "123");
    cookie.setExpires(ZonedDateTime.parse(expiresText, DateTimeFormatter.RFC_1123_DATE_TIME));

    assertThat(cookie.getAttribute("expires")).isEqualTo(expiresText);
  }

  @Test
  void setSameSiteNullShouldClear() {
    MockCookie cookie = new MockCookie("SESSION", "123");
    cookie.setSameSite("Strict");
    assertThat(cookie.getSameSite()).isEqualTo("Strict");

    cookie.setSameSite(null);
    assertThat(cookie.getSameSite()).isNull();
    assertThat(cookie.getAttribute("samesite")).isNull();
  }

  @Test
  void setExpiresNullShouldClear() {
    ZonedDateTime expiresDateTime = ZonedDateTime.parse("Tue, 8 Oct 2019 19:50:00 GMT",
            DateTimeFormatter.RFC_1123_DATE_TIME);
    MockCookie cookie = new MockCookie("SESSION", "123");
    cookie.setExpires(expiresDateTime);
    assertThat(cookie.getExpires()).isEqualTo(expiresDateTime);

    cookie.setExpires(null);
    assertThat(cookie.getExpires()).isNull();
    assertThat(cookie.getAttribute("expires")).isNull();
  }

  @Test
  void setAttributeSameSiteShouldSetSameSite() {
    MockCookie cookie = new MockCookie("SESSION", "123");
    cookie.setAttribute("samesite", "Lax");

    assertThat(cookie.getSameSite()).isEqualTo("Lax");
  }

  @Test
  void setAttributeExpiresShouldSetExpires() {
    String expiresText = "Tue, 8 Oct 2019 19:50:00 GMT";
    MockCookie cookie = new MockCookie("SESSION", "123");
    cookie.setAttribute("expires", expiresText);

    assertThat(cookie.getExpires()).isEqualTo(
            ZonedDateTime.parse(expiresText, DateTimeFormatter.RFC_1123_DATE_TIME));
  }

  @Test
  void setInvalidAttributeExpiresShouldThrow() {
    MockCookie cookie = new MockCookie("SESSION", "123");
    assertThatThrownBy(() -> cookie.setAttribute("expires", "12345")).isInstanceOf(DateTimeParseException.class);
  }

  @ParameterizedTest
  @NullAndEmptySource
  @ValueSource(strings = { "with space", "with;separator", "with\r\n", "état" })
  void rejectsNamesThatAreNotHttpTokens(String name) {
    assertThatIllegalArgumentException().isThrownBy(() -> new Cookie(name, "123"));
    assertThatIllegalArgumentException().isThrownBy(() -> new Cookie("session", "123").setAttribute(name, "value"));
  }

  @Test
  void attributesAreCaseInsensitiveAndShareStateWithTypedAccessors() {
    Cookie cookie = new Cookie("__Host-session", null);
    cookie.setDomain("EXAMPLE.COM");
    cookie.setAttribute("pAtH", "/test");
    cookie.setAttribute("MAX-AGE", "+60");
    cookie.setAttribute("HTTPONLY", "true");
    cookie.setSecure(true);

    assertThat(cookie.getValue()).isNull();
    assertThat(cookie.getAttribute("DOMAIN")).isEqualTo("example.com");
    assertThat(cookie.getPath()).isEqualTo("/test");
    assertThat(cookie.getMaxAge()).isEqualTo(60);
    assertThat(cookie.getAttributes().get("Max-Age")).isEqualTo("60");
    assertThat(cookie.isHttpOnly()).isTrue();
    assertThat(cookie.getSecure()).isTrue();
    assertThatThrownBy(() -> cookie.getAttributes().put("path", "/other"))
            .isInstanceOf(UnsupportedOperationException.class);

    cookie.setAttribute("Path", null);
    cookie.setMaxAge(-1);
    cookie.setSecure(false);

    assertThat(cookie.getPath()).isNull();
    assertThat(cookie.getAttribute("max-age")).isNull();
    assertThat(cookie.getMaxAge()).isEqualTo(-1);
    assertThat(cookie.getSecure()).isFalse();
  }

  @Test
  void copiesKeepAttributesIndependent() throws Exception {
    MockCookie original = MockCookie.parse("session=abc; Path=/test; SameSite=Lax");
    MockCookie clone = (MockCookie) original.clone();
    var buffer = new ByteArrayOutputStream();
    try (var output = new ObjectOutputStream(buffer)) {
      output.writeObject(original);
    }

    MockCookie restored;
    try (var input = new ObjectInputStream(new ByteArrayInputStream(buffer.toByteArray()))) {
      restored = (MockCookie) input.readObject();
    }

    assertThat(clone).isEqualTo(original).hasSameHashCodeAs(original);
    assertThat(restored).isEqualTo(original).hasSameHashCodeAs(original);
    clone.setPath("/other");
    restored.setSameSite("Strict");

    assertThat(original.getPath()).isEqualTo("/test");
    assertThat(original.getSameSite()).isEqualTo("Lax");
  }

}
