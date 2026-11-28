package io.github.gsswain.starters.webclient;

import com.google.protobuf.Message;
import io.micrometer.observation.ObservationRegistry;
import io.netty.channel.ChannelOption;
import io.netty.handler.timeout.ReadTimeoutHandler;
import io.netty.handler.timeout.WriteTimeoutHandler;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.http.codec.protobuf.ProtobufDecoder;
import org.springframework.http.codec.protobuf.ProtobufEncoder;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.HttpProtocol;
import reactor.netty.http.client.HttpClient;
import reactor.netty.resources.ConnectionProvider;

/**
 * Auto-configures reactive {@link WebClient} with Reactor Netty HTTP/2, connection pooling, bounded
 * timeouts, Protobuf codecs, and Micrometer/OpenTelemetry W3C trace propagation.
 */
@AutoConfiguration(
    beforeName = "org.springframework.boot.webclient.autoconfigure.WebClientAutoConfiguration")
@ConditionalOnClass({WebClient.class, HttpClient.class})
@EnableConfigurationProperties(WebClientStarterProperties.class)
public class ReactiveWebClientAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(name = "gsswainReactorClientHttpConnector")
  public ReactorClientHttpConnector gsswainReactorClientHttpConnector(
      WebClientStarterProperties properties) {
    HttpClient httpClient =
        buildReactorHttpClient(
            properties.http2(), properties.timeouts(), properties.pool(), "gsswain-webclient");
    return new ReactorClientHttpConnector(httpClient);
  }

  @Bean
  @ConditionalOnMissingBean(name = "gsswainWebClientCustomizer")
  public WebClientCustomizer gsswainWebClientCustomizer(
      WebClientStarterProperties properties,
      ReactorClientHttpConnector connector,
      ObjectProvider<ObservationRegistry> observationRegistryProvider) {
    return builder -> {
      builder.clientConnector(connector);
      int maxBytes = Math.toIntExact(properties.protobuf().maxInMemorySize().toBytes());
      builder.codecs(codecs -> {
        codecs.defaultCodecs().maxInMemorySize(maxBytes);
        if (properties.protobuf().enabled() && isProtobufPresent()) {
          var decoder = new ProtobufDecoder();
          decoder.setMaxMessageSize(maxBytes);
          codecs.customCodecs().register(decoder);
          codecs.customCodecs().register(new ProtobufEncoder());
        }
      });
      if (properties.observability().enabled()) {
        observationRegistryProvider.ifAvailable(builder::observationRegistry);
      }
    };
  }

  static HttpClient buildReactorHttpClient(
      WebClientStarterProperties.Http2 http2,
      WebClientStarterProperties.Timeouts timeouts,
      WebClientStarterProperties.Pool pool,
      String poolName) {
    ConnectionProvider provider =
        ConnectionProvider.builder(poolName)
            .maxConnections(pool.maxConnections())
            .maxIdleTime(pool.maxIdleTime())
            .maxLifeTime(pool.maxLifeTime())
            .pendingAcquireTimeout(pool.pendingAcquireTimeout())
            .build();

    HttpProtocol[] protocols = resolveProtocols(http2);
    int connectMs = Math.toIntExact(timeouts.connect().toMillis());
    long readMs = timeouts.read().toMillis();
    long writeMs = timeouts.write().toMillis();

    return HttpClient.create(provider)
        .protocol(protocols)
        .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, connectMs)
        .responseTimeout(timeouts.response())
        .doOnConnected(conn -> {
          conn.addHandlerLast(new ReadTimeoutHandler(readMs, TimeUnit.MILLISECONDS));
          conn.addHandlerLast(new WriteTimeoutHandler(writeMs, TimeUnit.MILLISECONDS));
        });
  }

  static HttpProtocol[] resolveProtocols(WebClientStarterProperties.Http2 http2) {
    if (!http2.enabled()) {
      return new HttpProtocol[] {HttpProtocol.HTTP11};
    }
    if (http2.h2cPriorKnowledge()) {
      return new HttpProtocol[] {HttpProtocol.H2C};
    }
    return new HttpProtocol[] {HttpProtocol.H2, HttpProtocol.H2C, HttpProtocol.HTTP11};
  }

  private static boolean isProtobufPresent() {
    try {
      Class.forName(
          Message.class.getName(),
          false,
          ReactiveWebClientAutoConfiguration.class.getClassLoader());
      return true;
    } catch (ClassNotFoundException ex) {
      return false;
    }
  }
}
