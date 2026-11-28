# Spec: starter-webflux — V1

## Objective

Provide an opinionated, non-blocking Spring WebFlux starter (`springboot-starter-webflux`) and matching test starter (`springboot-starter-webflux-test`) on Reactor Netty for high-concurrency reactive services in the `gsswain-springboot-starters` monorepo.

Consumers apply `io.github.gsswain.starters.spring-boot-app` (single version) and declare `springboot-starter-webflux` without a version to automatically receive:
- **Spring Boot 4 modularized WebFlux on Reactor Netty** (`spring-boot-starter-webflux`) combined with `springboot-starter-core` (structured GCP JSON logging, OpenTelemetry/Micrometer tracing, Actuator probes).
- **HTTP/2 enabled by default on Reactor Netty** (`server.http2.enabled=true`), supporting `h2c` (cleartext HTTP/2) when TLS is disabled and ALPN `h2` automatically when `server.ssl.enabled=true` is configured.
- **Reactive Protocol Buffers codecs (`ProtobufEncoder` / `ProtobufDecoder`) auto-configured by default** for `application/x-protobuf` and `application/protobuf`, with safe direct-memory bounds (`maxInMemorySize`), automatic offloading of large Protobuf payloads onto `Schedulers.boundedElastic()` so Reactor Netty event loops are never blocked, and strict protection against binary `DataBuffer` body-logging leaks.
- **Reactor automatic context propagation enabled by default** (`spring.reactor.context-propagation=auto` + `Hooks.enableAutomaticContextPropagation()`), ensuring Micrometer/OpenTelemetry `traceId`/`spanId` and SLF4J MDC fields (`logging.googleapis.com/trace`, `logging.googleapis.com/spanId`) flow intact across `Mono`/`Flux` operators and scheduler hops.
- **RFC 7807 / RFC 9457 reactive error handling** covering both `@RestController` endpoints and functional `RouterFunction` / filter-level errors with `traceId` enrichment.
- **Strict isolation from Spring WebMVC / Servlet APIs** so reactive apps never accidentally boot Tomcat or block event loops.
- **Zero-boilerplate reactive testing (`springboot-starter-webflux-test`)** bundling Boot 4's `spring-boot-starter-webflux-test`, `WebTestClient` Protobuf helpers, context-propagation assertions, Netty direct-memory leak detection support, and Testcontainers 2.x integration support.

### Configuration Properties & Public API Contract

- **Property prefix:** `gsswain.webflux.*` (`io.github.gsswain.starters.webflux.WebFluxStarterProperties`)
  - `gsswain.webflux.http2.enabled` (`boolean`, default `true`) — sets `server.http2.enabled=true` as a low-precedence default and configures Netty HTTP/2 settings.
  - `gsswain.webflux.http2.max-concurrent-streams` (`long`, default `256`) — caps per-connection HTTP/2 streams on Reactor Netty to prevent stream-flood DoS.
  - `gsswain.webflux.protobuf.enabled` (`boolean`, default `true`) — registers reactive Protobuf encoder/decoder via `CodecCustomizer`.
  - `gsswain.webflux.protobuf.max-in-memory-size` (`DataSize`, default `2MB`) — hard cap for `ProtobufDecoder` buffering to protect Netty off-heap memory.
  - `gsswain.webflux.protobuf.offload-threshold` (`DataSize`, default `64KB`) — payloads exceeding this threshold are decoded/encoded on `Schedulers.boundedElastic()` rather than Netty event-loop threads.
  - `gsswain.webflux.context-propagation.enabled` (`boolean`, default `true`) — sets `spring.reactor.context-propagation=auto` default and activates Reactor automatic context propagation.
  - `gsswain.webflux.problem-details.enabled` (`boolean`, default `true`) — enables `spring.webflux.problemdetails.enabled=true` and reactive RFC 7807 handlers.
  - `gsswain.webflux.problem-details.include-trace-id` (`boolean`, default `true`) — includes Micrometer/OTel `traceId` in `ProblemDetail`.
  - `gsswain.webflux.problem-details.include-stacktrace` (`boolean`, default `false`).
  - `gsswain.webflux.logging.skip-binary-payloads` (`boolean`, default `true`) — skips body buffering/logging for `application/x-protobuf`, `application/protobuf`, and `application/octet-stream` streams.
