# Spec: Sample Applications (`sample-mvc-app` & `sample-webflux-app`) — V1

## Objective

Provide two production-grade reference Spring Boot 4 applications inside the `gsswain-springboot-starters` monorepo — `samples/sample-mvc-app` (blocking Spring WebMVC + Virtual Threads) and `samples/sample-webflux-app` (reactive Spring WebFlux on Reactor Netty) — that serve as:

1. **Single-Version Consumer Proof:** Prove that a consumer application applies **only** `id("io.github.gsswain.starters.spring-boot-app")` (pinned to a single platform version) and declares starter and `*-test` starter dependencies with **zero version numbers**.
2. **End-to-End Integration Harness:** Exercise every runtime starter and `*-test` starter together (HTTP/2, JSON + Protobuf, Postgres/Flyway, Redis, Spanner, Pub/Sub, `RestClient`/`WebClient`, structured GCP Cloud Logging, OpenTelemetry W3C tracing, RFC 7807 `ProblemDetail`) against real Testcontainers 2.0.5 containers/emulators.
3. **Quality Gate Proof:** Prove that every check enforced by `io.github.gsswain.starters.spring-boot-app` (`spotlessCheck`, `test`, `integrationTest`, `contractTest`, `archTest`, `jacocoTestCoverageVerification`, `pitest`, `cyclonedxBom`) passes cleanly on realistic application code.
4. **WebMVC / WebFlux Isolation Proof:** Verify via classpath and ArchUnit checks that `sample-mvc-app` contains zero WebFlux server classes and `sample-webflux-app` contains zero Servlet/Tomcat/WebMVC classes.

---

## Tech Stack

| Layer | Technology / Coordinate | Version / Source |
|---|---|---|
| Language & Runtime | Java 25 LTS (Gradle toolchain; Virtual Threads enabled via `starter-core`) | Java 25 (21 LTS local fallback) |
| Build System | Gradle Kotlin DSL (`io.github.gsswain.starters.spring-boot-app`) | Gradle `9.9.2` |
| Framework | Spring Boot `4.1.3` (Spring Framework 7, Jakarta EE 11, Jackson 3 `tools.jackson.*`, JUnit 6) | Managed by `springboot-starters-bom` |
| Cloud / GCP | Spring Cloud `2025.1.x` (Oakwood), Spring Cloud GCP `8.3.1` | Managed by `springboot-starters-bom` |
| Protobuf | `protobuf-java` `4.36.2` (aligned with GCP BOM) + `com.google.protobuf` Gradle plugin `0.10.1` | Managed by `springboot-starters-bom` / convention plugin |
| MVC App Starters | `springboot-starter-web`, `springboot-starter-postgres`, `springboot-starter-redis`, `springboot-starter-pubsub`, `springboot-starter-webclient` (+ matching `*-test` starters) | Single version via `spring-boot-app` plugin |
| WebFlux App Starters | `springboot-starter-webflux`, `springboot-starter-spanner`, `springboot-starter-pubsub`, `springboot-starter-webclient` (+ matching `*-test` starters) | Single version via `spring-boot-app` plugin |
| Integration Testing | Testcontainers `2.0.5` (`testcontainers-postgresql`, `testcontainers-gcloud`, `testcontainers-junit-jupiter`, `redis:7-alpine`, WireMock) | Pulled transitively by `*-test` starters |
| Contract Testing | Pact JVM `4.7.7` (`au.com.dius.pact.consumer:junit5`, `au.com.dius.pact.provider:spring7`) | Managed by `springboot-starters-bom` |
| Architecture Testing | ArchUnit `1.5.0` (`com.tngtech.archunit:archunit-junit6`) | Configured by `convention-plugins` |
| Quality & Security | Spotless `8.12.0` (Google Java Format), JaCoCo `0.8.16` (>=80% line / >=70% branch), PITest `1.19.0` / `1.30.2` / `pitest-junit5-plugin` `1.2.3` (>=60% mutation), CycloneDX `3.6.1`, Trivy `v0.76.2` | Configured by `convention-plugins` |

---

## Commands

Run from monorepo root `/Users/gsswain/ai-code/code/spring-boot-starters`:

```bash
# Build & verify both sample apps (fast local gate: compile, spotless, unit, arch, coverage)
./gradlew :samples:sample-mvc-app:check :samples:sample-webflux-app:check

# Run full CI quality gate across both sample apps (check + contractTest + integrationTest + pitest + cyclonedxBom + trivyScan)
./gradlew :samples:sample-mvc-app:qualityCheck :samples:sample-webflux-app:qualityCheck

# Run unit tests only (fast, no Docker required)
./gradlew :samples:sample-mvc-app:test :samples:sample-webflux-app:test

# Run Testcontainers integration tests (requires Docker daemon)
./gradlew :samples:sample-mvc-app:integrationTest :samples:sample-webflux-app:integrationTest

# Run Pact consumer & provider contract tests
./gradlew :samples:sample-mvc-app:contractTest :samples:sample-webflux-app:contractTest

# Run ArchUnit architecture tests
./gradlew :samples:sample-mvc-app:archTest :samples:sample-webflux-app:archTest

# Run PITest mutation testing (enforces >= 60% mutation threshold)
./gradlew :samples:sample-mvc-app:pitest :samples:sample-webflux-app:pitest

# Run JaCoCo coverage verification (enforces >= 80% line, >= 70% branch)
./gradlew :samples:sample-mvc-app:jacocoTestCoverageVerification :samples:sample-webflux-app:jacocoTestCoverageVerification

# Format code with Spotless (Google Java Format)
./gradlew :samples:sample-mvc-app:spotlessApply :samples:sample-webflux-app:spotlessApply

# Generate CycloneDX SBOMs for both sample apps
./gradlew :samples:sample-mvc-app:cyclonedxBom :samples:sample-webflux-app:cyclonedxBom

# Run sample apps locally (requires backing emulators/env vars or local Docker Compose)
./gradlew :samples:sample-mvc-app:bootRun
./gradlew :samples:sample-webflux-app:bootRun
```

---

## Project Structure

