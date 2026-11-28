package io.github.gsswain.samples.webflux.messaging;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubMessageHandler;
import io.micrometer.tracing.Tracer;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Pub/Sub subscriber restoring OpenTelemetry trace context on consumed {@link LedgerEvent} messages
 * via {@link TracedPubSubMessageHandler}.
 */
@Component
public class EventPubSubSubscriber {

  public record ConsumedEvent(LedgerEvent event, String traceId) {}

  private final PubSubTemplate pubSubTemplate;
  private final TracedPubSubMessageHandler messageHandler;
  private final Tracer tracer;
  private final String subscription;
  private final List<ConsumedEvent> consumed = new CopyOnWriteArrayList<>();

  public EventPubSubSubscriber(
      PubSubTemplate pubSubTemplate,
      TracedPubSubMessageHandler messageHandler,
      Tracer tracer,
      @Value("${app.pubsub.subscription:ledger-events-sub}") String subscription) {
    this.pubSubTemplate = pubSubTemplate;
    this.messageHandler = messageHandler;
    this.tracer = tracer;
    this.subscription = subscription;
  }

  public com.google.cloud.pubsub.v1.Subscriber startListening(
      Consumer<ConsumedEvent> onEventCallback) {
    return pubSubTemplate.subscribe(
        subscription,
        messageHandler.wrapTyped(
            subscription,
            LedgerEvent.class,
            (event, ackMessage) -> handleMessage(event, ackMessage, onEventCallback)));
  }

  public void handleMessage(
      LedgerEvent event,
      BasicAcknowledgeablePubsubMessage ackMessage,
      Consumer<ConsumedEvent> onEventCallback) {
    String traceId = tracer.currentSpan() != null ? tracer.currentSpan().context().traceId() : "";
    ConsumedEvent record = new ConsumedEvent(event, traceId);
    consumed.add(record);
    if (onEventCallback != null) {
      onEventCallback.accept(record);
    }
    ackMessage.ack();
  }

  public List<ConsumedEvent> consumedEvents() {
    return List.copyOf(consumed);
  }

  public void clearConsumed() {
    consumed.clear();
  }
}