- **Auto-configuration classes** (`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`):
  - `io.github.gsswain.starters.webflux.WebFluxNettyHttp2AutoConfiguration`
  - `io.github.gsswain.starters.webflux.WebFluxProtobufAutoConfiguration`
  - `io.github.gsswain.starters.webflux.WebFluxContextPropagationAutoConfiguration`
  - `io.github.gsswain.starters.webflux.WebFluxProblemDetailAutoConfiguration`
- **Environment defaults post-processor** (`META-INF/spring.factories`):
  - `io.github.gsswain.starters.webflux.WebFluxDefaultsEnvironmentPostProcessor` (sets low-precedence defaults for `server.http2.enabled=true`, `spring.webflux.problemdetails.enabled=true`, and `spring.reactor.context-propagation=auto`).
- **Public runtime utilities** (`io.github.gsswain.starters.webflux.*`):
  - `OffloadingProtobufDecoder` / `OffloadingProtobufEncoder` (wraps Spring `ProtobufDecoder`/`ProtobufEncoder`, safely releases `DataBuffer` on error/cancel, offloads payloads > `offloadThreshold` to `Schedulers.boundedElastic()`)
  - `BinarySafeMediaTypes` (`isBinary(MediaType)` guard for any HTTP logging `WebFilter`)
- **Public test starter helpers** (`io.github.gsswain.starters.webflux.test.*`):
  - `ProtobufWebTestClientSupport` (`withProtobufCodecs(WebTestClient)`, `postProtobuf(WebTestClient, String, Message)`, `expectProtobuf(ResponseSpec, Class<T>, Consumer<T>)`)
  - `ProblemDetailWebTestClientAssertions` (`expectProblemDetail(ResponseSpec, HttpStatus)`, `hasTraceId()`)
  - `ReactiveContextPropagationAssertions` (verifies `traceId` & MDC preservation across `Mono`/`Flux` + `boundedElastic` hops)
  - `@WebFluxIntegrationTest` (meta-annotation combining `@SpringBootTest(webEnvironment = RANDOM_PORT)`, `@AutoConfigureWebTestClient`, and base Testcontainers lifecycle support)

## Tech Stack

| Component | Version / Coordinate | Purpose |
|---|---|---|
| Language | Java 25 LTS (Gradle toolchain) | Runtime & compilation target |
| Build Tool | Gradle 9.9.2 (Kotlin DSL) | Multi-module build & publishing |
| Framework | Spring Boot 4.1.3 (`spring-boot-starter-webflux`, `spring-boot-starter-validation`) | Modular Boot 4 WebFlux + Reactor Netty |
| Core Starter | `io.github.gsswain.starters:springboot-starter-core` | Structured GCP JSON logging, OTel/Micrometer tracing, Actuator |
| Context Propagation | Micrometer `context-propagation` + `reactor-core` (managed by Boot 4 BOM) | Automatic Reactor `Context` ↔ `ThreadLocal`/MDC/OTel bridging |
| JSON Serialization | Jackson 3 (`tools.jackson.*`, managed by Boot 4 BOM) | Default JSON & `application/problem+json` codecs |
| Protobuf | `com.google.protobuf:protobuf-java:4.36.2` | Reactive `ProtobufEncoder` / `ProtobufDecoder` |
| Protobuf Build Plugin (tests) | `com.google.protobuf` Gradle plugin `0.10.1` | Compiles test-only `.proto` fixtures |
| Metadata Processor | `org.springframework.boot:spring-boot-configuration-processor` | Generates `spring-configuration-metadata.json` for `gsswain.webflux.*` |
| Test Starter Base | `io.github.gsswain.starters:springboot-starter-core-test`, `spring-boot-starter-webflux-test`, `io.projectreactor:reactor-test` | JUnit 6, `@WebFluxTest` (`org.springframework.boot.webflux.test.autoconfigure`), `WebTestClient`, `StepVerifier`, `@MockitoBean` |
| Integration & Containers | Testcontainers `2.0.5` (`testcontainers-junit-jupiter`) | Base Testcontainers lifecycle support |
| Contract Testing | Pact JVM `4.7.7` (`au.com.dius.pact.provider:spring7`) | Boot 4 / Spring 7 provider verification |
| Architecture Testing | ArchUnit `1.5.0` (`com.tngtech.archunit:archunit-junit6`) | Enforces WebFlux/WebMVC isolation & non-blocking rules |
| Mutation Testing | PITest (`info.solidsoft.pitest:1.19.0`, PIT `1.30.2`, `pitest-junit5-plugin:1.2.3`) | >= 60% mutation score gate |
| Coverage & Formatting | JaCoCo `0.8.16`, Spotless `8.12.0` (Google Java Format) | >= 80% line / 70% branch coverage; consistent formatting |
| Security & SBOM | CycloneDX `3.6.1` (`org.cyclonedx.bom`), Trivy `v0.76.2` | Generates `build/reports/sbom/bom.json` SBOM & scans Gradle/lockfile CVEs |

