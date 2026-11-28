package io.github.gsswain.samples.mvc.messaging;

import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import java.util.concurrent.TimeUnit;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Publishes {@link OrderCreatedPayload} events to Google Cloud Pub/Sub with automatic W3C {@code
 * traceparent} attribute propagation via {@link TracedPubSubPublisher}.
 */
@Component
public class OrderEventPublisher {

  private final TracedPubSubPublisher publisher;
  private final String ordersTopic;

  public OrderEventPublisher(
      TracedPubSubPublisher publisher,
      @Value("${app.pubsub.orders-topic:orders-events}") String ordersTopic) {
    this.publisher = publisher;
    this.ordersTopic = ordersTopic;
  }

  public String publishOrderCreated(Order order) {
    OrderCreatedPayload payload =
        new OrderCreatedPayload(
            order.id(), order.sku(), order.quantity(), order.currency(), order.status().name());
    try {
      return publisher.publish(ordersTopic, payload).get(10, TimeUnit.SECONDS);
    } catch (InterruptedException ex) {
      Thread.currentThread().interrupt();
      throw new IllegalStateException("Interrupted while publishing order event", ex);
    } catch (Exception ex) {
      throw new IllegalStateException(
          "Failed to publish order created event for " + order.id(), ex);
    }
  }

  /** JSON event payload published to Pub/Sub when an order is created. */
  public record OrderCreatedPayload(
      String id, String sku, int quantity, String currency, String status) {}
}
