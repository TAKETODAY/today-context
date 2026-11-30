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

package infra.http.client.config;

import org.junit.jupiter.api.Test;

import java.time.Duration;

import infra.app.config.ssl.SslAutoConfiguration;
import infra.test.context.runner.ApplicationContextRunner;
import infra.context.annotation.Bean;
import infra.context.annotation.Configuration;
import infra.context.annotation.config.AutoConfigurations;
import infra.http.client.ClientHttpRequestFactory;
import infra.http.client.HttpClientSettings;
import infra.http.client.HttpCookieHandling;
import infra.http.client.HttpRedirects;
import infra.http.client.InetAddressFilter;
import infra.http.client.JdkClientHttpRequestFactory;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
class HttpClientAutoConfigurationTests {

  private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(HttpClientAutoConfiguration.class, SslAutoConfiguration.class));

  @Test
  void createsTheConfiguredImperativeRequestFactory() {
    this.contextRunner.withConfiguration(AutoConfigurations.of(ImperativeHttpClientAutoConfiguration.class))
            .withPropertyValues("http.clients.imperative.factory=jdk")
            .run(context -> assertThat(context.getBean(ClientHttpRequestFactory.class))
                    .isInstanceOf(JdkClientHttpRequestFactory.class));
  }

  @Test
  void createsDefaultHttpClientSettings() {
    this.contextRunner.run((context) -> assertThat(context.getBean(HttpClientSettings.class))
            .isEqualTo(HttpClientSettings.defaults()));
  }

  @Test
  void appliesInetAddressFilterBeanToClientSettings() {
    InetAddressFilter filter = InetAddressFilter.externalAddresses();
    this.contextRunner.withBean(InetAddressFilter.class, () -> filter)
            .withPropertyValues("http.clients.connect-timeout=1s")
            .run(context -> {
              HttpClientSettings settings = context.getBean(HttpClientSettings.class);
              assertThat(settings.inetAddressFilter()).isSameAs(filter);
              assertThat(settings.connectTimeout()).isEqualTo(Duration.ofSeconds(1));
            });
  }

  @Test
  void createsHttpClientSettingsFromProperties() {
    this.contextRunner
            .withPropertyValues("http.clients.redirects=dont-follow", "http.clients.connect-timeout=1s",
                    "http.clients.read-timeout=2s", "http.clients.cookie-handling=disable")
            .run((context) -> assertThat(context.getBean(HttpClientSettings.class)).isEqualTo(new HttpClientSettings(
                    HttpCookieHandling.DISABLE, HttpRedirects.DONT_FOLLOW, Duration.ofSeconds(1), Duration.ofSeconds(2),
                    null)));
  }

  @Test
  void doesNotReplaceUserProvidedHttpClientSettings() {
    this.contextRunner.withUserConfiguration(TestHttpClientConfiguration.class)
            .run((context) -> assertThat(context.getBean(HttpClientSettings.class))
                    .isEqualTo(new HttpClientSettings(null, null, Duration.ofSeconds(1), Duration.ofSeconds(2), null)));
  }

  @Configuration(proxyBeanMethods = false)
  static class TestHttpClientConfiguration {

    @Bean
    HttpClientSettings httpClientSettings() {
      return HttpClientSettings.defaults().withTimeouts(Duration.ofSeconds(1), Duration.ofSeconds(2));
    }

  }

}
