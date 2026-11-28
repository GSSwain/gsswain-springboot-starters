# Spec: `starter-pubsub` (`springboot-starter-pubsub` & `springboot-starter-pubsub-test`) — V1

## Objective

Provide an opinionated, production-ready Google Cloud Pub/Sub Spring Boot 4 starter (`springboot-starter-pubsub`) and matching zero-boilerplate Testcontainers test starter (`springboot-starter-pubsub-test`) for services built on the `gsswain-springboot-starters` platform.

Consumers add `implementation("io.github.gsswain.starters:springboot-starter-pubsub")` and `testImplementation("io.github.gsswain.starters:springboot-starter-pubsub-test")` (with zero version numbers when applying `io.github.gsswain.starters.spring-boot-app`) and immediately receive:

- Sensible Spring Cloud GCP Pub/Sub publisher/subscriber defaults (retry, batching, flow control, ack extension, Virtual Thread compatibility).
- Automatic W3C Trace Context (`traceparent` / `tracestate`) propagation across Pub/Sub message attributes wired to Micrometer Tracing / OpenTelemetry from `starter-core`.
- Standardized Jackson 3 JSON and Protobuf payload serialization/deserialization helpers with explicit content-type attributes.
- A Spring Boot 4 Actuator `HealthIndicator` verifying Pub/Sub connectivity within bounded timeouts.
- Zero-boilerplate integration testing via Testcontainers 2.0 `PubSubEmulatorContainer` and declarative topic/subscription bootstrapping.

---

## Tech Stack

| Component | Version / Coordinate | Purpose |
|---|---|---|
| Java | **25 LTS** (Gradle toolchain; Java 21 fallback) | Virtual Threads (`JEP 491`), records, sealed interfaces, pattern matching |
| Gradle | **9.9.2** (Kotlin DSL) | Multi-module build via `io.github.gsswain.starters.java-library` & `.quality` |
| Spring Boot | **4.1.3** | Auto-configuration (`AutoConfiguration.imports`), modular Actuator health (`org.springframework.boot.health.contributor.*`) |
| Spring Cloud | **2025.1.x (Oakwood)** | Spring Cloud alignment with Boot 4.1.x |
| Spring Cloud GCP | **8.3.1** (`com.google.cloud:spring-cloud-gcp-starter-pubsub`) | Core Pub/Sub `PubSubTemplate`, `PubSubAdmin`, publisher/subscriber factories |
| Core Starter | `io.github.gsswain.starters:springboot-starter-core` | Structured GCP JSON logging, OTel/Micrometer tracing, Actuator defaults, Virtual Threads |
| Serialization | **Jackson 3** (`tools.jackson.*`) & **`protobuf-java` 4.36.2** (aligned with GCP `libraries-bom`) | JSON and Protobuf message payload codecs |
| Test Runtime | `io.github.gsswain.starters:springboot-starter-core-test`, **JUnit 6**, **Testcontainers 2.0.5** (`org.testcontainers:testcontainers-gcloud`, `testcontainers-junit-jupiter`), `spring-boot-testcontainers` | Emulator container lifecycle and integration test helpers |
| Quality Gates | Spotless **8.12.0** (Google Java Format), JaCoCo **0.8.16**, PITest **1.19.0 / 1.30.2** (`pitest-junit5-plugin` **1.2.3**), ArchUnit **1.5.0** (`archunit-junit6`), CycloneDX **3.6.1**, Trivy **v0.76.2** | Enforced by `convention-plugins` |

---

## Commands

Run from monorepo root (`/Users/gsswain/ai-code/code/spring-boot-starters`):