## Commands

```bash
# Build both starter-webflux and starter-webflux-test (compile + fast local check + packaging)
./gradlew :starters:starter-webflux:build :starters:starter-webflux-test:build

# Run full CI quality gate (spotlessCheck, test, archTest, contractTest, integrationTest, jacoco, pitest, cyclonedxBom, trivyScan)
./gradlew :starters:starter-webflux:qualityCheck :starters:starter-webflux-test:qualityCheck

# Run unit tests (ReactiveWebApplicationContextRunner + WebFluxTest + StepVerifier)
./gradlew :starters:starter-webflux:test :starters:starter-webflux-test:test

# Run integration tests (real Reactor Netty HTTP/2 h2c + TLS ALPN + Protobuf + Netty leak detector)
./gradlew :starters:starter-webflux:integrationTest :starters:starter-webflux-test:integrationTest

# Run ArchUnit isolation & reactive conventions tests
./gradlew :starters:starter-webflux:archTest :starters:starter-webflux-test:archTest

# Run Pact provider verification tests
./gradlew :starters:starter-webflux:contractTest

# Run PITest mutation testing (>= 60% threshold)
./gradlew :starters:starter-webflux:pitest

# Run JaCoCo coverage verification (>= 80% line, >= 70% branch)
./gradlew :starters:starter-webflux:jacocoTestCoverageVerification

# Generate CycloneDX SBOM and run Trivy vulnerability scan
./gradlew :starters:starter-webflux:cyclonedxBom :starters:starter-webflux-test:cyclonedxBom
./gradlew :starters:starter-webflux:trivyScan :starters:starter-webflux-test:trivyScan -Pspringboot.trivy.required=true

# Check and apply Spotless formatting
./gradlew :starters:starter-webflux:spotlessCheck :starters:starter-webflux-test:spotlessCheck
./gradlew :starters:starter-webflux:spotlessApply :starters:starter-webflux-test:spotlessApply
```

## Project Structure