```text
samples/
├── sample-mvc-app/                                  # Order Service (Spring WebMVC + Virtual Threads)
│   ├── build.gradle.kts                             # Applies spring-boot-app plugin; ZERO versions on starters
│   └── src/
│       ├── main/
│       │   ├── proto/
│       │   │   └── order.proto                      # Proto3 contract (OrderRequest, OrderResponse, OrderCreatedEvent)
│       │   ├── java/io/github/gsswain/samples/mvc/
│       │   │   ├── SampleMvcApplication.java
│       │   │   ├── api/
│       │   │   │   ├── OrderController.java         # JSON + application/x-protobuf HTTP/2 endpoints
│       │   │   │   ├── CreateOrderRequest.java      # Java 25 record (Jackson 3 JSON DTO)
│       │   │   │   └── OrderResponse.java           # Java 25 record (Jackson 3 JSON DTO)
│       │   │   ├── domain/
│       │   │   │   ├── Order.java                   # Domain aggregate / entity
│       │   │   │   ├── OrderStatus.java
│       │   │   │   ├── OrderValidationException.java
│       │   │   │   └── OrderNotFoundException.java
│       │   │   ├── service/
│       │   │   │   └── OrderService.java            # Orchestrates Inventory client, Postgres, Redis cache, Pub/Sub
│       │   │   ├── repository/
│       │   │   │   └── OrderRepository.java         # Postgres persistence
│       │   │   ├── cache/
│       │   │   │   └── OrderCache.java              # Redis cache backed by starter-redis
│       │   │   ├── client/
│       │   │   │   └── InventoryClient.java         # HTTP/2 RestClient + Protobuf/JSON downstream call
│       │   │   └── messaging/
│       │   │       └── OrderEventPublisher.java     # Pub/Sub publisher with W3C traceparent propagation
│       │   └── resources/
│       │       ├── application.yml                  # Minimal app config (relies on starter defaults)
│       │       └── db/migration/
│       │           └── V1__create_orders_table.sql  # Flyway migration for Postgres
│       ├── test/java/io/github/gsswain/samples/mvc/
│       │   ├── service/OrderServiceTest.java        # Pure JUnit 6 unit tests (high branch + mutation coverage)
│       │   └── api/OrderControllerWebTest.java      # Boot 4 WebMVC slice test (JSON + Protobuf + ProblemDetail)
│       ├── integrationTest/
│       │   ├── java/io/github/gsswain/samples/mvc/
│       │   │   └── OrderEndToEndIntegrationTest.java # Postgres + Redis + Pub/Sub + WireMock + HTTP/2 + Trace/Logs
│       │   └── resources/
│       │       └── application-test.yml             # Test topic/wiremock overrides only
│       ├── contractTest/
│       │   ├── java/io/github/gsswain/samples/mvc/
│       │   │   ├── InventoryPactConsumerTest.java   # Pact JVM 4.7.7 consumer test (junit5)
│       │   │   └── OrderPactProviderTest.java       # Pact JVM 4.7.7 provider test (spring7)
│       │   └── resources/pacts/
│       │       └── checkout-ui-order-service.json   # Checked-in consumer contract verified by provider test
│       └── archTest/java/io/github/gsswain/samples/mvc/
│           └── MvcArchitectureTest.java             # ArchUnit 1.5.0 (archunit-junit6): layers, no WebFlux, no field injection
│
└── sample-webflux-app/                              # Event Ledger Service (Spring WebFlux + Reactor Netty)
    ├── build.gradle.kts                             # Applies spring-boot-app plugin; ZERO versions on starters
    └── src/
        ├── main/
        │   ├── proto/
        │   │   └── event.proto                      # Proto3 contract (LedgerEventRequest, LedgerEventResponse)
        │   ├── java/io/github/gsswain/samples/webflux/
        │   │   ├── SampleWebFluxApplication.java
        │   │   ├── api/
        │   │   │   ├── EventController.java         # Reactive Mono/Flux JSON + application/x-protobuf HTTP/2 endpoints
        │   │   │   ├── CreateEventRequest.java      # Java 25 record
        │   │   │   └── EventResponse.java           # Java 25 record
        │   │   ├── domain/
        │   │   │   ├── LedgerEvent.java             # Spanner-mapped entity + domain validation
        │   │   │   └── EventNotFoundException.java
        │   │   ├── service/
        │   │   │   └── EventLedgerService.java      # Reactive pipeline preserving OTel trace/MDC across Schedulers
        │   │   ├── repository/
        │   │   │   └── SpannerEventRepository.java  # Cloud Spanner repository wrapped on boundedElastic
        │   │   ├── client/
        │   │   │   └── EnrichmentClient.java        # Reactive WebClient HTTP/2 + Protobuf/JSON downstream call
        │   │   └── messaging/
        │   │       ├── EventPubSubPublisher.java    # Publishes events with traceparent attribute
        │   │       └── EventPubSubSubscriber.java   # Consumes inbound events & restores trace context
        │   └── resources/
        │       ├── application.yml                  # Minimal app config (relies on starter defaults)
        │       └── db/spanner/01-schema.sql         # DDL loaded automatically by starter-spanner-test bootstrapper (classpath*:db/spanner/*.sql)
        ├── test/java/io/github/gsswain/samples/webflux/
        │   ├── service/EventLedgerServiceTest.java  # Reactor StepVerifier unit tests
        │   └── api/EventControllerWebFluxTest.java  # Boot 4 WebFlux slice test (WebTestClient JSON + Protobuf)
        ├── integrationTest/
        │   ├── java/io/github/gsswain/samples/webflux/
        │   │   ├── EventEndToEndIntegrationTest.java # Spanner + Pub/Sub + WireMock + HTTP/2 + Protobuf
        │   │   └── ReactorTracePropagationIntegrationTest.java # Proves traceId/spanId & MDC across Reactor operators
        │   └── resources/
        │       └── application-test.yml
        ├── contractTest/
        │   ├── java/io/github/gsswain/samples/webflux/
        │   │   ├── EnrichmentPactConsumerTest.java  # Pact JVM 4.7.7 consumer test
        │   │   └── EventPactProviderTest.java       # Pact JVM 4.7.7 provider test (spring7)
        │   └── resources/pacts/
        │       └── analytics-event-ledger.json
        └── archTest/java/io/github/gsswain/samples/webflux/
            └── WebFluxArchitectureTest.java         # ArchUnit 1.5.0: layers, no Servlet/WebMVC, reactive hygiene
```

---

## Code Style

