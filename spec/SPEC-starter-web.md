# Spec: starter-web — V1

## Objective

Provide an opinionated, production-ready Spring MVC starter (`springboot-starter-web`) and matching test starter (`springboot-starter-web-test`) for blocking HTTP services in the `gsswain-springboot-starters` monorepo.

Consumers apply the single-version convention plugin (`io.github.gsswain.starters.spring-boot-app`) and declare `springboot-starter-web` without a version to automatically receive:
- **Spring Boot 4 modularized Spring MVC** (`spring-boot-starter-webmvc` on Tomcat 11 / Jakarta EE 11) paired with Java 25 Virtual Threads from `springboot-starter-core` (eliminating `synchronized` thread pinning under JEP 491).
- **HTTP/2 enabled by default** (`server.http2.enabled=true`), supporting `h2c` (cleartext HTTP/2) in internal/mesh environments and ALPN `h2` automatically when TLS (`server.ssl.enabled=true`) is configured.
- **Protocol Buffers (`application/x-protobuf` and `application/protobuf`) auto-configured by default** via `ProtobufHttpMessageConverter` while preserving Jackson 3 (`tools.jackson.*`) JSON as the default when no Protobuf `Accept` header is sent.
- **RFC 7807 / RFC 9457 `ProblemDetail` global exception handling** with structured validation error fields and automatic Micrometer/OpenTelemetry `traceId` enrichment, without leaking internal stack traces.
- **Strict isolation from Spring WebFlux** so Servlet-based services never suffer accidental reactive classpath bleed or ambiguous web-application type detection.
- **Zero-boilerplate testing (`springboot-starter-web-test`)** bundling Spring Boot 4's modular `spring-boot-starter-webmvc-test`, `MockMvc`/`MockMvcTester` Protobuf request/assertion helpers, `ProblemDetail` matchers, and Testcontainers 2.x integration support.

### Configuration Properties & Public API Contract

- **Property prefix:** `gsswain.web.*` (`io.github.gsswain.starters.web.WebStarterProperties`)
  - `gsswain.web.http2.enabled` (`boolean`, default `true`) — sets `server.http2.enabled=true` as a low-precedence default property (consumer `application.yml` always overrides).
  - `gsswain.web.protobuf.enabled` (`boolean`, default `true`) — registers `ProtobufHttpMessageConverter`.
  - `gsswain.web.protobuf.supported-media-types` (`List<String>`, default `["application/x-protobuf", "application/protobuf"]`).
  - `gsswain.web.problem-details.enabled` (`boolean`, default `true`) — enables `spring.mvc.problemdetails.enabled=true` and global `ProblemDetail` advice.
  - `gsswain.web.problem-details.include-trace-id` (`boolean`, default `true`) — enriches `ProblemDetail` with a `traceId` property from Micrometer `Tracer`.
  - `gsswain.web.problem-details.include-stacktrace` (`boolean`, default `false`) — must remain `false` by default in all environments.
