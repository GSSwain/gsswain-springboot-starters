package io.github.gsswain.starters.pubsub.tracing;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;
import io.github.gsswain.starters.pubsub.serialization.PubSubPayloadSerializer;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import org.jspecify.annotations.Nullable;

/**
 * Publishes serialized payloads to Google Cloud Pub/Sub while propagating W3C Trace Context headers
 * in message attributes and recording producer spans when tracing is enabled.
 */
public final class TracedPubSubPublisher {

  private final PubSubTemplate pubSubTemplate;
  private final PubSubPayloadSerializer serializer;
  private final @Nullable Tracer tracer;
  private final @Nullable PubSubTraceContextPropagator tracePropagator;

  public TracedPubSubPublisher(
      PubSubTemplate pubSubTemplate,
      PubSubPayloadSerializer serializer,
      @Nullable Tracer tracer,
      @Nullable PubSubTraceContextPropagator tracePropagator) {
    this.pubSubTemplate = Objects.requireNonNull(pubSubTemplate, "pubSubTemplate must not be null");
    this.serializer = Objects.requireNonNull(serializer, "serializer must not be null");
    this.tracer = tracer;
    this.tracePropagator = tracePropagator;
  }

  /**
   * Serializes {@code payload} using the default {@link PubSubPayloadSerializer} and publishes it
   * to {@code topic} with W3C trace context attributes.
   *
   * @param topic destination Pub/Sub topic name
   * @param payload payload object
   * @return future resolving to the published Pub/Sub message ID
   */
  public CompletableFuture<String> publish(String topic, Object payload) {
    return publish(topic, payload, Map.of());
  }

  /**
   * Serializes {@code payload} with extra attributes and publishes it to {@code topic}.
   *
   * @param topic destination Pub/Sub topic name
   * @param payload payload object
   * @param extraAttributes additional message attributes
   * @return future resolving to the published Pub/Sub message ID
   */
  public CompletableFuture<String> publish(
      String topic, Object payload, Map<String, String> extraAttributes) {
    return publish(topic, payload, serializer, extraAttributes);
  }

  /**
   * Serializes {@code payload} with an explicit serializer and publishes it to {@code topic}.
   *
   * @param topic destination Pub/Sub topic name
   * @param payload payload object
   * @param customSerializer serializer to use
   * @param extraAttributes additional message attributes
   * @return future resolving to the published Pub/Sub message ID
   */
  public CompletableFuture<String> publish(
      String topic,
      Object payload,
      PubSubPayloadSerializer customSerializer,
      Map<String, String> extraAttributes) {
    Objects.requireNonNull(topic, "topic must not be null");
    Objects.requireNonNull(payload, "payload must not be null");
    Objects.requireNonNull(customSerializer, "customSerializer must not be null");
    Objects.requireNonNull(extraAttributes, "extraAttributes must not be null");

    ByteString data = customSerializer.serialize(payload);
    Map<String, String> attributes = new LinkedHashMap<>(extraAttributes);
    attributes.putAll(customSerializer.attributesFor(payload));

    PubsubMessage message =
        PubsubMessage.newBuilder().setData(data).putAllAttributes(attributes).build();
    return publishRaw(topic, message);
  }

  /**
   * Publishes a pre-built {@link PubsubMessage}, injecting W3C trace attributes and recording a
   * producer span when tracing is configured.
   *
   * @param topic destination Pub/Sub topic name
   * @param message message to publish
   * @return future resolving to the published Pub/Sub message ID
   */
  public CompletableFuture<String> publishRaw(String topic, PubsubMessage message) {
    Objects.requireNonNull(topic, "topic must not be null");
    Objects.requireNonNull(message, "message must not be null");

    if (tracer == null || tracePropagator == null) {
      return pubSubTemplate.publish(topic, message);
    }

    Span parent = tracer.currentSpan();
    Span.Builder spanBuilder =
        tracer
            .spanBuilder()
            .kind(Span.Kind.PRODUCER)
            .name("pubsub.publish " + topic)
            .tag("messaging.system", "gcp_pubsub")
            .tag("messaging.destination.name", topic);
    if (parent != null) {
      spanBuilder.setParent(parent.context());
    }
    Span producerSpan = spanBuilder.start();

    try (Tracer.SpanInScope ignored = tracer.withSpan(producerSpan)) {
      PubsubMessage traced = tracePropagator.injectTraceContext(producerSpan.context(), message);
      return pubSubTemplate
          .publish(topic, traced)
          .whenComplete((messageId, error) -> {
            if (error != null) {
              producerSpan.error(error);
            } else if (messageId != null) {
              producerSpan.tag("messaging.message.id", messageId);
            }
            producerSpan.end();
          });
    } catch (RuntimeException ex) {
      producerSpan.error(ex);
      producerSpan.end();
      throw ex;
    }
  }
}
