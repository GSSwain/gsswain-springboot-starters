package io.github.gsswain.starters.webclient;

import java.util.Objects;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

/**
 * Default {@link GsswainHttpClientFactory} that clones prototype {@link WebClient.Builder} / {@link
 * RestClient.Builder} beans and applies per-client base URL, timeout, and HTTP/2 overrides cleanly.
 */
public class DefaultGsswainHttpClientFactory implements GsswainHttpClientFactory {

  private final WebClientStarterProperties properties;
  private final ObjectProvider<WebClient.Builder> webClientBuilderProvider;
  private final ObjectProvider<RestClient.Builder> restClientBuilderProvider;

  public DefaultGsswainHttpClientFactory(
      WebClientStarterProperties properties,
      ObjectProvider<WebClient.Builder> webClientBuilderProvider,
      ObjectProvider<RestClient.Builder> restClientBuilderProvider) {
    this.properties = Objects.requireNonNull(properties, "properties must not be null");
    this.webClientBuilderProvider = webClientBuilderProvider;
    this.restClientBuilderProvider = restClientBuilderProvider;
  }

  @Override
  public WebClient webClient(String clientName) {
    Objects.requireNonNull(clientName, "clientName must not be null");
    WebClient.Builder builder = webClientBuilderProvider.getObject().clone();
    WebClientStarterProperties.ClientOverride override = properties.clients().get(clientName);
    if (override != null) {
      if (override.baseUrl() != null && !override.baseUrl().isBlank()) {
        builder.baseUrl(override.baseUrl());
      }
      if (override.timeouts() != null || override.http2() != null) {
        var http2 = override.http2() != null ? override.http2() : properties.http2();
        var timeouts = override.timeouts() != null ? override.timeouts() : properties.timeouts();
        builder.clientConnector(
            new ReactorClientHttpConnector(
                ReactiveWebClientAutoConfiguration.buildReactorHttpClient(
                    http2, timeouts, properties.pool(), "gsswain-webclient-" + clientName)));
      }
    }
    return builder.build();
  }

  @Override
  public RestClient restClient(String clientName) {
    Objects.requireNonNull(clientName, "clientName must not be null");
    RestClient.Builder builder = restClientBuilderProvider.getObject().clone();
    WebClientStarterProperties.ClientOverride override = properties.clients().get(clientName);
    if (override != null) {
      if (override.baseUrl() != null && !override.baseUrl().isBlank()) {
        builder.baseUrl(override.baseUrl());
      }
      if (override.timeouts() != null || override.http2() != null) {
        var http2 = override.http2() != null ? override.http2() : properties.http2();
        var timeouts = override.timeouts() != null ? override.timeouts() : properties.timeouts();
        builder.requestFactory(
            BlockingRestClientAutoConfiguration.buildJdkRequestFactory(http2, timeouts));
      }
    }
    return builder.build();
  }
}