- **Auto-configuration classes** (registered in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`):
  - `io.github.gsswain.starters.web.WebProtobufAutoConfiguration`
  - `io.github.gsswain.starters.web.WebProblemDetailAutoConfiguration`
- **Environment defaults post-processor** (`META-INF/spring.factories`):
  - `io.github.gsswain.starters.web.WebDefaultsEnvironmentPostProcessor` (sets low-precedence defaults for `server.http2.enabled=true` and `spring.mvc.problemdetails.enabled=true`).
- **Public test starter helpers** (`io.github.gsswain.starters.web.test.*`):
  - `ProtobufMockMvcSupport` (`protobufBody(Message)`, `acceptProtobuf()`, `protobufContent(Class<T>, Consumer<T>)`, `protobufEquals(Message)`)
  - `ProblemDetailResultMatchers` (`isProblemDetail(HttpStatus)`, `hasTraceId()`, `hasFieldError(String)`)
  - `@WebIntegrationTest` (meta-annotation combining `@SpringBootTest(webEnvironment = RANDOM_PORT)` and starter-core Testcontainers lifecycle support)

## Tech Stack

| Component | Version / Coordinate | Purpose |
|---|---|---|
| Language | Java 25 LTS (Gradle toolchain; JEP 491 Virtual Threads) | Runtime & compilation target |
| Build Tool | Gradle 9.9.2 (Kotlin DSL) | Multi-module build & publishing |
| Framework | Spring Boot 4.1.3 (`spring-boot-starter-webmvc`, `spring-boot-starter-validation`) | Modular Boot 4 Spring MVC + Tomcat 11 + Jakarta EE 11 |
| Core Starter | `io.github.gsswain.starters:springboot-starter-core` | Structured JSON logging, OTel/Micrometer tracing, Actuator, Virtual Threads |
| JSON Serialization | Jackson 3 (`tools.jackson.*`, managed by Boot 4 BOM) | Default JSON & `application/problem+json` serialization |
| Protobuf | `com.google.protobuf:protobuf-java:4.36.2` (aligned with GCP BOM) | Binary Protobuf message support (`ProtobufHttpMessageConverter`) |
| Protobuf Build Plugin (tests) | `com.google.protobuf` Gradle plugin `0.10.1` | Compiles test-only `.proto` fixtures |
| Metadata Processor | `org.springframework.boot:spring-boot-configuration-processor` | Generates `spring-configuration-metadata.json` for `gsswain.web.*` |
| Test Starter Base | `io.github.gsswain.starters:springboot-starter-core-test`, `spring-boot-starter-webmvc-test` | JUnit 6, `@WebMvcTest` (`org.springframework.boot.webmvc.test.autoconfigure`), `MockMvc` / `MockMvcTester`, `@MockitoBean` |
| Integration & Containers | Testcontainers `2.0.5` (`testcontainers-junit-jupiter`) | Base Testcontainers lifecycle support |
| Contract Testing | Pact JVM `4.7.7` (`au.com.dius.pact.provider:spring7`) | Boot 4 / Spring 7 provider verification |
| Architecture Testing | ArchUnit `1.5.0` (`com.tngtech.archunit:archunit-junit6`) | Enforces Servlet/WebFlux isolation & auto-config rules |
| Mutation Testing | PITest (`info.solidsoft.pitest:1.19.0`, PIT `1.30.2`, `pitest-junit5-plugin:1.2.3`) | >= 60% mutation score gate |
| Coverage & Formatting | JaCoCo `0.8.16`, Spotless `8.12.0` (Google Java Format) | >= 80% line / 70% branch coverage; consistent formatting |
| Security & SBOM | CycloneDX `3.6.1` (`org.cyclonedx.bom`), Trivy `v0.76.2` | Generates `build/reports/sbom/bom.json` SBOM & scans Gradle/lockfile CVEs |

## Commands

```bash
# Build both starter-web and starter-web-test (compile + fast local check + packaging)
./gradlew :starters:starter-web:build :starters:starter-web-test:build

# Run full CI quality gate (spotlessCheck, test, archTest, contractTest, integrationTest, jacoco, pitest, cyclonedxBom, trivyScan)
./gradlew :starters:starter-web:qualityCheck :starters:starter-web-test:qualityCheck

# Run unit tests (ApplicationContextRunner + MockMvc slice tests)
./gradlew :starters:starter-web:test :starters:starter-web-test:test

# Run integration tests (real Tomcat HTTP/2 h2c + TLS ALPN + Protobuf round-trip)
./gradlew :starters:starter-web:integrationTest :starters:starter-web-test:integrationTest

# Run ArchUnit isolation & auto-configuration rules
./gradlew :starters:starter-web:archTest :starters:starter-web-test:archTest

# Run Pact provider verification tests
./gradlew :starters:starter-web:contractTest

# Run PITest mutation testing (>= 60% threshold)
./gradlew :starters:starter-web:pitest

# Run JaCoCo coverage verification (>= 80% line, >= 70% branch)
./gradlew :starters:starter-web:jacocoTestCoverageVerification

# Generate CycloneDX SBOM and run Trivy vulnerability scan
./gradlew :starters:starter-web:cyclonedxBom :starters:starter-web-test:cyclonedxBom
./gradlew :starters:starter-web:trivyScan :starters:starter-web-test:trivyScan -Pspringboot.trivy.required=true

# Check and apply Spotless formatting (Google Java Format)
./gradlew :starters:starter-web:spotlessCheck :starters:starter-web-test:spotlessCheck
./gradlew :starters:starter-web:spotlessApply :starters:starter-web-test:spotlessApply
```

## Project Structure

```text
starters/
├── starter-web/
│   ├── build.gradle.kts
│   ├── README.md
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/web/
│       │   │   ├── WebDefaultsEnvironmentPostProcessor.java
│       │   │   ├── WebStarterProperties.java
│       │   │   ├── WebProtobufAutoConfiguration.java
│       │   │   ├── WebProblemDetailAutoConfiguration.java
│       │   │   └── GlobalWebExceptionHandler.java
│       │   └── resources/META-INF/
│       │       ├── spring.factories
│       │       └── spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       ├── test/                                    # Unit tests (WebApplicationContextRunner)
│       │   ├── proto/sample_message.proto           # Test-only Protobuf fixture
│       │   └── java/io/github/gsswain/starters/web/
│       │       ├── WebProtobufAutoConfigurationTest.java
│       │       ├── WebProblemDetailAutoConfigurationTest.java
│       │       └── WebDefaultsEnvironmentPostProcessorTest.java
│       ├── integrationTest/                         # Real Tomcat HTTP/2 (h2c + TLS) & Protobuf E2E
│       │   └── java/io/github/gsswain/starters/web/
│       │       └── WebHttp2AndProtobufIntegrationTest.java
│       ├── archTest/                                # ArchUnit isolation & Boot 4 conventions
│       │   └── java/io/github/gsswain/starters/web/
│       │       └── WebStarterArchitectureTest.java
│       └── contractTest/                            # Pact Spring 7 provider verification tests
│           └── java/io/github/gsswain/starters/web/
└── starter-web-test/
    ├── build.gradle.kts
    ├── README.md
    └── src/
        ├── main/
        │   └── java/io/github/gsswain/starters/web/test/
        │       ├── ProtobufMockMvcSupport.java
        │       ├── ProblemDetailResultMatchers.java
        │       └── WebIntegrationTest.java
        └── test/
            ├── proto/test_fixture.proto
            └── java/io/github/gsswain/starters/web/test/
                ├── ProtobufMockMvcSupportTest.java
                └── ProblemDetailResultMatchersTest.java
```

## Code Style

- Follow Google Java Format enforced by Spotless `8.12.0`.
- Use Java 25 immutable `record` classes for `@ConfigurationProperties` with compact constructor defaults.
- Annotate all auto-configurations with `@AutoConfiguration`, explicit `@ConditionalOnWebApplication(type = Type.SERVLET)`, `@ConditionalOnClass`, and `@ConditionalOnMissingBean` on every exposed `@Bean` so consumers can cleanly override any default.
- Never import legacy `com.fasterxml.jackson.*` (use Jackson 3 `tools.jackson.*`) or Boot 3 `@MockBean` (use `@MockitoBean`).
- All public classes and methods in `starter-web` and `starter-web-test` must include concise Javadoc explaining consumer override hooks.

```java
package io.github.gsswain.starters.web;

import com.google.protobuf.Message;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Auto-configures binary Protocol Buffers support for Spring MVC applications. */
@AutoConfiguration
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnClass({Message.class, ProtobufHttpMessageConverter.class})
@EnableConfigurationProperties(WebStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.web.protobuf",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebProtobufAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  ProtobufHttpMessageConverter protobufHttpMessageConverter(WebStarterProperties properties) {
    var converter = new ProtobufHttpMessageConverter();
    List<MediaType> mediaTypes =
        properties.protobuf().supportedMediaTypes().stream().map(MediaType::parseMediaType).toList();
    converter.setSupportedMediaTypes(mediaTypes);
    return converter;
  }

  @Bean
  @ConditionalOnMissingBean(name = "gsswainWebContentNegotiationConfigurer")
  WebMvcConfigurer gsswainWebContentNegotiationConfigurer() {
    return new WebMvcConfigurer() {
      @Override
      public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
        configurer.defaultContentType(MediaType.APPLICATION_JSON);
      }
    };
  }
}
```

## Testing Strategy

- **Unit tests (`src/test`, JUnit 6):**
  - Use `WebApplicationContextRunner` (`org.springframework.boot.test.context.runner.WebApplicationContextRunner`) to test every auto-configuration condition: default bean registration, property opt-out (`gsswain.web.protobuf.enabled=false`, `gsswain.web.problem-details.enabled=false`), consumer `@Bean` override (`@ConditionalOnMissingBean`), and non-activation in a `ReactiveWebApplicationContextRunner`.
  - Test `GlobalWebExceptionHandler` via `@WebMvcTest` (`org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest`) and `MockMvc`/`MockMvcTester` covering `400` validation errors, `404`/`405`, `ResponseStatusException`, and `500` generic exceptions (asserting `application/problem+json`, `traceId` presence, and absence of stack traces).
  - Test `WebDefaultsEnvironmentPostProcessor` precedence: verifies `server.http2.enabled=true` when unset and confirms explicit consumer `server.http2.enabled=false` wins.
- **Integration tests (`src/integrationTest`):**
  - Boot a real Tomcat 11 embedded server on a random port and call it via JDK 25 `java.net.http.HttpClient` (`Version.HTTP_2`) to assert:
    1. Negotiated protocol is `HTTP_2` over `h2c` (plaintext) and over ALPN `h2` (self-signed test keystore TLS).
    2. Binary Protobuf round-trip with `Content-Type: application/x-protobuf` and `Accept: application/x-protobuf` (and `application/protobuf`) succeeds without Jackson corruption.
    3. Default request without `Accept` header returns `application/json` (Jackson 3) rather than binary Protobuf.
- **Architecture tests (`src/archTest`, ArchUnit 1.5.0 `archunit-junit6`):**
  - Assert zero references to `org.springframework.web.reactive..`, `reactor.netty..`, or `com.fasterxml.jackson..`.
  - Assert every `*AutoConfiguration` class is annotated with `@AutoConfiguration` and listed in `AutoConfiguration.imports`.
- **Mutation & Coverage gates:**
  - JaCoCo: >= 80% line coverage, >= 70% branch coverage on `starter-web` and `starter-web-test`.
  - PITest: >= 60% mutation score on `starter-web` production classes.

## Boundaries

- **Always:**
  - Depend on `springboot-starter-core` (runtime) and `springboot-starter-core-test` (test) and inherit all managed versions from `springboot-starters-bom`.
  - Register auto-configurations exclusively in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` and guard every bean with `@ConditionalOnMissingBean` and `@ConditionalOnWebApplication(type = Type.SERVLET)`.
  - Keep `server.http2.enabled=true` and `spring.mvc.problemdetails.enabled=true` at lowest `PropertySource` precedence so application configs can override them.
  - Validate that JSON remains the default media type when `Accept` is omitted or `*/*`.
  - Run Spotless, unit tests, integration tests, ArchUnit, JaCoCo, and PITest before completing changes.
