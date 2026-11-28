package io.github.gsswain.starters.pubsub.tracing;

import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import com.google.pubsub.v1.PubsubMessage;
import io.github.gsswain.starters.pubsub.serialization.PubSubPayloadSerializer;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import org.jspecify.annotations.Nullable;

/**
 * Helper for handling incoming Google Cloud Pub/Sub messages with automatic W3C Trace Context
 * extraction, consumer span lifecycle management, and typed payload deserialization.
 */
public final class TracedPubSubMessageHandler {

  private final PubSubPayloadSerializer defaultSerializer;
  private final @Nullable Tracer tracer;
  private final @Nullable PubSubTraceContextPropagator tracePropagator;

  public TracedPubSubMessageHandler(
      PubSubPayloadSerializer defaultSerializer,
      @Nullable Tracer tracer,
      @Nullable PubSubTraceContextPropagator tracePropagator) {
    this.defaultSerializer =
        Objects.requireNonNull(defaultSerializer, "defaultSerializer must not be null");
    this.tracer = tracer;
    this.tracePropagator = tracePropagator;
  }

  /**
   * Wraps a raw message consumer so each received message runs inside a consumer span linked to the
   * publisher's W3C {@code traceparent} attribute.
   *
   * @param subscriptionName subscription name used for span naming and tags
   * @param handler message handler callback
   * @return wrapped consumer suitable for {@code PubSubTemplate.subscribe(...)}
   */
  public Consumer<BasicAcknowledgeablePubsubMessage> wrap(
      String subscriptionName, Consumer<BasicAcknowledgeablePubsubMessage> handler) {
    Objects.requireNonNull(subscriptionName, "subscriptionName must not be null");
    Objects.requireNonNull(handler, "handler must not be null");
    return message -> handle(subscriptionName, message, handler);
  }

  /**
   * Wraps a typed message consumer that deserializes the payload using the default {@link
   * PubSubPayloadSerializer} inside the traced consumer span.
   *
   * @param subscriptionName subscription name used for span naming and tags
   * @param targetType expected payload class
   * @param handler callback receiving deserialized payload and raw acknowledgeable message
   * @param <T> payload type
   * @return wrapped consumer suitable for {@code PubSubTemplate.subscribe(...)}
   */
  public <T> Consumer<BasicAcknowledgeablePubsubMessage> wrapTyped(
      String subscriptionName,
      Class<T> targetType,
      BiConsumer<T, BasicAcknowledgeablePubsubMessage> handler) {
    return wrapTyped(subscriptionName, targetType, defaultSerializer, handler);
  }

  /**
   * Wraps a typed message consumer using an explicit serializer inside the traced consumer span.
   *
   * @param subscriptionName subscription name used for span naming and tags
   * @param targetType expected payload class
   * @param serializer payload serializer to use
   * @param handler callback receiving deserialized payload and raw acknowledgeable message
   * @param <T> payload type
   * @return wrapped consumer suitable for {@code PubSubTemplate.subscribe(...)}
   */
  public <T> Consumer<BasicAcknowledgeablePubsubMessage> wrapTyped(
      String subscriptionName,
      Class<T> targetType,
      PubSubPayloadSerializer serializer,
      BiConsumer<T, BasicAcknowledgeablePubsubMessage> handler) {
    Objects.requireNonNull(subscriptionName, "subscriptionName must not be null");
    Objects.requireNonNull(targetType, "targetType must not be null");
    Objects.requireNonNull(serializer, "serializer must not be null");
    Objects.requireNonNull(handler, "handler must not be null");
    return message ->
        handle(
            subscriptionName,
            message,
            ackMessage -> {
              T payload =
                  serializer.deserialize(ackMessage.getPubsubMessage().getData(), targetType);
              handler.accept(payload, ackMessage);
            });
  }

  private void handle(
      String subscriptionName,
      BasicAcknowledgeablePubsubMessage ackMessage,
      Consumer<BasicAcknowledgeablePubsubMessage> delegate) {
    Objects.requireNonNull(ackMessage, "ackMessage must not be null");
    if (tracer == null || tracePropagator == null) {
      delegate.accept(ackMessage);
      return;
    }

    PubsubMessage pubsubMessage = ackMessage.getPubsubMessage();
    Span consumerSpan =
        tracePropagator
            .extractSpanBuilder(pubsubMessage)
            .kind(Span.Kind.CONSUMER)
            .name("pubsub.consume " + subscriptionName)
            .tag("messaging.system", "gcp_pubsub")
            .tag("messaging.destination.name", subscriptionName)
            .start();

    String messageId = pubsubMessage.getMessageId();
    if (!messageId.isEmpty()) {
      consumerSpan.tag("messaging.message.id", messageId);
    }

    try (Tracer.SpanInScope ignored = tracer.withSpan(consumerSpan)) {
      delegate.accept(ackMessage);
    } catch (RuntimeException ex) {
      consumerSpan.error(ex);
      throw ex;
    } finally {
      consumerSpan.end();
    }
  }
}