All Java code is formatted by Spotless (`8.12.0`, Google Java Format) and adheres to Java 25 idioms (records, pattern matching, immutable collections, constructor injection only, no `@Autowired` field injection).

### Single-Version Consumer `build.gradle.kts` (`samples/sample-mvc-app/build.gradle.kts`)

```kotlin
plugins {
    // External consumers specify a single Boot-aligned version here, e.g.:
    // id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_1"
    // Inside this monorepo, the version is resolved via includeBuild("convention-plugins").
    id("io.github.gsswain.starters.spring-boot-app")
    id("com.google.protobuf")
}

dependencies {
    // Zero version numbers — all versions come from springboot-starters-bom auto-imported by the plugin
    implementation("io.github.gsswain.starters:springboot-starter-web")
    implementation("io.github.gsswain.starters:springboot-starter-postgres")
    implementation("io.github.gsswain.starters:springboot-starter-redis")
    implementation("io.github.gsswain.starters:springboot-starter-pubsub")
    implementation("io.github.gsswain.starters:springboot-starter-webclient")

    testImplementation("io.github.gsswain.starters:springboot-starter-web-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-postgres-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-redis-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-pubsub-test")
    testImplementation("io.github.gsswain.starters:springboot-starter-webclient-test")
}
```

### Dual JSON & Protobuf Controller Snippet (`samples/sample-mvc-app`)

```java
package io.github.gsswain.samples.mvc.api;

import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.proto.OrderProto;
import io.github.gsswain.samples.mvc.service.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

  public static final String APPLICATION_X_PROTOBUF = "application/x-protobuf";

  private final OrderService orderService;

  public OrderController(OrderService orderService) {
    this.orderService = orderService;
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<OrderResponse> createJson(@Valid @RequestBody CreateOrderRequest request) {
    Order created = orderService.createOrder(request.sku(), request.quantity(), request.currency());
    return ResponseEntity.created(URI.create("/api/v1/orders/" + created.id()))
        .body(OrderResponse.from(created));
  }

  @PostMapping(
      consumes = {APPLICATION_X_PROTOBUF, MediaType.APPLICATION_PROTOBUF_VALUE},
      produces = APPLICATION_X_PROTOBUF)
  public ResponseEntity<OrderProto.OrderResponse> createProtobuf(
      @RequestBody OrderProto.OrderRequest request) {
    Order created =
        orderService.createOrder(
            request.getSku(), request.getQuantity(), request.getCurrency());
    return ResponseEntity.created(URI.create("/api/v1/orders/" + created.id()))
        .body(toProto(created));
  }

  @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public OrderResponse getJson(@PathVariable String id) {
    return OrderResponse.from(orderService.getOrder(id));
  }

  @GetMapping(
      value = "/{id}",
      produces = {APPLICATION_X_PROTOBUF, MediaType.APPLICATION_PROTOBUF_VALUE})
  public OrderProto.OrderResponse getProtobuf(@PathVariable String id) {
    return toProto(orderService.getOrder(id));
  }

  private static OrderProto.OrderResponse toProto(Order order) {
    return OrderProto.OrderResponse.newBuilder()
        .setId(order.id())
        .setSku(order.sku())
        .setQuantity(order.quantity())
        .setCurrency(order.currency())
        .setStatus(order.status().name())
        .build();
  }
}
```

### Reactive Trace & MDC Propagation Snippet (`samples/sample-webflux-app`)

