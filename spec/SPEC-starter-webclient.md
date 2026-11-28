# Spec: starter-webclient — V1

## Objective

Provide a unified, production-ready outbound HTTP client starter (`springboot-starter-webclient`) and matching WireMock-backed test starter (`springboot-starter-webclient-test`) that supports **both** reactive `WebClient` (Reactor Netty) and blocking `RestClient` (JDK `HttpClient` / optional Jetty) in the `gsswain-springboot-starters` monorepo.

Consumers apply `io.github.gsswain.starters.spring-boot-app` (single version) and declare `springboot-starter-webclient` without a version to automatically receive:
- **Dual-client support without server bleed**: Works cleanly in Spring MVC services (`starter-web`), Spring WebFlux services (`starter-webflux`), and non-web worker apps — auto-configuring `RestClient.Builder` (via `spring-boot-starter-restclient`) and `WebClient.Builder` (via `spring-boot-starter-webclient`) without pulling in Tomcat or Reactor Netty HTTP servers.
- **HTTP/2 enabled by default** on both clients:
  - Reactive `WebClient`: Reactor Netty `HttpClient` configured for `H2` (ALPN over TLS) + `H2C` / `HTTP11` (configurable `h2c` upgrade vs prior knowledge to avoid mesh/server protocol hangs).
  - Blocking `RestClient`: JDK 25 `java.net.http.HttpClient` (`Version.HTTP_2`, Virtual Thread friendly) by default, with optional Jetty `JettyClientHttpRequestFactory` support when Jetty HTTP client is on the classpath or configured.
- **Protobuf codecs (`application/x-protobuf` and `application/protobuf`) auto-configured by default** for both `WebClient` (`ProtobufEncoder`/`ProtobufDecoder` with `maxInMemorySize` cap) and `RestClient` (`ProtobufHttpMessageConverter`), while keeping Jackson 3 JSON intact.
- **W3C trace-context propagation (`traceparent` / `tracestate`) and client metrics** wired automatically via Micrometer `ObservationRegistry` + OpenTelemetry from `springboot-starter-core`.
- **Sensible, externalized timeouts and connection-pool defaults** under `gsswain.webclient.*`, plus optional per-named-client overrides (`gsswain.webclient.clients.<name>.*`).
- **Zero-boilerplate contract & integration testing (`springboot-starter-webclient-test`)** providing a Testcontainers 2.x WireMock container (`wiremock/wiremock`) with HTTP/2 support, a JUnit 6 extension / `DynamicPropertyRegistrar`, and Protobuf + W3C `traceparent` stubbing/verification helpers.

### Configuration Properties & Public API Contract

- **Property prefix:** `gsswain.webclient.*` (`io.github.gsswain.starters.webclient.WebClientStarterProperties`)
  - `gsswain.webclient.http2.enabled` (`boolean`, default `true`) — enables HTTP/2 negotiation on both `WebClient` and `RestClient`.
  - `gsswain.webclient.http2.h2c-prior-knowledge` (`boolean`, default `false`) — when `false`, negotiates `h2c` upgrade / ALPN safely with HTTP/1.1 fallback; when `true`, forces cleartext HTTP/2 prior knowledge (for internal meshes/servers requiring prior knowledge).
  - `gsswain.webclient.timeouts.connect` (`Duration`, default `3s`).
  - `gsswain.webclient.timeouts.read` (`Duration`, default `10s`).
  - `gsswain.webclient.timeouts.write` (`Duration`, default `10s`).
  - `gsswain.webclient.timeouts.response` (`Duration`, default `15s`).
  - `gsswain.webclient.pool.max-connections` (`int`, default `500`) — Reactor Netty `ConnectionProvider` max connections.
  - `gsswain.webclient.pool.max-idle-time` (`Duration`, default `20s`).
  - `gsswain.webclient.pool.max-life-time` (`Duration`, default `5m`).
  - `gsswain.webclient.pool.pending-acquire-timeout` (`Duration`, default `5s`).
  - `gsswain.webclient.protobuf.enabled` (`boolean`, default `true`).
  - `gsswain.webclient.protobuf.max-in-memory-size` (`DataSize`, default `2MB`).
  - `gsswain.webclient.observability.enabled` (`boolean`, default `true`) — attaches `ObservationRegistry` and W3C trace propagation.
  - `gsswain.webclient.clients.<name>.base-url` (`String`, optional) — named client base URL override.
  - `gsswain.webclient.clients.<name>.timeouts.*` (optional per-client timeout overrides).
  - `gsswain.webclient.clients.<name>.http2.*` (optional per-client HTTP/2 overrides).
