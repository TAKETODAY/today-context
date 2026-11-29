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

import org.jspecify.annotations.Nullable;

import infra.context.annotation.config.DisableDIAutoConfiguration;
import infra.context.annotation.config.EnableAutoConfiguration;
import infra.context.condition.ConditionalOnMissingBean;
import infra.context.properties.EnableConfigurationProperties;
import infra.core.ssl.SslBundles;
import infra.http.client.HttpClientSettings;
import infra.http.client.InetAddressFilter;
import infra.stereotype.Component;

/**
 * {@link EnableAutoConfiguration Auto-configuration} for {@link HttpClientSettings}.
 *
 * @author Phillip Webb
 * @author <a href="https://github.com/TAKETODAY">海子 Yang</a>
 * @since 1.0
 */
@DisableDIAutoConfiguration(afterName = "infra.app.config.ssl.SslAutoConfiguration")
@EnableConfigurationProperties(HttpClientsProperties.class)
public final class HttpClientAutoConfiguration {

  @Component
  @ConditionalOnMissingBean
  public static HttpClientSettings httpClientSettings(@Nullable SslBundles sslBundles, HttpClientsProperties properties,
          @Nullable InetAddressFilter inetAddressFilter) {
    HttpClientSettings settings = inetAddressFilter != null
            ? HttpClientSettings.defaults().withInetAddressFilter(inetAddressFilter) : HttpClientSettings.defaults();
    HttpClientSettingsPropertyMapper propertyMapper = new HttpClientSettingsPropertyMapper(sslBundles, settings);
    return propertyMapper.map(properties);
  }

}
