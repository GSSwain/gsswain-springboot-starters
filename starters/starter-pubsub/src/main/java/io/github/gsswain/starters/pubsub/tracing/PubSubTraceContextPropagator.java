package io.github.gsswain.starters.pubsub.tracing;

import com.google.pubsub.v1.PubsubMessage;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

/**
 * Injects and extracts W3C Trace Context ({@code traceparent} / {@code tracestate}) into and from
 * Google Cloud Pub/Sub message attributes using Micrometer Tracing.
 */
public final class PubSubTraceContextPropagator {

  private static final String BAGGAGE_HEADER = "baggage";

  private final Tracer tracer;
  private final Propagator propagator;
  private final boolean propagateBaggage;

  public PubSubTraceContextPropagator(Tracer tracer, Propagator propagator) {
    this(tracer, propagator, false);
  }

  public PubSubTraceContextPropagator(
      Tracer tracer, Propagator propagator, boolean propagateBaggage) {
    this.tracer = Objects.requireNonNull(tracer, "tracer must not be null");
    this.propagator = Objects.requireNonNull(propagator, "propagator must not be null");
    this.propagateBaggage = propagateBaggage;
  }

  /**
   * Injects the current active span's trace context into the Pub/Sub message attributes.
   *
   * @param message message to enrich
   * @return message with W3C trace attributes (or original message if no span is active)
   */
  public PubsubMessage injectCurrentTraceContext(PubsubMessage message) {
    Objects.requireNonNull(message, "message must not be null");
    Span current = tracer.currentSpan();
    if (current == null) {
      return message;
    }
    return injectTraceContext(current.context(), message);
  }

  /**
   * Injects an explicit {@link TraceContext} into the Pub/Sub message attributes.
   *
   * @param traceContext trace context to inject
   * @param message message to enrich
   * @return message with W3C trace attributes
   */
  public PubsubMessage injectTraceContext(TraceContext traceContext, PubsubMessage message) {
    Objects.requireNonNull(traceContext, "traceContext must not be null");
    Objects.requireNonNull(message, "message must not be null");
    Map<String, String> attributes = new HashMap<>(message.getAttributesMap());
    propagator.inject(
        traceContext,
        attributes,
        (carrier, key, value) -> {
          if (carrier != null && key != null && value != null) {
            if (propagateBaggage || !BAGGAGE_HEADER.equalsIgnoreCase(key)) {
              carrier.put(key, value);
            }
          }
        });
    return message.toBuilder().clearAttributes().putAllAttributes(attributes).build();
  }

  /**
   * Extracts a {@link Span.Builder} carrying the upstream parent trace context from message
   * attributes.
   *
   * @param message incoming Pub/Sub message
   * @return span builder linked to upstream parent trace context if present
   */
  public Span.Builder extractSpanBuilder(PubsubMessage message) {
    Objects.requireNonNull(message, "message must not be null");
    Map<String, String> attributes = message.getAttributesMap();
    return propagator.extract(
        attributes, (carrier, key) -> carrier != null ? carrier.get(key) : null);
  }
}