- **Auto-configuration classes** (`META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`):
  - `io.github.gsswain.starters.webclient.ReactiveWebClientAutoConfiguration` (customizes `WebClient.Builder` via `org.springframework.boot.webclient.WebClientCustomizer`)
  - `io.github.gsswain.starters.webclient.BlockingRestClientAutoConfiguration` (customizes `RestClient.Builder` via `org.springframework.boot.restclient.RestClientCustomizer`)
  - `io.github.gsswain.starters.webclient.GsswainClientFactoryAutoConfiguration` (exposes `GsswainHttpClientFactory`)
- **Public runtime API** (`io.github.gsswain.starters.webclient.*`):
  - `GsswainHttpClientFactory` (`webClient(String clientName)`, `restClient(String clientName)` — builds named clients inheriting global HTTP/2, Protobuf, timeout, and OTel observation defaults with per-client overrides).
- **Public test starter helpers** (`io.github.gsswain.starters.webclient.test.*`):
  - `WireMockTestContainer` (extends Testcontainers 2.x `GenericContainer<WireMockTestContainer>` running `wiremock/wiremock:3.13.2` with HTTP/2 enabled and reusable container support)
  - `@EnableWireMockContainer` (JUnit 6 extension / `@TestConfiguration` managing container lifecycle, injecting `WireMock` client, and binding `gsswain.webclient.clients.<name>.base-url` via `DynamicPropertyRegistrar`)
  - `ProtobufWireMockSupport` (`protobufResponse(Message)`, `protobufResponse(int, Message)`, `matchingProtobufBody(Message)`, `verifyW3cTraceparentHeader(WireMock, String)`)

## Tech Stack

| Component | Version / Coordinate | Purpose |
|---|---|---|
| Language | Java 25 LTS (Gradle toolchain) | Includes `java.net.http.HttpClient` HTTP/2 + Virtual Threads |
| Build Tool | Gradle 9.9.2 (Kotlin DSL) | Multi-module build & publishing |
| Framework (Blocking Client) | Spring Boot 4.1.3 (`spring-boot-starter-restclient`) | Modular Boot 4 `RestClient` + `RestClientCustomizer` (`org.springframework.boot.restclient`) |
| Framework (Reactive Client) | Spring Boot 4.1.3 (`spring-boot-starter-webclient`, `io.projectreactor.netty:reactor-netty-http`) | Modular Boot 4 `WebClient` + `WebClientCustomizer` (`org.springframework.boot.webclient`) |
| Core Starter | `io.github.gsswain.starters:springboot-starter-core` | Micrometer `ObservationRegistry`, OTel W3C `traceparent` propagation, structured logging |
| JSON Serialization | Jackson 3 (`tools.jackson.*`, managed by Boot 4 BOM) | Default JSON client codecs |
| Protobuf | `com.google.protobuf:protobuf-java:4.36.2` | `ProtobufEncoder`/`ProtobufDecoder` (`WebClient`) & `ProtobufHttpMessageConverter` (`RestClient`) |
| Protobuf Build Plugin (tests) | `com.google.protobuf` Gradle plugin `0.10.1` | Compiles test-only `.proto` fixtures |
| Metadata Processor | `org.springframework.boot:spring-boot-configuration-processor` | Generates `spring-configuration-metadata.json` for `gsswain.webclient.*` |
| Test Starter Base | `io.github.gsswain.starters:springboot-starter-core-test`, Testcontainers `2.0.5` (`testcontainers-junit-jupiter`) | Container-based HTTP/2 & Protobuf testing on JUnit 6 |
| WireMock (Test Starter) | `org.wiremock:wiremock-jetty12:3.13.2` (client DSL) + Docker image `wiremock/wiremock:3.13.2` | WireMock container + Java stubbing/verification API (avoids Testcontainers 1.x / JUnit 4 conflicts) |
| Contract Testing | Pact JVM `4.7.7` (`au.com.dius.pact.consumer:junit5`) | Consumer contract verification for outbound calls |
| Architecture Testing | ArchUnit `1.5.0` (`com.tngtech.archunit:archunit-junit6`) | Enforces zero server-runtime bleed (no Tomcat / WebMVC / WebFlux server) |
| Mutation Testing | PITest (`info.solidsoft.pitest:1.19.0`, PIT `1.30.2`, `pitest-junit5-plugin:1.2.3`) | >= 60% mutation score gate |
| Coverage & Formatting | JaCoCo `0.8.16`, Spotless `8.12.0` (Google Java Format) | >= 80% line / 70% branch coverage; consistent formatting |
| Security & SBOM | CycloneDX `3.6.1` (`org.cyclonedx.bom`), Trivy `v0.76.2` | Generates `build/reports/sbom/bom.json` SBOM & scans Gradle/lockfile CVEs |

