package io.github.gsswain.starters.pubsub;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.protobuf.StringValue;
import io.github.gsswain.starters.pubsub.health.PubSubHealthIndicator;
import io.github.gsswain.starters.pubsub.serialization.ProtobufPubSubPayloadSerializer;
import io.github.gsswain.starters.pubsub.test.EnablePubSubEmulatorTest;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubMessageHandler;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;

@SpringBootTest(
    classes = PubSubStarterIntegrationTest.TestApp.class,
    properties = {
      "gsswain.core.logging.format=CONSOLE",
      "gsswain.pubsub.health.probe-topic=orders-json",
      "management.tracing.sampling.probability=1.0"
    })
@EnablePubSubEmulatorTest(
    topics = {"orders-json", "orders-proto"},
    subscriptions = {"orders-json-sub:orders-json", "orders-proto-sub:orders-proto"})
class PubSubStarterIntegrationTest {

  record OrderCreated(String orderId, int totalCents) {}

  @Configuration
  @EnableAutoConfiguration
  static class TestApp {}

  @Autowired private PubSubTemplate pubSubTemplate;
  @Autowired private TracedPubSubPublisher publisher;
  @Autowired private TracedPubSubMessageHandler messageHandler;
  @Autowired private ProtobufPubSubPayloadSerializer protobufSerializer;
  @Autowired private PubSubHealthIndicator healthIndicator;
  @Autowired private Tracer tracer;

  @Test
  void publishesAndConsumesJsonWithW3cTracePropagation() throws Exception {
    CompletableFuture<OrderCreated> receivedPayload = new CompletableFuture<>();
    CompletableFuture<String> receivedTraceId = new CompletableFuture<>();

    var subscriber =
        pubSubTemplate.subscribe(
            "orders-json-sub",
            messageHandler.wrapTyped(
                "orders-json-sub",
                OrderCreated.class,
                (payload, ackMsg) -> {
                  receivedPayload.complete(payload);
                  Span current = tracer.currentSpan();
                  receivedTraceId.complete(current != null ? current.context().traceId() : "");
                  ackMsg.ack();
                }));

    try {
      Span parentSpan = tracer.nextSpan().name("test-publish").start();
      String expectedTraceId = parentSpan.context().traceId();
      try (Tracer.SpanInScope ignored = tracer.withSpan(parentSpan)) {
        String messageId =
            publisher
                .publish("orders-json", new OrderCreated("ord-99", 4500))
                .get(10, TimeUnit.SECONDS);
        assertThat(messageId).isNotBlank();
      } finally {
        parentSpan.end();
      }

      assertThat(receivedPayload.get(15, TimeUnit.SECONDS))
          .isEqualTo(new OrderCreated("ord-99", 4500));
      assertThat(receivedTraceId.get(15, TimeUnit.SECONDS)).isEqualTo(expectedTraceId);
    } finally {
      subscriber.stopAsync().awaitTerminated(10, TimeUnit.SECONDS);
    }
  }

  @Test
  void publishesAndConsumesProtobufAndReportsHealthUp() throws Exception {
    assertThat(healthIndicator.health().getStatus()).isEqualTo(Status.UP);

    CompletableFuture<StringValue> receivedProto = new CompletableFuture<>();
    var subscriber =
        pubSubTemplate.subscribe(
            "orders-proto-sub",
            messageHandler.wrapTyped(
                "orders-proto-sub",
                StringValue.class,
                protobufSerializer,
                (payload, ackMsg) -> {
                  receivedProto.complete(payload);
                  ackMsg.ack();
                }));

    try {
      publisher
          .publish("orders-proto", StringValue.of("proto-event"), protobufSerializer, Map.of())
          .get(10, TimeUnit.SECONDS);
      assertThat(receivedProto.get(15, TimeUnit.SECONDS)).isEqualTo(StringValue.of("proto-event"));
    } finally {
      subscriber.stopAsync().awaitTerminated(10, TimeUnit.SECONDS);
    }
  }
}
