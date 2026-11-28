package io.github.gsswain.starters.pubsub.tracing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;
import io.github.gsswain.starters.core.test.tracing.TracingTestSupport;
import io.github.gsswain.starters.pubsub.serialization.Jackson3PubSubPayloadSerializer;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.otel.bridge.OtelBaggageManager;
import io.micrometer.tracing.otel.bridge.OtelCurrentTraceContext;
import io.micrometer.tracing.otel.bridge.OtelPropagator;
import io.micrometer.tracing.otel.bridge.OtelTracer;
import io.opentelemetry.api.trace.propagation.W3CTraceContextPropagator;
import io.opentelemetry.context.propagation.ContextPropagators;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import java.util.Collections;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import tools.jackson.databind.json.JsonMapper;

class PubSubTracingTest {

  record SampleEvent(String id) {}

  private TracingTestSupport tracingSupport;
  private SdkTracerProvider tracerProvider;
  private Tracer tracer;
  private OtelPropagator propagator;

  @BeforeEach
  void setUp() {
    tracingSupport = TracingTestSupport.create();
    tracerProvider =
        SdkTracerProvider.builder()
            .addSpanProcessor(SimpleSpanProcessor.create(tracingSupport.spanExporter()))
            .build();
    var otelTracer = tracerProvider.get("starter-pubsub-test");
    var contextPropagators = ContextPropagators.create(W3CTraceContextPropagator.getInstance());
    var currentTraceContext = new OtelCurrentTraceContext();
    var baggageManager =
        new OtelBaggageManager(
            currentTraceContext, Collections.emptyList(), Collections.emptyList());
    tracer = new OtelTracer(otelTracer, currentTraceContext, event -> {}, baggageManager);
    propagator = new OtelPropagator(contextPropagators, otelTracer);
  }

  @AfterEach
  void tearDown() {
    tracerProvider.close();
  }

  @Test
  void propagatorInjectsAndExtractsW3cTraceparent() {
    var tracePropagator = new PubSubTraceContextPropagator(tracer, propagator);
    PubsubMessage base = PubsubMessage.newBuilder().setData(ByteString.copyFromUtf8("hi")).build();

    assertThat(tracePropagator.injectCurrentTraceContext(base)).isEqualTo(base);

    Span parent = tracer.nextSpan().name("upstream").start();
    PubsubMessage enriched;
    try (Tracer.SpanInScope ignored = tracer.withSpan(parent)) {
      enriched = tracePropagator.injectCurrentTraceContext(base);
    } finally {
      parent.end();
    }

    String traceparent = enriched.getAttributesOrDefault("traceparent", "");
    assertThat(TracingTestSupport.isValidTraceparent(traceparent)).isTrue();
    assertThat(TracingTestSupport.extractTraceId(traceparent))
        .isEqualTo(parent.context().traceId());

    Span extracted = tracePropagator.extractSpanBuilder(enriched).name("downstream").start();
    String extractedTraceId = extracted.context().traceId();
    extracted.end();

    assertThat(extractedTraceId).isEqualTo(parent.context().traceId());
  }