```text
starters/
├── starter-webflux/
│   ├── build.gradle.kts
│   ├── README.md
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/webflux/
│       │   │   ├── WebFluxDefaultsEnvironmentPostProcessor.java
│       │   │   ├── WebFluxStarterProperties.java
│       │   │   ├── WebFluxNettyHttp2AutoConfiguration.java
│       │   │   ├── WebFluxProtobufAutoConfiguration.java
│       │   │   ├── OffloadingProtobufDecoder.java
│       │   │   ├── OffloadingProtobufEncoder.java
│       │   │   ├── BinarySafeMediaTypes.java
│       │   │   ├── WebFluxContextPropagationAutoConfiguration.java
│       │   │   ├── WebFluxProblemDetailAutoConfiguration.java
│       │   │   ├── GlobalReactiveExceptionHandler.java
│       │   │   └── FunctionalErrorWebExceptionHandler.java
│       │   └── resources/META-INF/
│       │       ├── spring.factories
│       │       └── spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       ├── test/                                    # Unit tests (ReactiveWebApplicationContextRunner)
│       │   ├── proto/sample_reactive.proto          # Test-only Protobuf fixture
│       │   └── java/io/github/gsswain/starters/webflux/
│       │       ├── WebFluxProtobufAutoConfigurationTest.java
│       │       ├── OffloadingProtobufCodecTest.java
│       │       ├── WebFluxContextPropagationAutoConfigurationTest.java
│       │       └── WebFluxProblemDetailAutoConfigurationTest.java
│       ├── integrationTest/                         # Real Reactor Netty HTTP/2 (h2c + ALPN), Protobuf, MDC, Leak check
│       │   └── java/io/github/gsswain/starters/webflux/
│       │       ├── WebFluxHttp2AndProtobufIntegrationTest.java
│       │       └── WebFluxTraceContextPropagationIntegrationTest.java
│       ├── archTest/                                # ArchUnit isolation from WebMVC/Servlet/Tomcat
│       │   └── java/io/github/gsswain/starters/webflux/
│       │       └── WebFluxStarterArchitectureTest.java
│       └── contractTest/                            # Pact Spring 7 provider verification tests
│           └── java/io/github/gsswain/starters/webflux/
└── starter-webflux-test/
    ├── build.gradle.kts
    ├── README.md
    └── src/
        ├── main/
        │   └── java/io/github/gsswain/starters/webflux/test/
        │       ├── ProtobufWebTestClientSupport.java
        │       ├── ProblemDetailWebTestClientAssertions.java
        │       ├── ReactiveContextPropagationAssertions.java
        │       └── WebFluxIntegrationTest.java
        └── test/
            ├── proto/test_fixture.proto
            └── java/io/github/gsswain/starters/webflux/test/
                ├── ProtobufWebTestClientSupportTest.java
                └── ReactiveContextPropagationAssertionsTest.java
```

## Code Style

- Follow Google Java Format enforced by Spotless `8.12.0`.
- Use Java 25 `record` classes for `@ConfigurationProperties` (`WebFluxStarterProperties`) with `DataSize` for memory/offload thresholds.
- Never block Reactor Netty event-loop threads (`reactor-http-nio-*` / `reactor-http-epoll-*`); offload payloads above `offloadThreshold` using `Schedulers.boundedElastic()` and always release `DataBuffer` instances in `doOnDiscard` / error paths.
- Guard all auto-configurations with `@ConditionalOnWebApplication(type = Type.REACTIVE)` and every `@Bean` with `@ConditionalOnMissingBean`.
- Never import `jakarta.servlet.*`, `org.springframework.web.servlet.*`, legacy `com.fasterxml.jackson.*`, or Boot 3 `@MockBean`.

```java
package io.github.gsswain.starters.webflux;

import com.google.protobuf.Message;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.codec.CodecCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.codec.protobuf.ProtobufDecoder;
import org.springframework.http.codec.protobuf.ProtobufEncoder;

/** Auto-configures reactive Protocol Buffers codecs with event-loop offloading for WebFlux. */
@AutoConfiguration
@ConditionalOnWebApplication(type = Type.REACTIVE)
@ConditionalOnClass({Message.class, ProtobufEncoder.class, ProtobufDecoder.class})
@EnableConfigurationProperties(WebFluxStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.webflux.protobuf",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebFluxProtobufAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(name = "gsswainProtobufCodecCustomizer")
  CodecCustomizer gsswainProtobufCodecCustomizer(WebFluxStarterProperties properties) {
    int maxBytes = Math.toIntExact(properties.protobuf().maxInMemorySize().toBytes());
    int offloadBytes = Math.toIntExact(properties.protobuf().offloadThreshold().toBytes());

    var decoder = new OffloadingProtobufDecoder(maxBytes, offloadBytes);
    var encoder = new OffloadingProtobufEncoder(offloadBytes);

    return configurer -> {
      configurer.customCodecs().register(decoder);
      configurer.customCodecs().register(encoder);
    };
  }
}
```

