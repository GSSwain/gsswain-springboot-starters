# `springboot-starter-web`

Opinionated Spring MVC starter on **Spring Boot 4.1.3** (Tomcat 11 / Jakarta EE 11) + **Java 25 LTS** Virtual Threads with HTTP/2 enabled by default, binary Protocol Buffers support (`application/x-protobuf` and `application/protobuf`), RFC 7807 `ProblemDetail` global exception handling, and strict isolation from Spring WebFlux.

## Coordinates & Usage

Apply the single-version convention plugin and declare the starter with **no version**:

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_<ddMMYYYY>_<buildNumber>"
}

dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-web")
    testImplementation("io.github.gsswain.starters:springboot-starter-web-test")
}
```

## What's Included

- Transitive `springboot-starter-core` (GCP Cloud Logging JSON, OpenTelemetry/Micrometer W3C tracing, Actuator health/liveness/readiness/Prometheus probes, Java 25 Virtual Threads).
- `spring-boot-starter-webmvc`, `spring-boot-starter-validation`, and `com.google.protobuf:protobuf-java:4.36.2`.
- **HTTP/2 by default:** `WebDefaultsEnvironmentPostProcessor` registers lowest-precedence defaults `server.http2.enabled=true` (`h2c` cleartext upgrade + automatic ALPN `h2` when TLS is configured) and `spring.mvc.problemdetails.enabled=true`.
- **Binary Protobuf + Jackson 3 JSON coexistence:** `BinaryProtobufHttpMessageConverter` handles both `application/x-protobuf` and `application/protobuf`, while `gsswainWebContentNegotiationConfigurer` keeps `application/json` (Jackson 3 `tools.jackson.*`) as the default when no `Accept` header is sent.
- **RFC 7807 global error handling:** `GlobalWebExceptionHandler` converts validation errors (`MethodArgumentNotValidException`, `ConstraintViolationException`), `ResponseStatusException`, and unhandled exceptions into `application/problem+json` enriched with `timestamp` and Micrometer `traceId` without leaking stack traces.
- **Strict WebFlux isolation:** Verified by ArchUnit (`WebStarterArchitectureTest`) — zero WebFlux or Reactor Netty dependencies.

## Configuration Properties (`gsswain.web.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.web.http2.enabled` | `true` | Applies default `server.http2.enabled=true` (overridable via `server.http2.enabled=false`). |
| `gsswain.web.protobuf.enabled` | `true` | Auto-configures `BinaryProtobufHttpMessageConverter` and JSON default negotiation. |
| `gsswain.web.protobuf.supported-media-types` | `application/x-protobuf, application/protobuf` | Binary Protobuf media types supported by the converter. |
| `gsswain.web.problem-details.enabled` | `true` | Enables `spring.mvc.problemdetails.enabled=true` and `GlobalWebExceptionHandler`. |
| `gsswain.web.problem-details.include-trace-id` | `true` | Attaches active Micrometer `traceId` to RFC 7807 `ProblemDetail` payloads. |
| `gsswain.web.problem-details.include-stacktrace` | `false` | Attaches exception class name on 500 errors when explicitly enabled (keep `false` in production). |

## Auto-Configured Beans & Override Hooks

All beans are guarded with `@ConditionalOnWebApplication(type = Type.SERVLET)` and `@ConditionalOnMissingBean`:

| Auto-Configuration | Bean | Class |
|---|---|---|
| `WebProtobufAutoConfiguration` | `protobufHttpMessageConverter` | `io.github.gsswain.starters.web.BinaryProtobufHttpMessageConverter` |
| `WebProtobufAutoConfiguration` | `gsswainWebContentNegotiationConfigurer` | `org.springframework.web.servlet.config.annotation.WebMvcConfigurer` |
| `WebProblemDetailAutoConfiguration` | `globalWebExceptionHandler` | `io.github.gsswain.starters.web.GlobalWebExceptionHandler` |

## Verification

```bash
./gradlew :starters:starter-web:qualityCheck
```