- **Ask first:**
  - Adding any new transitive runtime dependency to `springboot-starter-web` (e.g., CORS/security/compression libraries or alternative servlet containers like Jetty/Undertow).
  - Changing the `gsswain.web.*` property schema or default values in a backward-incompatible way.
  - Adding Protobuf-encoded error response payloads (`google.rpc.Status`) alongside RFC 7807 JSON.
- **Never:**
  - Pull `spring-boot-starter-webflux`, `spring-webflux`, or Reactor Netty server dependencies into `starter-web` or `starter-web-test`.
  - Use legacy Jackson 2 (`com.fasterxml.jackson.*`), Boot 3 `@MockBean`/`@SpyBean`, or JUnit 4 APIs.
  - Include exception stack traces or internal exception class names in default RFC 7807 `ProblemDetail` responses.
  - Register a servlet filter that buffers or logs raw binary `application/x-protobuf` bodies.

## Success Criteria

1. `./gradlew :starters:starter-web:build :starters:starter-web-test:build` succeeds on Java 25 + Gradle 9.9.2 with zero warnings or version conflicts.
2. In a `WebApplicationContextRunner` with no custom properties, `ProtobufHttpMessageConverter` and `GlobalWebExceptionHandler` are auto-configured; in a `ReactiveWebApplicationContextRunner`, neither auto-configuration activates.
3. Integration test proves a real Tomcat 11 server negotiates `HTTP_2` both over cleartext (`h2c`) by default and over TLS (ALPN `h2`) when SSL is configured.
4. Integration test proves a controller accepting/returning a `com.google.protobuf.Message` succeeds with both `application/x-protobuf` and `application/protobuf`, while a request with no `Accept` header returns `application/json`.
5. Triggering validation (`400`) and unhandled (`500`) errors returns `application/problem+json` conforming to RFC 7807 with `type`, `title`, `status`, `detail`, `instance`, `timestamp`, and `traceId`, and omits stack traces.
6. Setting `gsswain.web.protobuf.enabled=false` or `gsswain.web.problem-details.enabled=false` or `server.http2.enabled=false` cleanly disables the respective behavior without breaking startup.
7. ArchUnit (`archTest`) confirms zero WebFlux/Reactor Netty classes on `starter-web` compile/runtime classpaths; JaCoCo passes (>= 80% line / >= 70% branch); PITest passes (>= 60% mutation score); Spotless passes.
8. `springboot-starter-web-test` enables a consumer `@WebMvcTest` to send and assert Protobuf messages in <= 3 lines using `ProtobufMockMvcSupport`.