```bash
# Fast local gate (Spotless, unit tests, ArchUnit, JaCoCo >= 80% line / 70% branch; excludes integrationTest & pitest)
./gradlew :starters:starter-pubsub:check :starters:starter-pubsub-test:check

# Run unit tests only (ApplicationContextRunner + serializer/tracing tests)
./gradlew :starters:starter-pubsub:test :starters:starter-pubsub-test:test

# Run Testcontainers PubSubEmulatorContainer integration tests (requires Docker)
./gradlew :starters:starter-pubsub:integrationTest :starters:starter-pubsub-test:integrationTest

# Run ArchUnit architecture checks
./gradlew :starters:starter-pubsub:archTest :starters:starter-pubsub-test:archTest

# Run PITest mutation tests (>= 60% mutation score)
./gradlew :starters:starter-pubsub:pitest :starters:starter-pubsub-test:pitest

# Generate CycloneDX SBOM & run Trivy vulnerability scan
./gradlew :starters:starter-pubsub:cyclonedxBom :starters:starter-pubsub-test:cyclonedxBom trivyScan

# Full CI verification gate (check + integrationTest + pitest + cyclonedxBom + trivyScan)
./gradlew :starters:starter-pubsub:qualityCheck :starters:starter-pubsub-test:qualityCheck

# Auto-format source files with Spotless
./gradlew :starters:starter-pubsub:spotlessApply :starters:starter-pubsub-test:spotlessApply
```

---

## Project Structure

```text
starters/
├── starter-pubsub/
│   ├── build.gradle.kts
│   ├── README.md
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/pubsub/
│       │   │   ├── PubSubStarterAutoConfiguration.java
│       │   │   ├── PubSubStarterProperties.java
│       │   │   ├── PubSubDefaultsEnvironmentPostProcessor.java
│       │   │   ├── health/
│       │   │   │   └── PubSubHealthIndicator.java
│       │   │   ├── serialization/
│       │   │   │   ├── PubSubPayloadSerializer.java
│       │   │   │   ├── Jackson3PubSubPayloadSerializer.java
│       │   │   │   ├── ProtobufPubSubPayloadSerializer.java
│       │   │   │   └── PubSubSerializationException.java
│       │   │   └── tracing/
│       │   │       ├── PubSubTraceContextPropagator.java
│       │   │       ├── TracedPubSubPublisher.java
│       │   │       └── TracedPubSubMessageHandler.java
│       │   └── resources/
│       │       ├── META-INF/spring/
│       │       │   └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       │       └── META-INF/spring.factories                  # EnvironmentPostProcessor only
│       ├── test/java/io/github/gsswain/starters/pubsub/       # Unit & ApplicationContextRunner tests
│       └── integrationTest/java/io/github/gsswain/starters/pubsub/
│           └── PubSubStarterIntegrationTest.java
│
└── starter-pubsub-test/
    ├── build.gradle.kts
    ├── README.md
    └── src/
        ├── main/
        │   ├── java/io/github/gsswain/starters/pubsub/test/
        │   │   ├── EnablePubSubEmulatorTest.java
        │   │   ├── PubSubTestProperties.java
        │   │   ├── PubSubTestcontainersAutoConfiguration.java
        │   │   ├── PubSubEmulatorContainerHolder.java
        │   │   └── PubSubEmulatorBootstrapper.java
        │   └── resources/
        │       └── META-INF/spring/
        │           └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
        ├── test/java/io/github/gsswain/starters/pubsub/test/
        └── integrationTest/java/io/github/gsswain/starters/pubsub/test/
            └── PubSubEmulatorAutoConfigurationIntegrationTest.java
```

### Configuration Properties Contract

