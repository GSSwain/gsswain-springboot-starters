# `springboot-starter-pubsub-test` (`starters/starter-pubsub-test`)

Zero-boilerplate Testcontainers `2.0.5` Google Cloud Pub/Sub emulator integration test starter for `springboot-starter-pubsub`.

## 1. Coordinates

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-pubsub-test")
}
```

## 2. Auto-Configured Test Behavior

- **Testcontainers `PubSubEmulatorContainer`:** `PubSubTestcontainersAutoConfiguration` (ordered before `GcpContextAutoConfiguration` and `GcpPubSubAutoConfiguration`) starts `org.testcontainers.gcloud.PubSubEmulatorContainer` (`gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators`), registers `NoCredentialsProvider`, and wires `spring.cloud.gcp.pubsub.emulator-host`, `spring.cloud.gcp.project-id`, and `spring.cloud.gcp.credentials.enabled=false` via `DynamicPropertyRegistrar`.
- **Idempotent Topic & Subscription Bootstrapping:** `PubSubEmulatorBootstrapperAutoConfiguration` registers `PubSubEmulatorBootstrapper` to idempotently create configured topics and `subscription -> topic` bindings via `PubSubAdmin`.
- **Inline Annotation Bootstrapping:** `@EnablePubSubEmulatorTest` meta-annotates `@ImportAutoConfiguration` and `@ExtendWith(PubSubEmulatorTestExtension.class)`, allowing tests to declare inline `topics` and `"subscription:topic"` entries directly on the test class.

## 3. Configuration Properties (`gsswain.pubsub.test.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.pubsub.test.enabled` | `true` | Enables or disables Pub/Sub emulator Testcontainers auto-wiring. |
| `gsswain.pubsub.test.image` | `gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators` | Docker image for `PubSubEmulatorContainer`. |
| `gsswain.pubsub.test.project-id` | `test-project` | Synthetic GCP project ID used against the emulator. |
| `gsswain.pubsub.test.reuse` | `false` | Enables Testcontainers container reuse across local runs. |
| `gsswain.pubsub.test.topics` | `[]` | List of topic names to bootstrap idempotently on startup. |
| `gsswain.pubsub.test.subscriptions` | `{}` | Map of `subscriptionName -> topicName` bindings to bootstrap on startup. |

## 4. Usage Example

```java
package com.example.orders;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import io.github.gsswain.starters.pubsub.test.EnablePubSubEmulatorTest;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubMessageHandler;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
@EnablePubSubEmulatorTest(
    topics = {"orders-events"},
    subscriptions = {"orders-events-sub:orders-events"})
class OrderEventIntegrationTest {

  record OrderCreated(String orderId) {}

  @Autowired PubSubTemplate pubSubTemplate;
  @Autowired TracedPubSubPublisher publisher;
  @Autowired TracedPubSubMessageHandler messageHandler;

  @Test
  void publishesAndConsumesAgainstRealEmulator() throws Exception {
    CompletableFuture<OrderCreated> received = new CompletableFuture<>();
    var subscriber =
        pubSubTemplate.subscribe(
            "orders-events-sub",
            messageHandler.wrapTyped(
                "orders-events-sub",
                OrderCreated.class,
                (payload, ackMsg) -> {
                  received.complete(payload);
                  ackMsg.ack();
                }));

    try {
      publisher.publish("orders-events", new OrderCreated("ord-1")).get(10, TimeUnit.SECONDS);
      assertThat(received.get(15, TimeUnit.SECONDS)).isEqualTo(new OrderCreated("ord-1"));
    } finally {
      subscriber.stopAsync().awaitTerminated(10, TimeUnit.SECONDS);
    }
  }
}
```

## 5. Verification

```bash
./gradlew :starters:starter-pubsub:qualityCheck :starters:starter-pubsub-test:qualityCheck
```
