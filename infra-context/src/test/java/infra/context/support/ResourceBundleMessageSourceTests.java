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

package infra.context.support;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.Charset;
import java.nio.charset.UnsupportedCharsetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.MissingResourceException;
import java.util.Properties;
import java.util.ResourceBundle;

import infra.beans.PropertyValues;
import infra.context.MessageSourceResolvable;
import infra.context.NoSuchMessageException;
import infra.core.i18n.LocaleContextHolder;

import static java.nio.charset.StandardCharsets.ISO_8859_1;
import static java.nio.charset.StandardCharsets.UTF_8;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatExceptionOfType;
import static org.assertj.core.api.Assertions.assertThatIllegalStateException;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
class ResourceBundleMessageSourceTests {

  @Test
  void messageAccessWithDefaultMessageSource() {
    doTestMessageAccess(false, true, false, false, false);
  }

  @Test
  void messageAccessWithDefaultMessageSourceAndMessageFormat() {
    doTestMessageAccess(false, true, false, false, true);
  }

  @Test
  void messageAccessWithDefaultMessageSourceAndFallbackToGerman() {
    doTestMessageAccess(false, true, true, true, false);
  }

  @Test
  void messageAccessWithDefaultMessageSourceAndFallbackTurnedOff() {
    doTestMessageAccess(false, false, false, false, false);
  }

  @Test
  void messageAccessWithDefaultMessageSourceAndFallbackTurnedOffAndFallbackToGerman() {
    doTestMessageAccess(false, false, true, true, false);
  }

  @Test
  void messageAccessWithReloadableMessageSource() {
    doTestMessageAccess(true, true, false, false, false);
  }

  @Test
  void messageAccessWithReloadableMessageSourceAndMessageFormat() {
    doTestMessageAccess(true, true, false, false, true);
  }

  @Test
  void messageAccessWithReloadableMessageSourceAndFallbackToGerman() {
    doTestMessageAccess(true, true, true, true, false);
  }

  @Test
  void messageAccessWithReloadableMessageSourceAndFallbackTurnedOff() {
    doTestMessageAccess(true, false, false, false, false);
  }

  @Test
  void messageAccessWithReloadableMessageSourceAndFallbackTurnedOffAndFallbackToGerman() {
    doTestMessageAccess(true, false, true, true, false);
  }