#### Runtime (`gsswain.pubsub.*`)
- `gsswain.pubsub.enabled` (boolean, default `true`): Master toggle for starter auto-configuration.
- `gsswain.pubsub.serializer` (enum `JSON | PROTOBUF`, default `JSON`): Default `PubSubPayloadSerializer` bean.
- `gsswain.pubsub.tracing.enabled` (boolean, default `true`): Enables W3C trace context injection on publish and extraction on receive.
- `gsswain.pubsub.tracing.propagate-baggage` (boolean, default `false`): Opt-in W3C `baggage` header propagation in attributes.
- `gsswain.pubsub.publisher.batch-element-count` (long, default `100`), `batch-delay-threshold` (Duration, default `10ms`), `total-timeout` (Duration, default `30s`).
- `gsswain.pubsub.subscriber.parallel-pull-count` (int, default `2`), `max-ack-extension-period` (Duration, default `5m`), `max-outstanding-element-count` (long, default `1000`).
- `gsswain.pubsub.health.enabled` (boolean, default `true`), `timeout` (Duration, default `3s`), `probe-topic` (optional String; if blank, checks channel/admin connectivity).

#### Test (`gsswain.pubsub.test.*`)
- `gsswain.pubsub.test.enabled` (boolean, default `true`): Master toggle for Testcontainers emulator auto-wiring.
- `gsswain.pubsub.test.image` (String, default `gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators`): Container image.
- `gsswain.pubsub.test.project-id` (String, default `test-project`): Emulator GCP project ID.
- `gsswain.pubsub.test.reuse` (boolean, default `false`): Enables Testcontainers reusable container lifecycle.
- `gsswain.pubsub.test.topics` (`List<String>`): Topics auto-created on context startup.
- `gsswain.pubsub.test.subscriptions` (`Map<String, String>`): Map of `subscriptionName -> topicName` auto-created idempotently on startup.

### Test Annotation Contract (`@EnablePubSubEmulatorTest`)

- **Package**: `io.github.gsswain.starters.pubsub.test.EnablePubSubEmulatorTest`
- **Target / Retention**: `@Target(ElementType.TYPE)`, `@Retention(RetentionPolicy.RUNTIME)`, `@Documented`, `@Inherited`
- **Meta-annotations**: `@ImportAutoConfiguration(PubSubTestcontainersAutoConfiguration.class)` + `@TestPropertySource(properties = "gsswain.pubsub.test.enabled=true")`
- **Attributes**:
  - `String[] topics() default {}` — optional inline topic names merged with `gsswain.pubsub.test.topics` and created idempotently by `PubSubEmulatorBootstrapper`.
  - `String[] subscriptions() default {}` — optional `"subName:topicName"` pairs merged with `gsswain.pubsub.test.subscriptions`.
- **Behavior**: While `PubSubTestcontainersAutoConfiguration` is auto-imported for full `@SpringBootTest` contexts by default (opt-out via `gsswain.pubsub.test.enabled=false`), `@EnablePubSubEmulatorTest` provides explicit opt-in for sliced tests, re-enables the emulator when globally disabled in `application-test.yml`, and allows concise per-test topic/subscription declarations.

---

## Code Style

All Java code uses **Java 25** features (records, immutable collections, pattern matching), **Google Java Format** via Spotless, **Jackson 3** (`tools.jackson.*`), and **Spring Boot 4** modular auto-configuration conventions.

### Runtime Auto-Configuration & W3C Trace Propagation Example

```java
package io.github.gsswain.starters.pubsub.tracing;

import com.google.protobuf.ByteString;
import com.google.pubsub.v1.PubsubMessage;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.HashMap;
import java.util.Map;
import java.util.Objects;

public final class PubSubTraceContextPropagator {

  private final Tracer tracer;
  private final Propagator propagator;

  public PubSubTraceContextPropagator(Tracer tracer, Propagator propagator) {
    this.tracer = Objects.requireNonNull(tracer, "tracer must not be null");
    this.propagator = Objects.requireNonNull(propagator, "propagator must not be null");
  }

  public PubsubMessage injectCurrentTraceContext(PubsubMessage message) {
    Span current = tracer.currentSpan();
    if (current == null) {
      return message;
    }
    Map<String, String> attributes = new HashMap<>(message.getAttributesMap());
    propagator.inject(current.context(), attributes, Map::put);
    return message.toBuilder().clearAttributes().putAllAttributes(attributes).build();
  }

  public Span.Builder extractSpanBuilder(PubsubMessage message) {
    Map<String, String> attributes = message.getAttributesMap();
    return propagator.extract(attributes, Map::get);
  }
}
```

