package io.github.gsswain.starters.webflux;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.reactor.netty.NettyReactiveWebServerFactory;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.context.annotation.Bean;

/** Auto-configures Reactor Netty HTTP/2 stream limits for WebFlux applications. */
@AutoConfiguration
@ConditionalOnWebApplication(type = Type.REACTIVE)
@ConditionalOnClass(NettyReactiveWebServerFactory.class)
@EnableConfigurationProperties(WebFluxStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.webflux.http2",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebFluxNettyHttp2AutoConfiguration {

  /**
   * Customizes Reactor Netty HTTP/2 settings with a safe {@code maxConcurrentStreams} limit.
   *
   * @param properties WebFlux starter properties
   * @return Netty web server factory customizer
   */
  @Bean
  @ConditionalOnMissingBean(name = "gsswainNettyHttp2WebServerFactoryCustomizer")
  public WebServerFactoryCustomizer<NettyReactiveWebServerFactory>
      gsswainNettyHttp2WebServerFactoryCustomizer(WebFluxStarterProperties properties) {
    long maxStreams = properties.http2().maxConcurrentStreams();
    return factory ->
        factory.addServerCustomizers(
            httpServer -> httpServer.http2Settings(spec -> spec.maxConcurrentStreams(maxStreams)));
  }
}
