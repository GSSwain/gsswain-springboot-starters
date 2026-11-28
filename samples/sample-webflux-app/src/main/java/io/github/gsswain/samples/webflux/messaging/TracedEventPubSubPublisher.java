package io.github.gsswain.samples.webflux.messaging;

import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Publishes {@link LedgerEvent} messages with automatic W3C {@code traceparent} propagation. */
@Component
public class TracedEventPubSubPublisher implements EventPubSubPublisher {

  private final TracedPubSubPublisher publisher;
  private final String topic;

  public TracedEventPubSubPublisher(
      TracedPubSubPublisher publisher, @Value("${app.pubsub.topic:ledger-events}") String topic) {
    this.publisher = publisher;
    this.topic = topic;
  }

  @Override
  public Mono<String> publish(LedgerEvent event) {
    return Mono.fromFuture(() -> publisher.publish(topic, event));
  }
}