### Test Starter Auto-Configuration Example (`DynamicPropertyRegistrar` + TC 2.0)

```java
package io.github.gsswain.starters.pubsub.test;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.gcloud.PubSubEmulatorContainer;
import org.testcontainers.utility.DockerImageName;

@AutoConfiguration
@ConditionalOnClass(PubSubEmulatorContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.pubsub.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(PubSubTestProperties.class)
public class PubSubTestcontainersAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  PubSubEmulatorContainer pubSubEmulatorContainer(PubSubTestProperties props) {
    var container =
        new PubSubEmulatorContainer(DockerImageName.parse(props.image()))
            .withReuse(props.reuse());
    container.start();
    return container;
  }

  @Bean
  DynamicPropertyRegistrar pubSubEmulatorProperties(
      PubSubEmulatorContainer container, PubSubTestProperties props) {
    return registry -> {
      registry.add("spring.cloud.gcp.pubsub.emulator-host", container::getEmulatorEndpoint);
      registry.add("spring.cloud.gcp.project-id", props::projectId);
      registry.add("spring.cloud.gcp.credentials.enabled", () -> "false");
    };
  }
}
```

---

## Testing Strategy

1. **Unit & Auto-Configuration Tests (`test` source set, no Docker required):**
   - Use Spring Boot `ApplicationContextRunner` to verify:
     - Default beans register when `spring-cloud-gcp-starter-pubsub` is on the classpath.
     - Master toggle `gsswain.pubsub.enabled=false` cleanly backs off all starter beans.
     - Consumer-supplied `PubSubPayloadSerializer` or `HealthIndicator` overrides defaults (`@ConditionalOnMissingBean`).
     - `PubSubDefaultsEnvironmentPostProcessor` applies defaults without overwriting explicit `application.yml` properties.
   - Verify `Jackson3PubSubPayloadSerializer` (`tools.jackson.databind.ObjectMapper`) and `ProtobufPubSubPayloadSerializer` round-trip payloads and set `content-type` / `protobuf-type` attributes.
   - Verify `PubSubTraceContextPropagator` injects `traceparent` on publish and extracts parent trace ID into a child span on consume using Micrometer's `SimpleTracer` / OTel test tracer.
   - Verify `PubSubHealthIndicator` returns `UP` on healthy probe, `DOWN` on exception or timeout.
2. **Integration Tests (`integrationTest` source set, Testcontainers 2.0):**
   - Boot a real Spring Boot 4 test context using `springboot-starter-pubsub-test` with ZERO manual `@DynamicPropertySource` code.
   - Verify `PubSubEmulatorBootstrapper` creates declared topics/subscriptions idempotently.
   - Publish JSON and Protobuf messages through `TracedPubSubPublisher`, consume via subscriber, assert payload equality AND verify that the consumer span shares the publisher's W3C `traceId`.
   - Verify `/actuator/health` includes the `pubsub` component reporting `UP`.
3. **Architecture & Mutation Tests (`archTest`, `pitest`):**
   - ArchUnit (`archunit-junit6`) verifies zero `com.fasterxml.jackson.*` (Jackson 2) imports, zero JUnit 4 imports, and `@AutoConfiguration` classes reside in expected packages.
   - JaCoCo enforces >= 80% line / 70% branch coverage; PITest enforces >= 60% mutation score on unit-tested logic.

---

## Boundaries