  @Test
  void publisherAndHandlerPropagateW3cTraceEndToEnd() {
    var pubSubTemplate = mock(PubSubTemplate.class);
    var serializer = new Jackson3PubSubPayloadSerializer(JsonMapper.builder().build());
    var tracePropagator = new PubSubTraceContextPropagator(tracer, propagator, false);
    var publisher = new TracedPubSubPublisher(pubSubTemplate, serializer, tracer, tracePropagator);
    var handler = new TracedPubSubMessageHandler(serializer, tracer, tracePropagator);

    when(pubSubTemplate.publish(eq("orders"), any(PubsubMessage.class)))
        .thenReturn(CompletableFuture.completedFuture("msg-101"));

    Span rootSpan = tracer.nextSpan().name("http-request").start();
    String rootTraceId = rootSpan.context().traceId();
    try (Tracer.SpanInScope ignored = tracer.withSpan(rootSpan)) {
      String messageId =
          publisher.publish("orders", new SampleEvent("e-1"), Map.of("src", "api")).join();
      assertThat(messageId).isEqualTo("msg-101");
    } finally {
      rootSpan.end();
    }

    ArgumentCaptor<PubsubMessage> captor = ArgumentCaptor.forClass(PubsubMessage.class);
    verify(pubSubTemplate).publish(eq("orders"), captor.capture());
    PubsubMessage sent = captor.getValue();
    assertThat(sent.getAttributesMap())
        .containsEntry("src", "api")
        .containsEntry("content-type", "application/json")
        .containsKey("traceparent");

    var ackMessage = mock(BasicAcknowledgeablePubsubMessage.class);
    when(ackMessage.getPubsubMessage())
        .thenReturn(sent.toBuilder().setMessageId("msg-101").build());

    AtomicReference<String> consumerTraceId = new AtomicReference<>();
    AtomicReference<SampleEvent> receivedPayload = new AtomicReference<>();

    handler
        .wrapTyped(
            "orders-sub",
            SampleEvent.class,
            (payload, msg) -> {
              receivedPayload.set(payload);
              consumerTraceId.set(tracer.currentSpan().context().traceId());
              msg.ack();
            })
        .accept(ackMessage);

    assertThat(receivedPayload.get()).isEqualTo(new SampleEvent("e-1"));
    assertThat(consumerTraceId.get()).isEqualTo(rootTraceId);
    verify(ackMessage).ack();

    var finishedSpans = tracingSupport.finishedSpans();
    assertThat(finishedSpans)
        .extracting(s -> s.getName())
        .contains("http-request", "pubsub.publish orders", "pubsub.consume orders-sub");
  }

  @Test
  void publisherAndHandlerWorkWithoutTracerAndPropagateErrors() {
    var pubSubTemplate = mock(PubSubTemplate.class);
    var serializer = new Jackson3PubSubPayloadSerializer(JsonMapper.builder().build());
    var untracedPublisher = new TracedPubSubPublisher(pubSubTemplate, serializer, null, null);
    var untracedHandler = new TracedPubSubMessageHandler(serializer, null, null);

    when(pubSubTemplate.publish(eq("t1"), any(PubsubMessage.class)))
        .thenReturn(CompletableFuture.completedFuture("msg-1"));
    assertThat(untracedPublisher.publish("t1", new SampleEvent("no-trace")).join())
        .isEqualTo("msg-1");

    var ackMessage = mock(BasicAcknowledgeablePubsubMessage.class);
    AtomicReference<Boolean> called = new AtomicReference<>(false);
    untracedHandler.wrap("s1", msg -> called.set(true)).accept(ackMessage);
    assertThat(called.get()).isTrue();

    var tracePropagator = new PubSubTraceContextPropagator(tracer, propagator);
    var tracedPublisher =
        new TracedPubSubPublisher(pubSubTemplate, serializer, tracer, tracePropagator);
    when(pubSubTemplate.publish(eq("fail-topic"), any(PubsubMessage.class)))
        .thenReturn(CompletableFuture.failedFuture(new IllegalStateException("broker down")));
    assertThat(tracedPublisher.publish("fail-topic", new SampleEvent("err")))
        .isCompletedExceptionally();

    when(pubSubTemplate.publish(eq("throw-topic"), any(PubsubMessage.class)))
        .thenThrow(new IllegalStateException("sync fail"));
    assertThatThrownBy(() -> tracedPublisher.publish("throw-topic", new SampleEvent("err")))
        .isInstanceOf(IllegalStateException.class);

    var tracedHandler = new TracedPubSubMessageHandler(serializer, tracer, tracePropagator);
    when(ackMessage.getPubsubMessage()).thenReturn(PubsubMessage.getDefaultInstance());
    assertThatThrownBy(() ->
            tracedHandler
                .wrap(
                    "s1",
                    msg -> {
                      throw new IllegalStateException("handler boom");
                    })
                .accept(ackMessage))
        .isInstanceOf(IllegalStateException.class);
  }
}
