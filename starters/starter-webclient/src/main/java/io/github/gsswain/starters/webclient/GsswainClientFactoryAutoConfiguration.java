package io.github.gsswain.starters.webclient;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

/** Auto-configures {@link GsswainHttpClientFactory} for building named HTTP clients. */
@AutoConfiguration(
    after = {ReactiveWebClientAutoConfiguration.class, BlockingRestClientAutoConfiguration.class})
@EnableConfigurationProperties(WebClientStarterProperties.class)
public class GsswainClientFactoryAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public GsswainHttpClientFactory gsswainHttpClientFactory(
      WebClientStarterProperties properties,
      ObjectProvider<WebClient.Builder> webClientBuilderProvider,
      ObjectProvider<RestClient.Builder> restClientBuilderProvider) {
    return new DefaultGsswainHttpClientFactory(
        properties, webClientBuilderProvider, restClientBuilderProvider);
  }
}
