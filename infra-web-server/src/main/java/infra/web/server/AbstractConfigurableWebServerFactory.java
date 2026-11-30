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

package infra.web.server;

import org.jspecify.annotations.Nullable;

import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.SocketAddress;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

import infra.core.ApplicationTemp;
import infra.core.ssl.SslBundle;
import infra.core.ssl.SslBundles;
import infra.util.Assert;
import infra.util.StringUtils;

/**
 * Abstract base class for {@link ConfigurableWebServerFactory} implementations.
 *
 * @author Phillip Webb
 * @author Dave Syer
 * @author Andy Wilkinson
 * @author Stephane Nicoll
 * @author Ivan Sopov
 * @author Eddú Meléndez
 * @author Brian Clozel
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
public abstract class AbstractConfigurableWebServerFactory implements ConfigurableWebServerFactory {

  private int port = 8080;

  private @Nullable InetAddress address;

  private @Nullable SocketAddress bindAddress;

  private @Nullable Ssl ssl;

  private @Nullable SslBundles sslBundles;

  private @Nullable Compression compression;

  protected Http2 http2 = new Http2();

  private Shutdown shutdown = Shutdown.IMMEDIATE;

  private @Nullable ForwardedRequestHeaders forwardedRequestHeaders;

  private ApplicationTemp applicationTemp = ApplicationTemp.instance;

  /**
   * Return the forwarded request headers configuration.
   *
   * @return the configuration or {@code null}
   */
  public @Nullable ForwardedRequestHeaders getForwardedRequestHeaders() {
    return this.forwardedRequestHeaders;
  }

  @Override
  public void setForwardedRequestHeaders(@Nullable ForwardedRequestHeaders forwardedRequestHeaders) {
    this.forwardedRequestHeaders = forwardedRequestHeaders;
  }

  /**
   * Create a new {@link AbstractConfigurableWebServerFactory} instance.
   */
  public AbstractConfigurableWebServerFactory() {
  }

  /**
   * Create a new {@link AbstractConfigurableWebServerFactory} instance with the
   * specified port.
   *
   * @param port the port number for the web server
   */
  public AbstractConfigurableWebServerFactory(int port) {
    this.port = port;
  }

  /**
   * The port that the web server listens on.
   *
   * @return the port
   */
  public int getPort() {
    return this.port;
  }

  @Override
  public void setPort(int port) {
    this.port = port;
  }

  /**
   * Return the address that the web server binds to.
   *
   * @return the address
   */
  public @Nullable InetAddress getAddress() {
    return this.address;
  }

  @Override
  public void setAddress(@Nullable InetAddress address) {
    this.address = address;
  }

  public @Nullable Ssl getSsl() {
    return this.ssl;
  }

  @Override
  public void setSsl(@Nullable Ssl ssl) {
    this.ssl = ssl;
  }

  /**
   * Return the configured {@link SslBundles}.
   *
   * @return the {@link SslBundles} or {@code null}
   */
  public @Nullable SslBundles getSslBundles() {
    return this.sslBundles;
  }

  @Override
  public void setSslBundles(@Nullable SslBundles sslBundles) {
    this.sslBundles = sslBundles;
  }

  public Http2 getHttp2() {
    return this.http2;
  }

  @Override
  public void setHttp2(@Nullable Http2 http2) {
    this.http2 = http2 == null ? new Http2() : http2;
  }

  public @Nullable Compression getCompression() {
    return this.compression;
  }

  @Override
  public void setCompression(@Nullable Compression compression) {
    this.compression = compression;
  }

  @Override
  public void setShutdown(Shutdown shutdown) {
    this.shutdown = shutdown;
  }

  /**
   * Returns the shutdown configuration that will be applied to the server.
   *
   * @return the shutdown configuration
   */
  public Shutdown getShutdown() {
    return this.shutdown;
  }

  @Override
  public void setApplicationTemp(ApplicationTemp applicationTemp) {
    Assert.notNull(applicationTemp, "ApplicationTemp is required");
    this.applicationTemp = applicationTemp;
  }

  /**
   * Returns the application temporary directory.
   *
   * @return the application temporary directory
   */
  public ApplicationTemp getApplicationTemp() {
    return applicationTemp;
  }

  /**
   * Sets the bind address for the web server.
   *
   * @param bindAddress the bind address
   */
  @Override
  public void setBindAddress(@Nullable SocketAddress bindAddress) {
    this.bindAddress = bindAddress;
  }

  /**
   * Returns the bind address for the web server.
   *
   * @return the bind address, or {@code null} if not set
   */
  public @Nullable SocketAddress getBindAddress() {
    return bindAddress;
  }

  /**
   * Returns the bind address for the web server.
   * <p>
   * If a specific bind address has been set using {@link #setBindAddress(SocketAddress)},
   * it will be returned. Otherwise, if an address has been set using
   * {@link #setAddress(InetAddress)}, an {@link InetSocketAddress} will be created
   * using that address and the configured port. If no specific address is set,
   * a wildcard {@link InetSocketAddress} will be created using only the port.
   *
   * @return the socket address to bind to
   */
  protected final SocketAddress bindAddress() {
    SocketAddress bindAddress = getBindAddress();
    if (bindAddress == null) {
      if (getAddress() != null) {
        return new InetSocketAddress(getAddress().getHostAddress(), getPort());
      }
      return new InetSocketAddress(getPort());
    }
    return bindAddress;
  }

  /**
   * Checks if HTTP/2 support is enabled.
   *
   * @return {@code true} if HTTP/2 is enabled, {@code false} otherwise
   */
  protected final boolean isHttp2Enabled() {
    return Http2.isEnabled(getHttp2());
  }

  /**
   * Return the {@link SslBundle} that should be used with this server.
   *
   * @return the SSL bundle
   */
  protected final SslBundle getSslBundle() {
    return WebServerSslBundle.get(this.ssl, this.sslBundles);
  }

  protected final Map<String, SslBundle> getServerNameSslBundles() {
    if (ssl != null && !ssl.serverNameBundles.isEmpty()) {
      Assert.state(this.sslBundles != null, "sslBundles is required");
      HashMap<String, SslBundle> ret = new HashMap<>();
      for (var pair : ssl.serverNameBundles) {
        ret.put(pair.serverName(), sslBundles.getBundle(pair.bundle()));
      }
      return ret;
    }
    return Collections.emptyMap();
  }

  protected final void addBundleUpdateHandler(Ssl ssl, BiConsumer<@Nullable String, SslBundle> updateHandler) {
    if (sslBundles != null) {
      addBundleUpdateHandler(sslBundles, null, ssl.bundle, updateHandler);
      for (var pair : ssl.serverNameBundles) {
        addBundleUpdateHandler(sslBundles, pair.serverName(), pair.bundle(), updateHandler);
      }
    }
  }

  private void addBundleUpdateHandler(SslBundles sslBundles, @Nullable String serverName,
          @Nullable String bundleName, BiConsumer<@Nullable String, SslBundle> updateHandler) {
    if (StringUtils.hasText(bundleName)) {
      sslBundles.addBundleUpdateHandler(bundleName, sslBundle ->
              updateHandler.accept(serverName, sslBundle));
    }
  }

}
