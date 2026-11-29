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

package infra.web.server.netty.config;

import org.jspecify.annotations.Nullable;

import java.util.List;
import java.util.concurrent.Executor;

import infra.aot.hint.MemberCategory;
import infra.aot.hint.RuntimeHints;
import infra.aot.hint.RuntimeHintsRegistrar;
import infra.beans.BeanUtils;
import infra.beans.factory.annotation.Qualifier;
import infra.beans.factory.config.BeanDefinition;
import infra.context.ApplicationContext;
import infra.context.annotation.Configuration;
import infra.context.annotation.Import;
import infra.context.annotation.ImportRuntimeHints;
import infra.context.annotation.Lazy;
import infra.context.annotation.Role;
import infra.context.annotation.config.AutoConfigureOrder;
import infra.context.annotation.config.DisableDIAutoConfiguration;
import infra.context.annotation.config.EnableAutoConfiguration;
import infra.context.condition.ConditionalOnBooleanProperty;
import infra.context.condition.ConditionalOnClass;
import infra.context.condition.ConditionalOnMissingBean;
import infra.context.condition.ConditionalOnWebApplication;
import infra.context.condition.ConditionalOnWebApplication.Type;
import infra.context.properties.EnableConfigurationProperties;
import infra.core.ApplicationTemp;
import infra.core.Ordered;
import infra.scheduling.concurrent.ThreadPoolTaskExecutor;
import infra.stereotype.Component;
import infra.util.ClassUtils;
import infra.util.DataSize;
import infra.web.DispatcherHandler;
import infra.web.config.ErrorMvcAutoConfiguration;
import infra.web.multipart.MultipartParser;
import infra.web.multipart.parsing.DefaultMultipartParser;
import infra.web.multipart.parsing.ProgressListener;
import infra.web.server.HttpRequestExecutor;
import infra.web.server.SimpleHttpRequestExecutor;
import infra.web.server.Ssl;
import infra.web.server.config.ServerProperties;
import infra.web.server.config.WebServerConfiguration;
import infra.web.server.error.SendErrorHandler;
import infra.web.server.netty.ChannelConfigurer;
import infra.web.server.netty.HttpTrafficHandler;
import infra.web.server.netty.NettyRequestConfig;
import infra.web.server.netty.NettyRequestUpgradeStrategy;
import infra.web.server.netty.NettyServerProperties;
import infra.web.server.netty.NettyWebServerFactory;
import infra.web.server.netty.ServerBootstrapCustomizer;
import infra.web.socket.server.RequestUpgradeStrategy;
import io.netty.channel.ChannelHandler;
import io.netty.handler.codec.http.websocketx.WebSocketDecoderConfig;

import static infra.scheduling.config.TaskExecutionAutoConfiguration.APPLICATION_TASK_EXECUTOR_BEAN_NAME;

/**
 * {@link EnableAutoConfiguration Auto-configuration} for a netty web server.
 *
 * @author <a href="https://github.com/TAKETODAY">Harry Yang</a>
 * @since 1.0
 */
@Lazy
@Role(BeanDefinition.ROLE_INFRASTRUCTURE)
@AutoConfigureOrder(Ordered.HIGHEST_PRECEDENCE)
@ConditionalOnWebApplication(type = Type.MVC)
@Import(WebServerConfiguration.class)
@EnableConfigurationProperties({ ServerProperties.class, NettyServerProperties.class })
@DisableDIAutoConfiguration(after = ErrorMvcAutoConfiguration.class,
        afterName = "infra.scheduling.config.TaskExecutionAutoConfiguration")
public final class NettyWebServerFactoryAutoConfiguration {

  private static final String NETTY_SERVICE_TASK_EXECUTOR_BEAN_NAME = "nettyServiceTaskExecutor";

  private static final String VirtualThreadHttpRequestExecutorClassName = "infra.web.server.support.VirtualThreadHttpRequestExecutor";

  @Component
  @ConditionalOnMissingBean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public static ChannelHandler httpTrafficHandler(ApplicationContext context,
          NettyRequestConfig requestConfig, DispatcherHandler dispatcherHandler, HttpRequestExecutor executor) {
    return new HttpTrafficHandler(requestConfig, context, dispatcherHandler, executor);
  }

  @ImportRuntimeHints(VirtualThreadHints.class)
  @Component
  @ConditionalOnMissingBean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public static HttpRequestExecutor httpRequestExecutor(ServerProperties serverProperties,
          @Qualifier(APPLICATION_TASK_EXECUTOR_BEAN_NAME) @Nullable Executor executor,
          @Qualifier(NETTY_SERVICE_TASK_EXECUTOR_BEAN_NAME) @Nullable ThreadPoolTaskExecutor defaultTaskExecutor) {
    if (serverProperties.useVirtualThreads) {
      return BeanUtils.newInstance(VirtualThreadHttpRequestExecutorClassName, ClassUtils.getDefaultClassLoader());
    }
    if (executor == null) {
      executor = defaultTaskExecutor;
    }
    return new SimpleHttpRequestExecutor(executor);
  }