```java
package io.github.gsswain.samples.webflux.service;

import io.github.gsswain.samples.webflux.client.EnrichmentClient;
import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.samples.webflux.messaging.EventPubSubPublisher;
import io.github.gsswain.samples.webflux.repository.SpannerEventRepository;
import io.micrometer.tracing.Tracer;
import java.time.Instant;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@Service
public class EventLedgerService {

  private static final Logger log = LoggerFactory.getLogger(EventLedgerService.class);

  private final SpannerEventRepository repository;
  private final EnrichmentClient enrichmentClient;
  private final EventPubSubPublisher publisher;
  private final Tracer tracer;

  public EventLedgerService(
      SpannerEventRepository repository,
      EnrichmentClient enrichmentClient,
      EventPubSubPublisher publisher,
      Tracer tracer) {
    this.repository = repository;
    this.enrichmentClient = enrichmentClient;
    this.publisher = publisher;
    this.tracer = tracer;
  }

  public Mono<LedgerEvent> recordEvent(String eventType, String payload) {
    if (eventType == null || eventType.isBlank()) {
      return Mono.error(new IllegalArgumentException("eventType must not be blank"));
    }
    return enrichmentClient
        .enrich(eventType)
        .flatMap(
            enrichmentTag ->
                Mono.fromCallable(
                        () -> {
                          String traceId =
                              tracer.currentSpan() != null
                                  ? tracer.currentSpan().context().traceId()
                                  : MDC.get("traceId");
                          log.info(
                              "Persisting ledger event type={} traceId={}", eventType, traceId);
                          LedgerEvent event =
                              new LedgerEvent(
                                  UUID.randomUUID().toString(),
                                  eventType,
                                  enrichmentTag,
                                  payload,
                                  Instant.now());
                          return repository.save(event);
                        })
                    .subscribeOn(Schedulers.boundedElastic()))
        .flatMap(saved -> publisher.publish(saved).thenReturn(saved));
  }
}
```

---

## Testing Strategy

Both sample apps implement all four Gradle test suites (`test`, `integrationTest`, `contractTest`, `archTest`) plus coverage and mutation gates wired by `io.github.gsswain.starters.spring-boot-app`:

| Test Suite / Gate | `sample-mvc-app` Verification | `sample-webflux-app` Verification |
|---|---|---|
| **Unit (`test`)** | JUnit 6 tests for `OrderService` business rules, validation exceptions, cache hit/miss paths, and Boot 4 `@WebMvcTest` slice tests using `ProtobufMockMvcSupport` and `ProblemDetailResultMatchers` (`springboot-starter-web-test`) verifying JSON, `application/x-protobuf`, and RFC 7807 `ProblemDetail` (`400`/`404`). | JUnit 6 + Reactor `StepVerifier` tests for `EventLedgerService`, validation errors, and Boot 4 `@WebFluxTest` slice tests using `ProtobufWebTestClientSupport` and `ProblemDetailWebTestClientAssertions` (`springboot-starter-webflux-test`) verifying JSON, `application/x-protobuf`, and reactive RFC 7807 `ProblemDetail`. |
| **Integration (`integrationTest`)** | Full `@WebIntegrationTest` (`@SpringBootTest(webEnvironment = RANDOM_PORT)`) + `@EnableWireMockContainer` (`springboot-starter-webclient-test`, `ProtobufWireMockSupport`) booting **zero-boilerplate Testcontainers** from `*-test` starters: `PostgreSQLContainer` (with Flyway migration & Cloud SQL auto-disabled), Redis (`redis:7-alpine`), `PubSubEmulatorContainer`, and WireMock. Verifies: (1) HTTP/2 (`h2c`) negotiation with Java `HttpClient` / `RestClient`, (2) JSON + Protobuf round-trip, (3) Postgres persistence + Redis cache hit on second read, (4) Pub/Sub message published with W3C `traceparent` attribute verified via `TracingTestSupport`, (5) GCP structured JSON log output verified via `LogCaptureExtension` (`severity`, `logging.googleapis.com/trace`, `logging.googleapis.com/spanId`), (6) Actuator `/actuator/health/liveness`, `/actuator/health/readiness`, and `/actuator/prometheus`. | Full `@WebFluxIntegrationTest` + `@EnableWireMockContainer` booting **zero-boilerplate Testcontainers** from `*-test` starters: `SpannerEmulatorContainer` (with DDL schema auto-loaded), `PubSubEmulatorContainer`, and WireMock. Verifies: (1) Reactor Netty HTTP/2 (`h2c`) JSON + Protobuf round-trip, (2) Spanner persistence, (3) Pub/Sub publish & subscribe end-to-end, (4) **Reactor trace/MDC propagation** via `ReactiveContextPropagationAssertions`, `TracingTestSupport`, and `LogCaptureExtension` asserting the exact incoming W3C `traceparent` trace ID appears in downstream WireMock headers, Spanner thread (`boundedElastic`) structured logs, and emitted Pub/Sub message attributes, (5) Actuator health & Prometheus endpoints. |
| **Contract (`contractTest`)** | Pact JVM `4.7.7` consumer test (`au.com.dius.pact.consumer:junit5`) generating a pact against `inventory-service`; Pact provider verification (`au.com.dius.pact.provider:spring7`) verifying `checkout-ui-order-service.json` against `OrderController` with mocked service state. | Pact JVM `4.7.7` consumer test generating a pact against `enrichment-service`; Pact provider verification (`spring7`) verifying `analytics-event-ledger.json` against reactive `EventController`. |
| **Architecture (`archTest`)** | ArchUnit `1.5.0` (`archunit-junit6`) importing reusable `CoreArchRules` (`springboot-starter-core-test`) plus enforcing: layered architecture (`api -> service -> repository/cache/client/messaging`), no field injection, no imports of `org.springframework.web.reactive.function.server..` in app code and no `spring-boot-starter-webflux` / `org.springframework.boot.webflux.autoconfigure..` WebFlux server dependencies on classpath (note: `springboot-starter-webclient` intentionally brings `spring-webflux` client classes for `WebClient`), no `com.fasterxml.jackson` (Jackson 2) imports in app code. | ArchUnit `1.5.0` (`archunit-junit6`) importing reusable `CoreArchRules` (`springboot-starter-core-test`) plus enforcing: layered architecture, no field injection, no `jakarta.servlet` / Spring WebMVC imports, no `com.fasterxml.jackson` (Jackson 2) imports, and no direct `.block()` calls inside `api` or `service` reactive flows. |
| **Coverage & Mutation (`jacoco`, `pitest`)** | JaCoCo >= 80% line & >= 70% branch coverage; PITest >= 60% mutation score (excluding generated `*Proto` classes from coverage/mutation). | JaCoCo >= 80% line & >= 70% branch coverage; PITest >= 60% mutation score (excluding generated `*Proto` classes from coverage/mutation). |