## Commands

```bash
# Build both starter-webclient and starter-webclient-test (compile + fast local check + packaging)
./gradlew :starters:starter-webclient:build :starters:starter-webclient-test:build

# Run full CI quality gate (spotlessCheck, test, archTest, contractTest, integrationTest, jacoco, pitest, cyclonedxBom, trivyScan)
./gradlew :starters:starter-webclient:qualityCheck :starters:starter-webclient-test:qualityCheck

# Run unit tests (ApplicationContextRunner for both WebClient and RestClient auto-configs)
./gradlew :starters:starter-webclient:test :starters:starter-webclient-test:test

# Run integration tests (Testcontainers WireMock HTTP/2 + Protobuf + W3C traceparent + timeouts)
./gradlew :starters:starter-webclient:integrationTest :starters:starter-webclient-test:integrationTest

# Run Pact consumer contract tests
./gradlew :starters:starter-webclient:contractTest

# Run ArchUnit isolation tests (no Tomcat / Servlet / WebFlux server classes)
./gradlew :starters:starter-webclient:archTest :starters:starter-webclient-test:archTest

# Run PITest mutation testing (>= 60% threshold)
./gradlew :starters:starter-webclient:pitest

# Run JaCoCo coverage verification (>= 80% line, >= 70% branch)
./gradlew :starters:starter-webclient:jacocoTestCoverageVerification

# Generate CycloneDX SBOM and run Trivy vulnerability scan
./gradlew :starters:starter-webclient:cyclonedxBom :starters:starter-webclient-test:cyclonedxBom
./gradlew :starters:starter-webclient:trivyScan :starters:starter-webclient-test:trivyScan -Pspringboot.trivy.required=true

# Check and apply Spotless formatting
./gradlew :starters:starter-webclient:spotlessCheck :starters:starter-webclient-test:spotlessCheck
./gradlew :starters:starter-webclient:spotlessApply :starters:starter-webclient-test:spotlessApply
```

## Project Structure

```text
starters/
├── starter-webclient/
│   ├── build.gradle.kts
│   ├── README.md
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/webclient/
│       │   │   ├── WebClientStarterProperties.java
│       │   │   ├── ReactiveWebClientAutoConfiguration.java
│       │   │   ├── BlockingRestClientAutoConfiguration.java
│       │   │   ├── GsswainClientFactoryAutoConfiguration.java
│       │   │   ├── GsswainHttpClientFactory.java
│       │   │   └── DefaultGsswainHttpClientFactory.java
│       │   └── resources/META-INF/
│       │       └── spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       ├── test/                                    # Unit tests (ApplicationContextRunner)
│       │   ├── proto/sample_client.proto            # Test-only Protobuf fixture
│       │   └── java/io/github/gsswain/starters/webclient/
│       │       ├── ReactiveWebClientAutoConfigurationTest.java
│       │       ├── BlockingRestClientAutoConfigurationTest.java
│       │       └── GsswainHttpClientFactoryTest.java
│       ├── integrationTest/                         # WireMock Testcontainers HTTP/2, Protobuf, OTel, timeouts
│       │   └── java/io/github/gsswain/starters/webclient/
│       │       ├── WebClientWireMockIntegrationTest.java
│       │       └── RestClientWireMockIntegrationTest.java
│       ├── contractTest/                            # Pact JVM consumer contract tests
│       │   └── java/io/github/gsswain/starters/webclient/
│       │       └── WebClientPactConsumerTest.java
│       └── archTest/                                # ArchUnit isolation from web server stacks
│           └── java/io/github/gsswain/starters/webclient/
│               └── WebClientStarterArchitectureTest.java
└── starter-webclient-test/
    ├── build.gradle.kts
    ├── README.md
    └── src/
        ├── main/
        │   └── java/io/github/gsswain/starters/webclient/test/
        │       ├── WireMockTestContainer.java
        │       ├── EnableWireMockContainer.java
        │       ├── WireMockContainerExtension.java
        │       └── ProtobufWireMockSupport.java
        └── test/
            ├── proto/test_fixture.proto
            └── java/io/github/gsswain/starters/webclient/test/
                └── ProtobufWireMockSupportTest.java
```