  @Component(NETTY_SERVICE_TASK_EXECUTOR_BEAN_NAME)
  @ConditionalOnMissingBean(name = APPLICATION_TASK_EXECUTOR_BEAN_NAME)
  @ConditionalOnBooleanProperty(prefix = "server", name = "use-virtual-threads",
          havingValue = false, matchIfMissing = true)
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public static ThreadPoolTaskExecutor nettyServiceTaskExecutor(NettyServerProperties nettyServerProperties) {
    return createDefaultTaskExecutor(nettyServerProperties.httpRequestExecutor);
  }

  private static ThreadPoolTaskExecutor createDefaultTaskExecutor(NettyServerProperties.HttpRequestExecutor config) {
    ThreadPoolTaskExecutor taskExecutor = new ThreadPoolTaskExecutor();
    taskExecutor.setQueueCapacity(config.queueCapacity);
    taskExecutor.setCorePoolSize(config.coreSize);
    taskExecutor.setMaxPoolSize(config.maxSize);
    taskExecutor.setAllowCoreThreadTimeOut(config.allowCoreThreadTimeOut);
    taskExecutor.setKeepAliveSeconds((int) config.keepAlive.toSeconds());
    taskExecutor.setThreadNamePrefix(config.threadNamePrefix);
    return taskExecutor;
  }

  /**
   * Netty Server
   */
  @Component
  @ConditionalOnMissingBean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public static NettyWebServerFactory nettyWebServerFactory(
          NettyServerProperties nettyServerProperties, @Nullable ChannelConfigurer channelConfigurer,
          @Nullable List<ServerBootstrapCustomizer> customizers, ChannelHandler httpTrafficHandler) {

    NettyWebServerFactory factory = new NettyWebServerFactory();
    factory.applyFrom(nettyServerProperties);
    factory.setBootstrapCustomizers(customizers);
    factory.setChannelConfigurer(channelConfigurer);
    factory.setHttpTrafficHandler(httpTrafficHandler);
    return factory;
  }

  @Component
  @ConditionalOnMissingBean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public static NettyRequestConfig nettyRequestConfig(ServerProperties server,
          NettyServerProperties netty, SendErrorHandler sendErrorHandler,
          MultipartParser multipartParser, List<NettyRequestConfigCustomizer> customizers) {

    var builder = NettyRequestConfig.forBuilder(Ssl.isEnabled(server.ssl))
            .multipartParser(multipartParser)
            .sendErrorHandler(sendErrorHandler)
            .maxContentLength(netty.maxContentLength.toBytes())
            .dataReceivedQueueCapacity(netty.dataReceivedQueueCapacity)
            .manualBodyRead(!netty.autoRead);

    for (NettyRequestConfigCustomizer customizer : customizers) {
      customizer.customize(builder);
    }
    return builder.build();
  }

  @Component
  @ConditionalOnMissingBean
  @Role(BeanDefinition.ROLE_INFRASTRUCTURE)
  public static MultipartParser multipartParser(ServerProperties properties,
          @Nullable ApplicationTemp applicationTemp, @Nullable ProgressListener progressListener) {
    var config = properties.multipart;
    DefaultMultipartParser multipartParser = new DefaultMultipartParser();

    multipartParser.setTempRepository(config.computeTempRepository(applicationTemp));
    multipartParser.setMaxFields(config.maxFields);
    multipartParser.setDeleteOnExit(config.deleteOnExit);
    multipartParser.setProgressListener(progressListener);
    multipartParser.setDefaultCharset(config.defaultCharset);
    multipartParser.setThreshold(config.fieldSizeThreshold.toBytes());
    multipartParser.setMaxHeaderSize(config.maxHeaderSize.toBytesInt());
    multipartParser.setParsingBufferSize(config.parsingBufferSize.toBytesInt());
    return multipartParser;
  }

  @Configuration(proxyBeanMethods = false)
  @ConditionalOnClass(RequestUpgradeStrategy.class)
  public static class WebSocket {

    @Component
    @ConditionalOnMissingBean
    public static RequestUpgradeStrategy nettyRequestUpgradeStrategy(WebSocketDecoderConfig config) {
      return new NettyRequestUpgradeStrategy(config);
    }

    @Component
    @ConditionalOnMissingBean
    public static WebSocketDecoderConfig webSocketDecoderConfig() {
      return WebSocketDecoderConfig.newBuilder()
              .maxFramePayloadLength(DataSize.ofKilobytes(512).bytes().intValue())
              .expectMaskedFrames(true)
              .allowMaskMismatch(false)
              .allowExtensions(false)
              .closeOnProtocolViolation(true)
              .withUTF8Validator(true)
              .build();
    }

  }

  static class VirtualThreadHints implements RuntimeHintsRegistrar {

    @Override
    public void registerHints(RuntimeHints hints, @Nullable ClassLoader classLoader) {
      hints.reflection().registerTypeIfPresent(classLoader, VirtualThreadHttpRequestExecutorClassName, MemberCategory.INVOKE_PUBLIC_CONSTRUCTORS);
    }
  }

}
