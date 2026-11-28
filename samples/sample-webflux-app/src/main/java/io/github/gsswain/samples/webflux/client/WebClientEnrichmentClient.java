package io.github.gsswain.samples.webflux.client;

import io.github.gsswain.starters.webclient.GsswainHttpClientFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;

/** Reactive {@link WebClient} implementation of {@link EnrichmentClient}. */
@Component
public class WebClientEnrichmentClient implements EnrichmentClient {

  private final WebClient webClient;

  @Autowired
  public WebClientEnrichmentClient(GsswainHttpClientFactory clientFactory) {
    this(clientFactory.webClient("enrichment"));
  }

  public WebClientEnrichmentClient(WebClient webClient) {
    this.webClient = webClient;
  }

  @Override
  public Mono<String> enrich(String eventType) {
    return webClient
        .get()
        .uri("/api/v1/enrich/{eventType}", eventType)
        .retrieve()
        .bodyToMono(EnrichmentPayload.class)
        .map(EnrichmentPayload::tag)
        .filter(tag -> tag != null && !tag.isBlank())
        .switchIfEmpty(Mono.just("default-tag"));
  }

  public record EnrichmentPayload(String tag) {}
}