## Testing Strategy

- **Unit tests (`src/test`, JUnit 6 + `StepVerifier`):**
  - Use `ReactiveWebApplicationContextRunner` to verify default activation, property toggles (`gsswain.webflux.protobuf.enabled=false`, `gsswain.webflux.context-propagation.enabled=false`), consumer `@Bean` overrides, and non-activation in a `WebApplicationContextRunner` (Servlet).
  - Test `OffloadingProtobufDecoder` and `OffloadingProtobufEncoder` with `StepVerifier`:
    - Small payloads (< `64KB`) stay fast without unnecessary thread switches.
    - Large payloads (> `64KB`) execute protobuf parsing/serialization on a `boundedElastic-*` thread (asserted via thread name), not on the caller/event-loop thread.
    - Payloads exceeding `maxInMemorySize` emit `DataBufferLimitException` and release all pooled `DataBuffer`s (zero leak count on `NettyDataBufferFactory`).
  - Test `BinarySafeMediaTypes` against `application/x-protobuf`, `application/protobuf`, `application/octet-stream`, `application/json`, and `application/problem+json`.
  - Test `GlobalReactiveExceptionHandler` and `FunctionalErrorWebExceptionHandler` via `@WebFluxTest` (`org.springframework.boot.webflux.test.autoconfigure.WebFluxTest`) + `WebTestClient`.
- **Integration tests (`src/integrationTest`):**
  - Run with `-Dio.netty.leakDetection.level=PARANOID` to guarantee zero Netty `ByteBuf` / `DataBuffer` leaks across Protobuf encoding, decoding, and cancelled streams.
  - Boot a real Reactor Netty server on a random port and call it via HTTP/2 (`h2c` cleartext and TLS ALPN `h2`) verifying negotiated protocol, Protobuf round-trip (`application/x-protobuf` & `application/protobuf`), and default JSON fallback when `Accept` is omitted.
  - Verify end-to-end W3C `traceparent` header extraction propagates into `MDC.get("traceId")` (and GCP structured log fields from `starter-core`) inside a `Mono`/`Flux` handler that hops across `Schedulers.boundedElastic()`.
- **Architecture tests (`src/archTest`, ArchUnit 1.5.0 `archunit-junit6`):**
  - Assert zero dependencies on `org.springframework.web.servlet..`, `jakarta.servlet..`, `org.apache.catalina..`, or `com.fasterxml.jackson..`.
  - Assert no calls to `.block()`, `.blockFirst()`, or `.blockLast()` in `starter-webflux` main sources.
  - Assert every `*AutoConfiguration` class is annotated with `@AutoConfiguration` and registered in `AutoConfiguration.imports`.
- **Mutation & Coverage gates:**
  - JaCoCo: >= 80% line coverage, >= 70% branch coverage.
  - PITest: >= 60% mutation score on `starter-webflux` production classes.

## Boundaries