---

## Boundaries

### Always
- Apply `id("io.github.gsswain.starters.spring-boot-app")` as the sole platform convention plugin in each sample app's `build.gradle.kts`.
- Declare all `springboot-starter-*` and `springboot-starter-*-test` dependencies with **no explicit version numbers**.
- Keep `application.yml` minimal — rely on starter defaults for HTTP/2, Virtual Threads, structured logging, OTel tracing, Actuator, HikariCP, Lettuce, Spanner, and Pub/Sub so defaults are genuinely proven.
- Exclude generated Protobuf classes (`**/proto/**`) from JaCoCo and PITest coverage targets via convention plugin defaults or sample app extension config so mutation/coverage metrics reflect handwritten application code.
- Use explicit `application/x-protobuf` / `application/protobuf` `Content-Type` and `Accept` headers in all Protobuf tests (avoiding implicit Jackson fallback).
- Offload blocking Spanner SDK calls in `sample-webflux-app` onto `Schedulers.boundedElastic()` so Netty event loop threads are never blocked.

### Ask First
- Before adding a third sample app (e.g., gRPC or Kafka/Cloud Tasks) or introducing a shared `samples/sample-common` module (keep each sample self-contained so it mirrors a real standalone microservice consumer).
- Before relaxing JaCoCo (< 80% line / < 70% branch) or PITest (< 60% mutation) thresholds for either sample app.
- Before adding Pact Broker publishing (V1 uses local filesystem pacts in `src/contractTest/resources/pacts/`).

### Never
- Never declare explicit versions on any `io.github.gsswain.starters:*` dependency, Spring Boot dependency, Testcontainers dependency, or GCP dependency inside `samples/*/build.gradle.kts`.
- Never manually instantiate `PostgreSQLContainer`, `PubSubEmulatorContainer`, `SpannerEmulatorContainer`, or Redis `GenericContainer` in sample app tests — all container wiring MUST come from the `*-test` starters to prove zero-boilerplate consumer ergonomics.
- Never import `springboot-starter-webflux` into `sample-mvc-app` or `springboot-starter-web` into `sample-webflux-app`.
- Never add body-logging servlet/webflux filters that buffer binary `application/x-protobuf` streams in `sample-webflux-app` (prevents direct-memory leaks and payload corruption).
- Never commit real GCP credentials, project IDs, or API keys into `samples/`.

---

## Success Criteria