  protected void doTestMessageAccess(
          boolean reloadable, boolean fallbackToSystemLocale,
          boolean expectGermanFallback, boolean useCodeAsDefaultMessage, boolean alwaysUseMessageFormat) {

    StaticApplicationContext ac = new StaticApplicationContext();
    if (reloadable) {
      StaticApplicationContext parent = new StaticApplicationContext();
      parent.refresh();
      ac.setParent(parent);
    }

    PropertyValues pvs = new PropertyValues();
    String basepath = "infra/context/support/";
    String[] basenames;
    if (reloadable) {
      basenames = new String[] {
              "classpath:" + basepath + "messages",
              "classpath:" + basepath + "more-messages" };
    }
    else {
      basenames = new String[] {
              basepath + "messages",
              basepath + "more-messages" };
    }
    pvs.add("basenames", basenames);
    if (!fallbackToSystemLocale) {
      pvs.add("fallbackToSystemLocale", Boolean.FALSE);
    }
    if (useCodeAsDefaultMessage) {
      pvs.add("useCodeAsDefaultMessage", Boolean.TRUE);
    }
    if (alwaysUseMessageFormat) {
      pvs.add("alwaysUseMessageFormat", Boolean.TRUE);
    }
    Class<?> clazz = reloadable ? ReloadableResourceBundleMessageSource.class : ResourceBundleMessageSource.class;
    ac.registerSingleton("messageSource", clazz, pvs);
    ac.refresh();

    Locale.setDefault(expectGermanFallback ? Locale.GERMAN : Locale.CANADA);
    assertThat(ac.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    Object expected = (fallbackToSystemLocale && expectGermanFallback ? "nachricht2" : "message2");
    assertThat(ac.getMessage("code2", null, Locale.ENGLISH)).isEqualTo(expected);

    assertThat(ac.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
    assertThat(ac.getMessage("code2", null, new Locale("DE", "at"))).isEqualTo("nochricht2");
    assertThat(ac.getMessage("code2", null, new Locale("DE", "at", "oo"))).isEqualTo("noochricht2");

    if (reloadable) {
      assertThat(ac.getMessage("code2", null, Locale.GERMANY)).isEqualTo("nachricht2xml");
    }

    MessageSourceAccessor accessor = new MessageSourceAccessor(ac);
    LocaleContextHolder.setLocale(new Locale("DE", "at"));
    try {
      assertThat(accessor.getMessage("code2")).isEqualTo("nochricht2");
    }
    finally {
      LocaleContextHolder.setLocale(null);
    }

    assertThat(ac.getMessage("code3", null, Locale.ENGLISH)).isEqualTo("message3");
    MessageSourceResolvable resolvable = new DefaultMessageSourceResolvable("code3");
    assertThat(ac.getMessage(resolvable, Locale.ENGLISH)).isEqualTo("message3");
    resolvable = new DefaultMessageSourceResolvable(new String[] { "code4", "code3" });
    assertThat(ac.getMessage(resolvable, Locale.ENGLISH)).isEqualTo("message3");

    assertThat(ac.getMessage("code3", null, Locale.ENGLISH)).isEqualTo("message3");
    resolvable = new DefaultMessageSourceResolvable(new String[] { "code4", "code3" });
    assertThat(ac.getMessage(resolvable, Locale.ENGLISH)).isEqualTo("message3");

    Object[] args = new Object[] { "Hello", new DefaultMessageSourceResolvable(new String[] { "code1" }) };
    assertThat(ac.getMessage("hello", args, Locale.ENGLISH)).isEqualTo("Hello, message1");

    // test default message without and with args
    assertThat(ac.getMessage(null, null, null, Locale.ENGLISH)).isNull();
    assertThat(ac.getMessage(null, null, "default", Locale.ENGLISH)).isEqualTo("default");
    assertThat(ac.getMessage(null, args, "default", Locale.ENGLISH)).isEqualTo("default");
    assertThat(ac.getMessage(null, null, "{0}, default", Locale.ENGLISH)).isEqualTo("{0}, default");
    assertThat(ac.getMessage(null, args, "{0}, default", Locale.ENGLISH)).isEqualTo("Hello, default");

    // test resolvable with default message, without and with args
    resolvable = new DefaultMessageSourceResolvable(null, null, "default");
    assertThat(ac.getMessage(resolvable, Locale.ENGLISH)).isEqualTo("default");
    resolvable = new DefaultMessageSourceResolvable(null, args, "default");
    assertThat(ac.getMessage(resolvable, Locale.ENGLISH)).isEqualTo("default");
    resolvable = new DefaultMessageSourceResolvable(null, null, "{0}, default");
    assertThat(ac.getMessage(resolvable, Locale.ENGLISH)).isEqualTo("{0}, default");
    resolvable = new DefaultMessageSourceResolvable(null, args, "{0}, default");
    assertThat(ac.getMessage(resolvable, Locale.ENGLISH)).isEqualTo("Hello, default");

    // test message args
    assertThat(ac.getMessage("hello", new Object[] { "Arg1", "Arg2" }, Locale.ENGLISH)).isEqualTo("Arg1, Arg2");
    assertThat(ac.getMessage("hello", null, Locale.ENGLISH)).isEqualTo("{0}, {1}");

    if (alwaysUseMessageFormat) {
      assertThat(ac.getMessage("escaped", null, Locale.ENGLISH)).isEqualTo("I'm");
    }
    else {
      assertThat(ac.getMessage("escaped", null, Locale.ENGLISH)).isEqualTo("I''m");
    }
    assertThat(ac.getMessage("escaped", new Object[] { "some arg" }, Locale.ENGLISH)).isEqualTo("I'm");

    if (useCodeAsDefaultMessage) {
      assertThat(ac.getMessage("code4", null, Locale.GERMAN)).isEqualTo("code4");
    }
    else {
      assertThatExceptionOfType(NoSuchMessageException.class).isThrownBy(() ->
              ac.getMessage("code4", null, Locale.GERMAN));
    }
  }

  @Test
  @SuppressWarnings("resource")
  void defaultApplicationContextMessageSource() {
    GenericApplicationContext ac = new GenericApplicationContext();
    ac.refresh();
    assertThat(ac.getMessage("code1", null, "default", Locale.ENGLISH)).isEqualTo("default");
    assertThat(ac.getMessage("code1", new Object[] { "value" }, "default {0}", Locale.ENGLISH)).isEqualTo("default value");
    ac.close();
    assertThatIllegalStateException().isThrownBy(() -> ac.getMessage("code1", null, "default", Locale.ENGLISH));
  }

  @Test
  @SuppressWarnings("resource")
  void defaultApplicationContextMessageSourceWithParent() {
    GenericApplicationContext ac = new GenericApplicationContext();
    GenericApplicationContext parent = new GenericApplicationContext();
    parent.refresh();
    ac.setParent(parent);
    ac.refresh();
    assertThat(ac.getMessage("code1", null, "default", Locale.ENGLISH)).isEqualTo("default");
    assertThat(ac.getMessage("code1", new Object[] { "value" }, "default {0}", Locale.ENGLISH)).isEqualTo("default value");
    ac.close();
    assertThatIllegalStateException().isThrownBy(() -> ac.getMessage("code1", null, "default", Locale.ENGLISH));
  }

  @Test
  @SuppressWarnings("resource")
  void staticApplicationContextMessageSourceWithStaticParent() {
    StaticApplicationContext ac = new StaticApplicationContext();
    StaticApplicationContext parent = new StaticApplicationContext();
    parent.refresh();
    ac.setParent(parent);
    ac.refresh();
    assertThat(ac.getMessage("code1", null, "default", Locale.ENGLISH)).isEqualTo("default");
    assertThat(ac.getMessage("code1", new Object[] { "value" }, "default {0}", Locale.ENGLISH)).isEqualTo("default value");
    ac.close();
    assertThatIllegalStateException().isThrownBy(() -> ac.getMessage("code1", null, "default", Locale.ENGLISH));
  }

  @Test
  @SuppressWarnings("resource")
  void staticApplicationContextMessageSourceWithDefaultParent() {
    StaticApplicationContext ac = new StaticApplicationContext();
    GenericApplicationContext parent = new GenericApplicationContext();
    parent.refresh();
    ac.setParent(parent);
    ac.refresh();
    assertThat(ac.getMessage("code1", null, "default", Locale.ENGLISH)).isEqualTo("default");
    assertThat(ac.getMessage("code1", new Object[] { "value" }, "default {0}", Locale.ENGLISH)).isEqualTo("default value");
    ac.close();
    assertThatIllegalStateException().isThrownBy(() -> ac.getMessage("code1", null, "default", Locale.ENGLISH));
  }

  @Test
  void resourceBundleMessageSourceStandalone() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void missingBundleDoesNotPreventLookupInLaterBundlesOrTheParent() {
    var parent = new StaticMessageSource();
    parent.addMessage("parentOnly", Locale.ENGLISH, "From parent: {0}");
    var source = new ResourceBundleMessageSource();
    source.setBasenames("infra/context/support/nonexistent-messages", "infra/context/support/messages");
    source.setFallbackToSystemLocale(false);
    source.setParentMessageSource(parent);

    assertThat(source.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(source.getMessage("hello", new Object[] { "one", "two" }, Locale.ENGLISH)).isEqualTo("one, two");
    assertThat(source.getMessage("hello", new Object[] { "three", "four" }, Locale.ENGLISH)).isEqualTo("three, four");
    assertThat(source.getMessage("parentOnly", new Object[] { "value" }, Locale.ENGLISH)).isEqualTo("From parent: value");
  }

  @Test
  void resolvesFormattedMessagesForALocaleThatIsNotInstalled() {
    var source = new ResourceBundleMessageSource();
    source.setBasename("infra/context/support/messages");
    source.setFallbackToSystemLocale(false);
    var locale = Locale.forLanguageTag("en-x-infra-test");

    assertThat(source.getMessage("hello", new Object[] { "first", "second" }, locale)).isEqualTo("first, second");
    assertThat(source.getMessage("missing", new Object[] { "value" }, "default {0}", locale)).isEqualTo("default value");
  }

  @Test
  void reloadsAnExpiredBundleAndItsMessageFormat(@TempDir Path directory) throws IOException {
    var bundle = directory.resolve("reloadable-messages.properties");
    Files.writeString(bundle, "greeting=Café {0}\n", UTF_8);
    Files.setLastModifiedTime(bundle, FileTime.from(Instant.EPOCH.plusSeconds(1)));

    try (var loader = new URLClassLoader(new URL[] { directory.toUri().toURL() }, null)) {
      var source = new ResourceBundleMessageSource();
      source.setBeanClassLoader(getClass().getClassLoader());
      source.setBundleClassLoader(loader);
      source.setBasename("reloadable-messages");
      source.setFallbackToSystemLocale(false);
      source.setDefaultCharset(null);
      source.setCacheMillis(0);

      assertThat(source.getMessage("greeting", new Object[] { "Alice" }, Locale.ROOT)).isEqualTo("Café Alice");
      assertThat(source.getMessage("greeting", new Object[] { "Bob" }, Locale.ROOT)).isEqualTo("Café Bob");

      Files.writeString(bundle, "greeting=Updated {0}\n", UTF_8);
      Files.setLastModifiedTime(bundle, FileTime.from(Instant.now().plus(1, ChronoUnit.DAYS)));

      assertThat(source.getMessage("greeting", new Object[] { "Alice" }, Locale.ROOT)).isEqualTo("Updated Alice");
    }
  }

  @Test
  void resourceBundleMessageSourceWithWhitespaceInBasename() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("  infra/context/support/messages  ");
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }


  @Test
  void resourceBundleMessageSourceWithDefaultCharset() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setDefaultCharset(ISO_8859_1);
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void reloadableResourceBundleMessageSourceStandalone() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithCacheSeconds() throws InterruptedException {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setCacheMillis(100);
    // Initial cache attempt
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
    Thread.sleep(200);
    // Late enough for a re-cache attempt
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithNonConcurrentRefresh() throws InterruptedException {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setCacheMillis(100);
    ms.setConcurrentRefresh(false);
    // Initial cache attempt
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
    Thread.sleep(200);
    // Late enough for a re-cache attempt
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithCommonMessages() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    Properties commonMessages = new Properties();
    commonMessages.setProperty("warning", "Do not do {0}");
    ms.setCommonMessages(commonMessages);
    ms.setBasename("infra/context/support/messages");
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
    assertThat(ms.getMessage("warning", new Object[] { "this" }, Locale.ENGLISH)).isEqualTo("Do not do this");
    assertThat(ms.getMessage("warning", new Object[] { "that" }, Locale.GERMAN)).isEqualTo("Do not do that");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithWhitespaceInBasename() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("  infra/context/support/messages  ");
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithDefaultCharset() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setDefaultCharset(ISO_8859_1);
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithInappropriateDefaultCharsetName() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setDefaultCharset(Charset.forName("unicode"));
    Properties fileCharsets = new Properties();
    fileCharsets.setProperty("infra/context/support/messages_de", "unicode");
    ms.setFileEncodings(fileCharsets);
    ms.setFallbackToSystemLocale(false);
    assertThatExceptionOfType(NoSuchMessageException.class).isThrownBy(() ->
            ms.getMessage("code1", null, Locale.ENGLISH));
  }

  @Test
  void reloadableResourceBundleMessageSourceWithInappropriateEnglishCharset() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setFallbackToSystemLocale(false);
    Properties fileCharsets = new Properties();
    fileCharsets.setProperty("infra/context/support/messages", "unicode");
    ms.setFileEncodings(fileCharsets);
    assertThatExceptionOfType(NoSuchMessageException.class).isThrownBy(() ->
            ms.getMessage("code1", null, Locale.ENGLISH));
  }

  @Test
  void reloadableResourceBundleMessageSourceWithInappropriateGermanCharset() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setFallbackToSystemLocale(false);
    Properties fileCharsets = new Properties();
    fileCharsets.setProperty("infra/context/support/messages_de", "unicode");
    ms.setFileEncodings(fileCharsets);
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("message2");
  }

  @Test
  void reloadableResourceBundleMessageSourceFileNameCalculation() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();

    List<String> filenames = ms.calculateFilenamesForLocale("messages", Locale.ENGLISH);
    assertThat(filenames).containsExactly("messages_en");

    filenames = ms.calculateFilenamesForLocale("messages", Locale.UK);
    assertThat(filenames).containsExactly("messages_en_GB", "messages_en");

    filenames = ms.calculateFilenamesForLocale("messages", new Locale("en", "GB", "POSIX"));
    assertThat(filenames).containsExactly("messages_en_GB_POSIX", "messages_en_GB", "messages_en");

    filenames = ms.calculateFilenamesForLocale("messages", new Locale("en", "", "POSIX"));
    assertThat(filenames).containsExactly("messages_en__POSIX", "messages_en");

    filenames = ms.calculateFilenamesForLocale("messages", new Locale("", "UK", "POSIX"));
    assertThat(filenames).containsExactly("messages__UK_POSIX", "messages__UK");

    filenames = ms.calculateFilenamesForLocale("messages", new Locale("", "", "POSIX"));
    assertThat(filenames).isEmpty();
  }

