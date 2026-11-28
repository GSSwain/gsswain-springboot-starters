# `springboot-starter-webflux`

Opinionated reactive Spring WebFlux starter on **Spring Boot 4.1.3** + **Reactor Netty** with HTTP/2 enabled by default, event-loop-safe offloading Protocol Buffers codecs, automatic Reactor/Micrometer/OTel/MDC context propagation, RFC 7807 reactive error handling, and strict isolation from Spring WebMVC / Servlet APIs.

## Coordinates & Usage

Apply the single-version convention plugin and declare the starter with **no version**:

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_<ddMMYYYY>_<buildNumber>"
}

dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-webflux")
    testImplementation("io.github.gsswain.starters:springboot-starter-webflux-test")
}
```

## What's Included

- Transitive `springboot-starter-core`, `spring-boot-starter-webflux`, `spring-boot-starter-validation`, `com.google.protobuf:protobuf-java:4.36.2`, and `io.micrometer:context-propagation`.
- **HTTP/2 on Reactor Netty by default:** `WebFluxDefaultsEnvironmentPostProcessor` registers lowest-precedence defaults `server.http2.enabled=true` (`h2c` + ALPN `h2` with TLS), `spring.webflux.problemdetails.enabled=true`, and `spring.reactor.context-propagation=auto`. `WebFluxNettyHttp2AutoConfiguration` enforces a safe `maxConcurrentStreams` limit (default `256`).
- **Offloading Reactive Protobuf codecs:** `OffloadingProtobufDecoder` and `OffloadingProtobufEncoder` support both `application/x-protobuf` and `application/protobuf`, enforce `maxInMemorySize` (`DataBufferLimitException` even on single-buffer `Mono` streams), immediately release pooled Netty `DataBuffer`s (verified under `-Dio.netty.leakDetection.level=PARANOID`), and offload payloads exceeding `offloadThreshold` (`64KB`) onto `Schedulers.boundedElastic()`.
- **Binary payload logging protection:** `BinarySafeMediaTypes` guards HTTP logging `WebFilter`s from buffering binary Protobuf / octet-stream `DataBuffer`s.
- **Automatic context propagation:** `WebFluxContextPropagationAutoConfiguration` activates `Hooks.enableAutomaticContextPropagation()` so OTel `traceId`/`spanId` and SLF4J MDC fields flow intact across `Mono`/`Flux` and `boundedElastic` hops.
- **RFC 7807 error handling:** `GlobalReactiveExceptionHandler` (for `@RestController`s) and `FunctionalErrorWebExceptionHandler` (`@Order(-2)` for `RouterFunction`/filter errors) produce Jackson 3 `application/problem+json` payloads with `timestamp` and `traceId`.
- **Strict WebMVC isolation:** Verified by ArchUnit (`WebFluxStarterArchitectureTest`) — zero Servlet, WebMVC, Tomcat, or blocking `.block*()` calls.

## Configuration Properties (`gsswain.webflux.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.webflux.http2.enabled` | `true` | Applies default `server.http2.enabled=true` and Reactor Netty HTTP/2 settings. |
| `gsswain.webflux.http2.max-concurrent-streams` | `256` | Maximum concurrent HTTP/2 streams per Netty connection. |
| `gsswain.webflux.protobuf.enabled` | `true` | Registers `OffloadingProtobufDecoder` and `OffloadingProtobufEncoder`. |
| `gsswain.webflux.protobuf.max-in-memory-size` | `2MB` | Hard cap on buffered Protobuf message bytes. |
| `gsswain.webflux.protobuf.offload-threshold` | `64KB` | Payload size threshold above which Protobuf serde offloads to `Schedulers.boundedElastic()`. |
| `gsswain.webflux.context-propagation.enabled` | `true` | Sets `spring.reactor.context-propagation=auto` and calls `Hooks.enableAutomaticContextPropagation()`. |
| `gsswain.webflux.problem-details.enabled` | `true` | Enables reactive RFC 7807 error handlers. |
| `gsswain.webflux.problem-details.include-trace-id` | `true` | Attaches active Micrometer `traceId` to `ProblemDetail` payloads. |
| `gsswain.webflux.problem-details.include-stacktrace` | `false` | Attaches exception class name on 500 errors when explicitly enabled. |
| `gsswain.webflux.logging.skip-binary-payloads` | `true` | Instructs `BinarySafeMediaTypes.shouldSkipBodyLogging` to skip binary payloads. |

## Auto-Configured Beans & Override Hooks

All beans are guarded with `@ConditionalOnWebApplication(type = Type.REACTIVE)` and `@ConditionalOnMissingBean`:

| Auto-Configuration | Bean | Class |
|---|---|---|
| `WebFluxNettyHttp2AutoConfiguration` | `gsswainNettyHttp2WebServerFactoryCustomizer` | `WebServerFactoryCustomizer<NettyReactiveWebServerFactory>` |
| `WebFluxProtobufAutoConfiguration` | `gsswainProtobufCodecCustomizer` | `org.springframework.boot.http.codec.CodecCustomizer` |
| `WebFluxContextPropagationAutoConfiguration` | `gsswainReactorContextPropagationInitializer` | `org.springframework.beans.factory.InitializingBean` |
| `WebFluxProblemDetailAutoConfiguration` | `globalReactiveExceptionHandler` | `io.github.gsswain.starters.webflux.GlobalReactiveExceptionHandler` |
| `WebFluxProblemDetailAutoConfiguration` | `functionalErrorWebExceptionHandler` | `io.github.gsswain.starters.webflux.FunctionalErrorWebExceptionHandler` |

## Verification

```bash
./gradlew :starters:starter-webflux:qualityCheck
```