### Always
- Depend on `springboot-starter-core` (runtime) and `springboot-starter-core-test` (test) without re-implementing logging/OTel setup.
- Register all auto-configurations exclusively in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` (use `META-INF/spring.factories` only for `EnvironmentPostProcessor`).
- Use `org.springframework.boot.health.contributor.HealthIndicator` and `Health` (Spring Boot 4 health API).
- Use `tools.jackson.*` (Jackson 3) and `org.testcontainers.gcloud.PubSubEmulatorContainer` (Testcontainers 2.0.5).
- Guard every `@Bean` with `@ConditionalOnMissingBean` and respect explicit consumer properties over starter defaults.
- Ensure `PubSubEmulatorBootstrapper` handles `AlreadyExistsException` idempotently so reusable containers never fail on restart.

### Ask First
- Changing default flow-control, batching, or ack-extension defaults in a way that alters throughput/memory footprints for existing services.
- Adding Spring Integration / Spring Cloud Stream binder abstractions (not in V1 scope).
- Changing default trace propagation attribute names away from W3C standard (`traceparent`, `tracestate`).

### Never
- Hardcode GCP project IDs, credentials, or production emulator hosts in runtime auto-configuration.
- Pull in Jackson 2 (`com.fasterxml.jackson.*`), JUnit 4, or Testcontainers 1.x coordinates (`org.testcontainers:gcloud`).
- Block Netty/reactor event loops in health probes or message handlers; respect configured timeouts.
- Log raw message payloads at `INFO` or `WARN` level (risk of PII leakage).

---

## Success Criteria

1. Adding `springboot-starter-pubsub` alone configures Spring Cloud GCP Pub/Sub defaults, `TracedPubSubPublisher`, `PubSubPayloadSerializer`, and `PubSubHealthIndicator` with zero user `@Configuration` code.
2. Adding `springboot-starter-pubsub-test` starts `PubSubEmulatorContainer`, wires emulator host and no-credentials mode automatically, and creates configured topics/subscriptions before tests run.
3. End-to-end integration test proves a message published with an active OTel span arrives at the subscriber with the exact same W3C `traceId` in both Micrometer `Tracer` and structured JSON logs (`logging.googleapis.com/trace`).
4. Both JSON (Jackson 3) and Protobuf (`protobuf-java` 4.36.2) payloads round-trip cleanly across Pub/Sub emulator topics.
5. Setting `gsswain.pubsub.enabled=false` or `gsswain.pubsub.test.enabled=false` completely disables the respective auto-configuration without context errors.
6. `./gradlew :starters:starter-pubsub:qualityCheck :starters:starter-pubsub-test:qualityCheck` passes Spotless, unit tests, integration tests, ArchUnit, JaCoCo (>= 80% line / 70% branch), PITest (>= 60% mutation score), CycloneDX SBOM, and Trivy scan (and `:check` passes the fast local gate cleanly without Docker).

---

## Out of Scope (Deferred)

- **V2**: Spring Cloud Stream Pub/Sub binder integration and Dead-Letter Queue (DLQ) automatic policy provisioning helpers.
- **V2**: CloudEvents envelope wrapper (`io.cloudevents`) and Confluent/GCP Schema Registry validation.
- **V2**: Exactly-once delivery and ordering-key sharded partition helpers.
- **V2**: Reactive `PubSubReactiveFactory` WebFlux backpressure auto-tuning (basic Spring Cloud GCP reactive bean remains usable as-is in V1).

---

## Open Questions

1. **Emulator image pinning**: Should `gsswain.pubsub.test.image` default to a floating emulator tag (`gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators`) or a date/version-pinned tag (e.g., `...:501.0.0-emulators`) updated automatically by Dependabot/Renovate for deterministic CI?
2. **Health check strategy**: Should `PubSubHealthIndicator` default to a lightweight gRPC channel state check (zero IAM `pubsub.topics.get` cost) unless `gsswain.pubsub.health.probe-topic` is explicitly configured?
3. **Protobuf `Message` deserialization**: Should `ProtobufPubSubPayloadSerializer` resolve target classes via an explicit `Class<T>` parameter on the typed helper only, or also support a registry mapping `protobuf-type` full names to `Parser<?>`?
