package io.github.gsswain.samples.webflux.messaging;

import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import reactor.core.publisher.Mono;

/** Reactive publisher emitting persisted ledger events to Google Cloud Pub/Sub. */
public interface EventPubSubPublisher {

  Mono<String> publish(LedgerEvent event);
}