## Code Style

- Follow Google Java Format enforced by Spotless `8.12.0`.
- Use Java 25 immutable `record` classes for `@ConfigurationProperties` (`WebClientStarterProperties`, nested `Http2`, `Timeouts`, `Pool`, `Protobuf`, `Observability`, `ClientOverride`).
- Use Boot 4 modular customizers (`org.springframework.boot.restclient.RestClientCustomizer` and `org.springframework.boot.webclient.WebClientCustomizer`) instead of replacing Spring Boot's prototype `Builder` beans directly, so consumers retain full Boot auto-configuration composability.
- Guard every auto-configuration with `@ConditionalOnClass` and every `@Bean` with `@ConditionalOnMissingBean`.
- Validate timeout values (`> Duration.ZERO`) in the `@ConfigurationProperties` compact constructor or via Jakarta Bean Validation (`@Validated`).

```java
package io.github.gsswain.starters.webclient;

import com.google.protobuf.Message;
import io.micrometer.observation.ObservationRegistry;
import java.net.http.HttpClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;
import org.springframework.web.client.RestClient;

/** Auto-configures blocking RestClient with HTTP/2, Protobuf, timeouts, and OTel tracing. */
@AutoConfiguration
@ConditionalOnClass(RestClient.class)
@EnableConfigurationProperties(WebClientStarterProperties.class)
public class BlockingRestClientAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(name = "gsswainJdkClientHttpRequestFactory")
  JdkClientHttpRequestFactory gsswainJdkClientHttpRequestFactory(
      WebClientStarterProperties properties) {
    HttpClient.Builder httpClientBuilder =
        HttpClient.newBuilder()
            .connectTimeout(properties.timeouts().connect())
            .version(
                properties.http2().enabled()
                    ? HttpClient.Version.HTTP_2
                    : HttpClient.Version.HTTP_1_1);

    var requestFactory = new JdkClientHttpRequestFactory(httpClientBuilder.build());
    requestFactory.setReadTimeout(properties.timeouts().read());
    return requestFactory;
  }

  @Bean
  @ConditionalOnMissingBean(name = "gsswainRestClientCustomizer")
  RestClientCustomizer gsswainRestClientCustomizer(
      WebClientStarterProperties properties,
      JdkClientHttpRequestFactory requestFactory,
      ObjectProvider<ObservationRegistry> observationRegistryProvider) {
    return builder -> {
      builder.requestFactory(requestFactory);
      if (properties.protobuf().enabled() && isProtobufPresent()) {
        builder.messageConverters(
            converters -> converters.addFirst(new ProtobufHttpMessageConverter()));
      }
      if (properties.observability().enabled()) {
        observationRegistryProvider.ifAvailable(builder::observationRegistry);
      }
    };
  }

  private static boolean isProtobufPresent() {
    try {
      Class.forName(Message.class.getName(), false, BlockingRestClientAutoConfiguration.class.getClassLoader());
      return true;
    } catch (ClassNotFoundException ex) {
      return false;
    }
  }
}
```

## Testing Strategy