## Out of Scope (Deferred)

- **gRPC server integration** — Deferred to V2; V1 focuses on HTTP/2 + Protobuf over REST (`application/x-protobuf`).
- **Protobuf-encoded error envelopes (`google.rpc.Status`)** — Deferred to V2; V1 standardizes on RFC 7807 `application/problem+json`.
- **Undertow / Jetty Servlet container swaps** — Deferred to V2; V1 standardizes on Boot 4's default Tomcat 11 + Java 25 Virtual Threads.
- **Spring Security / OAuth2 / JWT resource server defaults** — Deferred to a dedicated V2 `starter-security` module so web transport remains auth-agnostic.
- **OpenAPI / Swagger UI (`springdoc`) auto-configuration** — Deferred to V2 to keep runtime starter footprint lean.
- **Response compression & CORS presets** — Deferred to V2 once consumer gateway/ingress patterns stabilize.

## Open Questions

1. **Protobuf JSON transcoding (`ProtobufJsonFormatHttpMessageConverter`):** Should V1 strictly use binary `ProtobufHttpMessageConverter` (avoiding `protobuf-java-util` / Gson transitive pull-in) and leave JSON to Jackson 3, or should we optionally support `ProtobufJsonFormatHttpMessageConverter` when `protobuf-java-util` is on the classpath? *(Recommended for V1: binary-only `ProtobufHttpMessageConverter` to avoid pulling Gson into a Jackson 3 stack.)*
2. **`ProblemDetail` `type` URI base:** Should `GlobalWebExceptionHandler` default `type` to `about:blank` (RFC 9457 default) or a configurable base URN/URL (e.g., `gsswain.web.problem-details.type-base-uri`)?
3. **Tomcat `h2c` with upstream proxies (GCP Cloud Run / GKE Ingress):** Confirm whether `server.forward-headers-strategy=framework` should also be enabled by default in `WebDefaultsEnvironmentPostProcessor` for GCP load balancers, or kept opt-in.
