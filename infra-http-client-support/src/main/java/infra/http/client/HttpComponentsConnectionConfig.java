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

package infra.http.client;

import org.apache.hc.client5.http.config.ConnectionConfig;

import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

final class HttpComponentsConnectionConfig {

  private HttpComponentsConnectionConfig() {
  }

  static ConnectionConfig createConnectionConfig(HttpClientSettings settings, Consumer<ConnectionConfig.Builder> customizer) {
    ConnectionConfig.Builder builder = ConnectionConfig.custom();
    if (settings.connectTimeout() != null) {
      builder.setConnectTimeout(settings.connectTimeout().toMillis(), TimeUnit.MILLISECONDS);
    }
    if (settings.readTimeout() != null) {
      builder.setSocketTimeout((int) settings.readTimeout().toMillis(), TimeUnit.MILLISECONDS);
    }
    customizer.accept(builder);
    return builder.build();
  }

}