- **Unit tests (`src/test`, JUnit 6):**
  - Use `ApplicationContextRunner` (non-web), `WebApplicationContextRunner` (Servlet), and `ReactiveWebApplicationContextRunner` (WebFlux) to prove `ReactiveWebClientAutoConfiguration` and `BlockingRestClientAutoConfiguration` work identically across all three application types without conflict.
  - Verify property binding and validation for `gsswain.webclient.*` (timeouts, pool sizing, `http2.enabled`, `http2.h2c-prior-knowledge`, named `clients.<name>` overrides).
  - Verify consumer `@Bean` overrides (`WebClientCustomizer`, `RestClientCustomizer`, `JdkClientHttpRequestFactory`, `ReactorClientHttpConnector`) cleanly replace starter defaults.
- **Integration tests (`src/integrationTest`, Testcontainers 2.0.5 + WireMock container):**
  - Spin up `WireMockTestContainer` via `@EnableWireMockContainer` and test **both** `WebClient` and `RestClient` against real HTTP/2 (cleartext `h2c` and TLS ALPN `h2`) endpoints:
    1. Binary Protobuf request & response (`application/x-protobuf` and `application/protobuf`) verified via `ProtobufWireMockSupport`.
    2. JSON request & response (Jackson 3) still works seamlessly alongside Protobuf.
    3. Outbound requests automatically include a valid W3C `traceparent` header matching the active Micrometer/OTel span (verified via `ProtobufWireMockSupport.verifyW3cTraceparentHeader`).
    4. Simulated slow downstream response (WireMock `withFixedDelay`) triggers configured read/response timeout within expected bounds.
    5. Named clients from `GsswainHttpClientFactory` apply per-client `base-url` and timeout overrides without mutating the shared builder.
- **Contract tests (`src/contractTest`, Pact JVM 4.7.7 `au.com.dius.pact.consumer:junit5`):**
  - Verify Pact consumer contract test execution with both `WebClient` and `RestClient` against Pact's mock provider.
- **Architecture tests (`src/archTest`, ArchUnit 1.5.0 `archunit-junit6`):**
  - Assert zero compile/runtime dependencies on `org.apache.catalina..` (Tomcat), `org.springframework.web.servlet..` (WebMVC server), or `org.springframework.boot.webflux.autoconfigure..` (WebFlux server).
  - Assert all `*AutoConfiguration` classes use `@AutoConfiguration` and are listed in `AutoConfiguration.imports`.
- **Mutation & Coverage gates:**
  - JaCoCo: >= 80% line coverage, >= 70% branch coverage.
  - PITest: >= 60% mutation score on `starter-webclient` production classes.

## Boundaries