- **Always:**
  - Depend on `springboot-starter-core` (runtime) and `springboot-starter-core-test` (test), inheriting all versions from `springboot-starters-bom`.
  - Register auto-configurations in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` guarded by `@ConditionalOnWebApplication(type = Type.REACTIVE)` and `@ConditionalOnMissingBean`.
  - Enforce `maxInMemorySize` on Protobuf decoding and explicitly release `DataBuffer`s on cancel/error paths.
  - Keep binary `application/x-protobuf` / `application/protobuf` streams excluded from body-logging filters.
  - Run `integrationTest` with Netty `PARANOID` leak detection alongside Spotless, ArchUnit, JaCoCo, and PITest.
- **Ask first:**
  - Changing default Netty event-loop, `maxConcurrentStreams`, or `offloadThreshold` sizing parameters.
  - Adding new reactive server dependencies (e.g., RSocket, GraphQL, or Jetty Reactive server).
  - Adding BlockHound as a mandatory test-starter dependency (can conflict with Java 25 Virtual Thread internals unless verified).
- **Never:**
  - Pull `spring-boot-starter-webmvc`, `spring-webmvc`, `jakarta.servlet-api`, or Tomcat into `starter-webflux` or `starter-webflux-test`.
  - Call `.block()` or perform blocking I/O on Reactor Netty event-loop threads in starter code.
  - Buffer or log raw binary Protobuf request/response bodies in any `WebFilter`.
  - Use legacy Jackson 2 (`com.fasterxml.jackson.*`), Boot 3 `@MockBean`, or JUnit 4 APIs.

## Success Criteria

1. `./gradlew :starters:starter-webflux:build :starters:starter-webflux-test:build` succeeds on Java 25 + Gradle 9.9.2.
2. In a `ReactiveWebApplicationContextRunner`, HTTP/2 Netty customizer, Protobuf `CodecCustomizer`, context propagation, and reactive `ProblemDetail` handlers all register by default; in a Servlet `WebApplicationContextRunner`, none of them activate.
3. Integration test proves Reactor Netty negotiates `HTTP_2` over both `h2c` (plaintext default) and ALPN `h2` (TLS enabled).
4. Integration test proves reactive `Mono<ProtoMsg>` and `Flux<ProtoMsg>` endpoints succeed with `application/x-protobuf` and `application/protobuf`, large payloads (> `64KB`) execute serde on `boundedElastic`, and `PARANOID` Netty leak detection reports zero `LEAK:` messages (including on client-aborted streams).
5. Integration test proves an inbound W3C `traceparent` header propagates into both Micrometer `Tracer` and SLF4J MDC across `Mono.delay` and `publishOn(Schedulers.boundedElastic())` hops.
6. Both `@RestController` validation/runtime errors and `RouterFunction` errors return RFC 7807 `application/problem+json` with `traceId` and without stack traces.
7. ArchUnit (`archTest`) confirms zero WebMVC/Servlet/Tomcat dependencies and zero `.block*()` calls in main sources; JaCoCo (>= 80% line / >= 70% branch), PITest (>= 60%), and Spotless all pass.
8. `springboot-starter-webflux-test` enables a consumer `@WebFluxTest` to exchange and assert Protobuf payloads and context propagation cleanly using `ProtobufWebTestClientSupport`.

## Out of Scope (Deferred)

- **RSocket / WebSocket / Server-Sent Events (SSE) specialized presets** — Deferred to V2; standard WebFlux support remains available to consumers directly.
- **Reactive Spring Security / OAuth2 Resource Server defaults** — Deferred to V2 `starter-security`.
- **BlockHound automatic agent injection** — Deferred to V2 pending Java 25 compatibility verification.
- **gRPC over Netty server** — Deferred to V2; V1 focuses on HTTP/2 + Protobuf over WebFlux.
- **Protobuf JSON transcoding (`ProtobufJsonFormatHttpMessageConverter` equivalent)** — Deferred to V2; Jackson 3 handles JSON cleanly without Gson.

## Open Questions

1. **Offload threshold default (`64KB`):** Is `64KB` the preferred default cutoff for offloading Protobuf encode/decode to `Schedulers.boundedElastic()`, or should offloading be opt-in / configurable down to `0` (always offload)?
2. **Spring Boot 4 `CodecCustomizer` package verification:** Confirm during Phase 2 build whether Boot 4.1.3 places `CodecCustomizer` under `org.springframework.boot.http.codec.CodecCustomizer` (modularized from Boot 3's `org.springframework.boot.web.codec.CodecCustomizer`) and update the import accordingly.
3. **RouterFunction vs Controller error precedence:** Confirm whether `FunctionalErrorWebExceptionHandler` should be registered at `@Order(-2)` (taking precedence over Boot's default `DefaultErrorWebExceptionHandler` at `-1`) for all unhandled errors outside `@RestController`.
