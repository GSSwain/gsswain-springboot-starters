# `springboot-starter-pubsub` (`starters/starter-pubsub`)

Production-hardened Google Cloud Pub/Sub starter combining `com.google.cloud:spring-cloud-gcp-starter-pubsub`, W3C Trace Context propagation (`traceparent`/`tracestate`), Jackson 3 & Protobuf payload serializers, bounded publisher/subscriber defaults, and an Actuator health indicator.

## 1. Coordinates

```kotlin
dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-pubsub")
    testImplementation("io.github.gsswain.starters:springboot-starter-pubsub-test")
}
```

## 2. Auto-Configured Defaults

- **Spring Cloud GCP Pub/Sub & Resilience Defaults:** Bundles `com.google.cloud:spring-cloud-gcp-starter-pubsub` (`8.3.1`) and `springboot-starter-core`. `PubSubDefaultsEnvironmentPostProcessor` registers lowest-precedence publisher batching/retry timeouts and subscriber pull/ack/flow-control defaults so consumer `application.yml` values always win.
- **Jackson 3 & Protobuf Serializers:** Registers `Jackson3PubSubPayloadSerializer` (`application/json` using `tools.jackson.*`, primary by default) and `ProtobufPubSubPayloadSerializer` (`application/x-protobuf` with `protobuf-type` attribute) behind `PubSubPayloadSerializer`.
- **W3C Trace Context Propagation:** `PubSubTraceContextPropagator`, `TracedPubSubPublisher` (`PRODUCER` spans + W3C attribute injection), and `TracedPubSubMessageHandler` (`CONSUMER` spans + W3C parent extraction + typed deserialization) propagate OpenTelemetry traces across Pub/Sub message boundaries.
- **Bounded Actuator Health Indicator:** `PubSubHealthIndicator` verifies Pub/Sub connectivity within `gsswain.pubsub.health.timeout` (`3s`) by probing a configured topic or listing topics.

## 3. Configuration Properties (`gsswain.pubsub.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.pubsub.enabled` | `true` | Enables or disables `PubSubStarterAutoConfiguration` and default property injection. |
| `gsswain.pubsub.serializer` | `JSON` | Primary `PubSubPayloadSerializer` format (`JSON` or `PROTOBUF`). |
| `gsswain.pubsub.tracing.enabled` | `true` | Enables `PubSubTraceContextPropagator` and W3C trace propagation on publish/consume. |
| `gsswain.pubsub.tracing.propagate-baggage` | `false` | Controls whether Micrometer `baggage` headers are propagated in message attributes. |
| `gsswain.pubsub.publisher.batch-element-count` | `100` | Default publisher batch element-count threshold. |
| `gsswain.pubsub.publisher.batch-delay-threshold` | `10ms` | Default publisher batch delay threshold. |
| `gsswain.pubsub.publisher.total-timeout` | `30s` | Default publisher retry total timeout. |
| `gsswain.pubsub.subscriber.parallel-pull-count` | `2` | Default subscriber parallel pull stream count. |
| `gsswain.pubsub.subscriber.max-ack-extension-period` | `5m` | Default maximum subscriber ack deadline extension period. |
| `gsswain.pubsub.subscriber.max-outstanding-element-count` | `1000` | Default subscriber flow-control max outstanding message count. |
| `gsswain.pubsub.health.enabled` | `true` | Enables `PubSubHealthIndicator` for Actuator readiness/health endpoints. |
| `gsswain.pubsub.health.timeout` | `3s` | Upper bound for the Pub/Sub health probe before reporting `DOWN`. |
| `gsswain.pubsub.health.probe-topic` | `""` | Optional topic name to verify via `getTopic`; falls back to `listTopics` when blank. |

## 4. Usage Example

```java
package com.example.orders;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubMessageHandler;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import java.util.concurrent.CompletableFuture;
import org.springframework.stereotype.Component;

@Component
public class OrderEventGateway {

  public record OrderCreated(String orderId, int totalCents) {}

  private final TracedPubSubPublisher publisher;
  private final PubSubTemplate pubSubTemplate;
  private final TracedPubSubMessageHandler messageHandler;

  public OrderEventGateway(
      TracedPubSubPublisher publisher,
      PubSubTemplate pubSubTemplate,
      TracedPubSubMessageHandler messageHandler) {
    this.publisher = publisher;
    this.pubSubTemplate = pubSubTemplate;
    this.messageHandler = messageHandler;
  }

  public CompletableFuture<String> publishOrderCreated(OrderCreated event) {
    return publisher.publish("orders-events", event);
  }

  public void subscribeOrders() {
    pubSubTemplate.subscribe(
        "orders-events-sub",
        messageHandler.wrapTyped(
            "orders-events-sub",
            OrderCreated.class,
            (event, ackMessage) -> {
              // Runs inside an OpenTelemetry CONSUMER span linked to the publisher's trace
              ackMessage.ack();
            }));
  }
}
```

## 5. Test Starter & Testcontainers Behavior

Add [`springboot-starter-pubsub-test`](../starter-pubsub-test/README.md) and annotate integration tests with `@EnablePubSubEmulatorTest` to automatically boot a Testcontainers `2.0.5` `PubSubEmulatorContainer`, configure `NoCredentialsProvider`, and idempotently bootstrap topics and subscriptions.