1. **Zero-Version Consumer Build:** Inspecting `samples/sample-mvc-app/build.gradle.kts` and `samples/sample-webflux-app/build.gradle.kts` confirms zero version strings on all dependencies; both build cleanly both inside the monorepo and when copied into an isolated consumer test project referencing a published `io.github.gsswain.starters.spring-boot-app` version.
2. **All Gradle Gates Pass:** `./gradlew :samples:sample-mvc-app:qualityCheck :samples:sample-webflux-app:qualityCheck` (covering `check`, `contractTest`, `integrationTest`, `pitest`, `cyclonedxBom`, and `trivyScan`) exits `0`.
3. **HTTP/2 & Dual Serialization Proven:** Integration tests in both apps assert HTTP protocol `HTTP_2` (`h2c`), valid Jackson 3 JSON responses, valid Protobuf (`application/x-protobuf`) binary responses deserialized back into `OrderProto`/`EventProto` messages, and RFC 7807 `ProblemDetail` (`application/problem+json`) responses on invalid input.
4. **All GCP & Data Starters Proven End-to-End:**
   - `sample-mvc-app` proves Postgres write+Flyway migration, Redis cache hit/eviction, Pub/Sub publish with W3C `traceparent` attribute, and `RestClient` HTTP/2 call against WireMock.
   - `sample-webflux-app` proves Spanner write/read against `SpannerEmulatorContainer`, Pub/Sub publish + subscriber consumption, reactive `WebClient` HTTP/2 call against WireMock, and end-to-end Reactor trace/MDC propagation across `boundedElastic` and outbound calls.
5. **Strict WebMVC / WebFlux Isolation:** `MvcArchitectureTest` and `WebFluxArchitectureTest` pass, and Gradle dependency insight confirms no Servlet container in `sample-webflux-app` and no WebFlux server in `sample-mvc-app`.
6. **Quality Thresholds Met:** JaCoCo reports >= 80% line and >= 70% branch coverage; PITest reports >= 60% mutation score; Spotless reports zero formatting violations; CycloneDX generates valid SBOM artifacts for both apps.

---

## Out of Scope (Deferred)

- **TLS / mTLS HTTP/2 (`h2` via ALPN) certificate provisioning:** V1 tests `h2c` in Testcontainers; TLS ALPN certificate rotation and Cloud Load Balancer/Istio mTLS setup are documented in `docs/architecture.md` and deferred to V2.
- **R2DBC reactive Postgres sample:** Deferred to V2 alongside `starter-postgres` R2DBC support.
- **Live Pact Broker / Pactflow integration:** V1 runs Pact consumer generation and provider verification against checked-in pact JSON files; hosted Pact Broker publishing (`can-i-deploy`) is deferred to V2.
- **Deployment manifests (Dockerfiles, Helm charts, Cloud Run / GKE YAML):** Deferred to V2; V1 focuses on build, runtime, and verification proof.
- **Load / Chaos benchmarking (k6, Gatling, BlockHound runtime agent):** Deferred to V2.

---

## Open Questions

1. **Protobuf Plugin Registration:** Should `io.github.gsswain.starters.spring-boot-app` automatically apply `com.google.protobuf` (`0.10.1`) and configure `protoc` `4.36.2` when `src/main/proto` exists, or should consumers apply `id("com.google.protobuf")` (version managed via plugin management / catalog)? Auto-applying or providing an opt-in helper keeps `samples/*/build.gradle.kts` strictly single-version even for Protobuf consumers.
2. **Spanner Reactive Access Pattern:** Since Spring Cloud GCP `8.3.1` Spanner templates are synchronous/blocking under the hood, confirming whether `sample-webflux-app` should wrap `SpannerTemplate` calls with `Mono.fromCallable(...).subscribeOn(Schedulers.boundedElastic())` directly or via a small reactive adapter provided by `springboot-starter-spanner`.
3. **WireMock HTTP/2 Prior Knowledge (`h2c`):** Confirm in Phase 2 whether WireMock's container defaults cleanly negotiate `h2c` Upgrade vs Prior Knowledge with both Java `HttpClient` (`RestClient`) and Reactor Netty (`WebClient`), or if `starter-webclient-test` needs an explicit Jetty HTTP/2 connector flag on the WireMock container.
