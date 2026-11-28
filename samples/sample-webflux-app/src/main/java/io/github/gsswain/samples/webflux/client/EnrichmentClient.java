package io.github.gsswain.samples.webflux.client;

import reactor.core.publisher.Mono;

/** Reactive downstream HTTP client enriching ledger events with metadata tags. */
public interface EnrichmentClient {

  Mono<String> enrich(String eventType);
}