- **Always:**
  - Depend on `springboot-starter-core` (runtime) and `springboot-starter-core-test` (test), inheriting all managed versions from `springboot-starters-bom`.
  - Register auto-configurations in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` using Boot 4 `WebClientCustomizer` and `RestClientCustomizer`.
  - Keep `starter-webclient` strictly server-agnostic so it composes cleanly with `starter-web`, `starter-webflux`, or non-web batch/worker applications.
  - Propagate W3C `traceparent` headers automatically when `ObservationRegistry` is present.
  - Enforce explicit non-infinite defaults for connect, read, write, and response timeouts.
  - Run Spotless, unit, integration (WireMock Testcontainer), contract (Pact), ArchUnit, JaCoCo, and PITest checks before completing changes.
- **Ask first:**
  - Making Jetty HTTP Client a mandatory runtime dependency instead of JDK `java.net.http.HttpClient` for `RestClient`.
  - Adding automatic retry, circuit-breaker (Resilience4j), or OAuth2 client-credentials token filters into `starter-webclient`.
  - Changing default timeout values (`3s` connect / `10s` read / `15s` response) or `h2c-prior-knowledge=false` default.
- **Never:**
  - Pull Tomcat (`spring-boot-starter-webmvc`) or WebFlux server (`spring-boot-starter-webflux`) into `starter-webclient` or `starter-webclient-test`.
  - Ship unbounded default timeouts (`Duration.ZERO` / infinite wait) or unbounded `maxInMemorySize` on `WebClient`.
  - Log Authorization headers, bearer tokens, cookies, or raw binary Protobuf request/response bodies.
  - Use Testcontainers 1.x / JUnit 4 rules, legacy Jackson 2 (`com.fasterxml.jackson.*`), or Boot 3 `@MockBean`.

## Success Criteria

1. `./gradlew :starters:starter-webclient:build :starters:starter-webclient-test:build` succeeds on Java 25 + Gradle 9.9.2.
2. In non-web, Servlet (`starter-web`), and Reactive (`starter-webflux`) Spring contexts, both `WebClient.Builder` and `RestClient.Builder` are customized with HTTP/2, Protobuf codecs, timeouts, and Micrometer `ObservationRegistry` without altering `WebApplicationType`.
3. Integration tests against `WireMockTestContainer` prove **both** `WebClient` and `RestClient` exchange binary Protobuf (`application/x-protobuf`) and JSON over HTTP/2 (`h2c` and TLS ALPN `h2`).
4. Integration tests prove W3C `traceparent` header is automatically transmitted to WireMock and matches the active OpenTelemetry trace ID for both `WebClient` and `RestClient`.
5. Integration tests prove slow WireMock responses fail deterministically when exceeding configured `gsswain.webclient.timeouts.read` / `response` durations.
6. `GsswainHttpClientFactory` creates distinct named `WebClient` and `RestClient` instances honoring `gsswain.webclient.clients.<name>.*` overrides.
7. ArchUnit (`archTest`) confirms zero WebMVC/Tomcat/WebFlux-server dependencies; Pact (`contractTest`), JaCoCo (>= 80% line / >= 70% branch), PITest (>= 60%), and Spotless all pass.
8. `springboot-starter-webclient-test` allows a consumer test class to spin up an HTTP/2 WireMock Testcontainer and stub/verify Protobuf + `traceparent` in <= 5 lines via `@EnableWireMockContainer` and `ProtobufWireMockSupport`.

## Out of Scope (Deferred)

- **Resilience4j retries, circuit breakers, and bulkheads** — Deferred to V2 (separate resilience starter or opt-in extension) to avoid surprising retry semantics on non-idempotent POST/Protobuf calls.
- **OAuth2 / GCP Identity Token / IAP automatic outbound authentication** — Deferred to V2 `starter-security`.
- **Declarative `@HttpExchange` interface proxy auto-scanning** — Deferred to V2; consumers can wire Spring's `HttpServiceProxyFactory` directly over `GsswainHttpClientFactory` in V1.
- **mTLS client-certificate bundle rotation (`SslBundles` presets)** — Deferred to V2; Boot 4 native `spring.ssl.bundle.*` remains usable directly.
- **Apache HttpClient 5 / Jetty client mandatory bundling** — Deferred to V2; JDK 25 `HttpClient` is the zero-dependency default for `RestClient`, with optional Jetty override hook.

## Open Questions

1. **Jetty `RestClient` auto-configuration fallback:** Should V1 include an optional `@ConditionalOnClass(org.eclipse.jetty.client.HttpClient.class)` bean for `JettyClientHttpRequestFactory` (for consumers needing `h2c` prior-knowledge with blocking `RestClient`), or rely purely on JDK 25 `java.net.http.HttpClient` + consumer `@Bean` override in V1?
2. **WireMock Testcontainers artifact vs custom `GenericContainer`:** Should `springboot-starter-webclient-test` wrap `GenericContainer<>("wiremock/wiremock:3.13.2")` directly (guaranteed Testcontainers 2.0.5 + JUnit 6 compatibility) rather than depending on `org.wiremock.integrations.testcontainers:wiremock-testcontainers-module:1.0-alpha-15` (still alpha and may target Testcontainers 1.x)? *(Recommended for V1: direct `GenericContainer` wrapper + `org.wiremock:wiremock-jetty12:3.13.2` client API.)*
3. **Reactor Netty `WebClient` `h2c` default:** When `gsswain.webclient.http2.enabled=true` and `h2c-prior-knowledge=false` on cleartext `http://` URLs, Reactor Netty supports `HttpProtocol.H2C` + `HttpProtocol.HTTP11` (upgrade). Confirm whether `h2c-prior-knowledge` should be configurable per-named-client (included in V1 spec above) for internal GCP services that require prior knowledge.