  @Test
  void reloadableResourceBundleMessageSourceWithCustomFileExtensions() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    ms.setFileExtensions(List.of(".toskip", ".custom"));
    assertThat(ms.getMessage("code1", null, Locale.ENGLISH)).isEqualTo("message1");
    assertThat(ms.getMessage("code2", null, Locale.GERMAN)).isEqualTo("nachricht2");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithEmptyCustomFileExtensions() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    assertThatThrownBy(() -> ms.setFileExtensions(Collections.emptyList()))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("At least one file extension is required");
  }

  @Test
  void reloadableResourceBundleMessageSourceWithInvalidCustomFileExtensions() {
    ReloadableResourceBundleMessageSource ms = new ReloadableResourceBundleMessageSource();
    assertThatThrownBy(() -> ms.setFileExtensions(List.of("invalid")))
            .isInstanceOf(IllegalArgumentException.class)
            .hasMessage("File extension 'invalid' should start with '.'");
  }

  @Test
  void messageSourceResourceBundle() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    MessageSourceResourceBundle rbe = new MessageSourceResourceBundle(ms, Locale.ENGLISH);
    assertThat(rbe.getString("code1")).isEqualTo("message1");
    assertThat(rbe.containsKey("code1")).isTrue();
    MessageSourceResourceBundle rbg = new MessageSourceResourceBundle(ms, Locale.GERMAN);
    assertThat(rbg.getString("code2")).isEqualTo("nachricht2");
    assertThat(rbg.containsKey("code2")).isTrue();
  }

  @Test
  void messageSourceResourceBundleLocale() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");

    MessageSourceResourceBundle bundle = new MessageSourceResourceBundle(ms, Locale.GERMAN);
    assertThat(bundle.getLocale()).isEqualTo(Locale.GERMAN);
  }

  @Test
  void messageSourceResourceBundleWithMissingKey() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");

    MessageSourceResourceBundle bundle = new MessageSourceResourceBundle(ms, Locale.ENGLISH);
    assertThat(bundle.containsKey("nonexistent")).isFalse();
    assertThatExceptionOfType(MissingResourceException.class)
            .isThrownBy(() -> bundle.getString("nonexistent"));
  }

  @Test
  void messageSourceResourceBundleGetKeys() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");

    MessageSourceResourceBundle bundle = new MessageSourceResourceBundle(ms, Locale.ENGLISH);
    assertThatExceptionOfType(UnsupportedOperationException.class)
            .isThrownBy(bundle::getKeys)
            .withMessage("MessageSourceResourceBundle does not support enumerating its keys");
  }

  @Test
  void messageSourceResourceBundleNullSource() {
    assertThatExceptionOfType(IllegalArgumentException.class)
            .isThrownBy(() -> new MessageSourceResourceBundle(null, Locale.ENGLISH))
            .withMessage("MessageSource is required");
  }

  @Test
  void messageSourceResourceBundleWithParent() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");

    // 创建一个父 ResourceBundle
    ResourceBundle parent = ResourceBundle.getBundle("infra/context/support/more-messages");
    MessageSourceResourceBundle bundle = new MessageSourceResourceBundle(ms, Locale.ENGLISH, parent);

    // 测试从 MessageSource 获取消息
    assertThat(bundle.getString("code1")).isEqualTo("message1");

    // 测试从父 bundle 获取消息
    assertThat(bundle.getString("hello")).isEqualTo("{0}, {1}");
  }

  @Test
  void messageSourceResourceBundleHandleGetObject() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");
    MessageSourceResourceBundle bundle = new MessageSourceResourceBundle(ms, Locale.ENGLISH);

    // 测试成功获取对象
    assertThat(bundle.handleGetObject("code1")).isEqualTo("message1");

    // 测试获取不存在的键
    assertThat(bundle.handleGetObject("nonexistent")).isNull();
  }

  @Test
  void messageSourceResourceBundleWithDifferentLocales() {
    ResourceBundleMessageSource ms = new ResourceBundleMessageSource();
    ms.setBasename("infra/context/support/messages");

    // 测试英文消息
    MessageSourceResourceBundle bundleEn = new MessageSourceResourceBundle(ms, Locale.ENGLISH);
    assertThat(bundleEn.getString("code1")).isEqualTo("message1");

    // 测试德文消息
    MessageSourceResourceBundle bundleDe = new MessageSourceResourceBundle(ms, Locale.GERMAN);
    assertThat(bundleDe.getString("code2")).isEqualTo("nachricht2");

    // 测试特定区域的德文消息
    MessageSourceResourceBundle bundleDeAt = new MessageSourceResourceBundle(ms, new Locale("de", "AT"));
    assertThat(bundleDeAt.getString("code2")).isEqualTo("nochricht2");
  }

  @AfterEach
  void tearDown() {
    ResourceBundle.clearCache();
  }

}
