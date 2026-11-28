# Architecture Guide

This document describes the modular architecture of `gsswain-springboot-starters`, how the single-version consumer contract works, and the runtime defaults engineered for Spring Boot `4.1.3` on Google Cloud Platform.

## 1. Monorepo Architecture & Build Order

The repository is organized as a Gradle `9.9.2` Kotlin DSL multi-project build with an included build (`convention-plugins`):

```text
gsswain-springboot-starters
├── gradle/libs.versions.toml      # Single source of truth for all upstream & plugin versions
├── platform/
│   ├── bom/                       # gsswain-starters-bom (java-platform)
│   └── catalog/                   # gsswain-starters-catalog (version-catalog)
├── convention-plugins/            # Included build: quality, java-library, spring-boot-app plugins
├── starters/                      # 8 runtime starters + 8 companion *-test starters
└── samples/                       # sample-mvc-app (WebMVC) & sample-webflux-app (WebFlux)
```

### Dependency Layers

1. **Platform Layer (`platform/bom`, `platform/catalog`):** Imports upstream BOMs in strict precedence order:
   1. `org.springframework.boot:spring-boot-dependencies:4.1.3`
   2. `org.springframework.cloud:spring-cloud-dependencies:2025.1.2`
   3. `com.google.cloud:spring-cloud-gcp-dependencies:8.3.1`
   4. `org.testcontainers:testcontainers-bom:2.0.5`
   Plus explicit constraints for all 16 internal starters and curated non-BOM libraries (`logstash-logback-encoder:9.0`, `protobuf-java:4.36.2`, `pact` `4.7.7`, `archunit-junit6:1.5.0`, `wiremock-jetty12:3.13.2`, `datasource-micrometer[:spring-boot]:2.3.0`).
2. **Convention Layer (`convention-plugins`):** Embeds the release version into `META-INF/gsswain-starters-version.properties` during build. When a consumer applies `id("io.github.gsswain.starters.spring-boot-app") version "<VER>"`, the plugin reads its own embedded version and automatically applies `platform("io.github.gsswain.starters:gsswain-starters-bom:<VER>")` across `implementation`, `compileOnly`, `annotationProcessor`, `testImplementation`, `integrationTestImplementation`, `contractTestImplementation`, and `archTestImplementation`. It also automatically adds `gsswain-starter-core` (`gsswainApp.autoAddCore = true`).
3. **Core Layer (`starter-core` + `starter-core-test`):** Stack-agnostic runtime foundation depended on by every domain starter. Contains zero WebMVC, WebFlux, Servlet, or GCP client SDK dependencies.
4. **Domain Starters & Companion `*-test` Starters:** Every runtime starter ships with a matching `*-test` starter providing zero-boilerplate Testcontainers `2.0.5` auto-configuration (`@ServiceConnection` or `DynamicPropertyRegistrar`), slice test assertions, and container lifecycle helpers.

## 2. Spring Boot 4 Modular Auto-Configuration

Spring Boot 4 dissolved monolithic auto-configuration and separated WebMVC (`spring-boot-starter-webmvc`), OpenTelemetry (`spring-boot-starter-opentelemetry`), and modular test starters (`spring-boot-starter-webmvc-test`, `spring-boot-starter-webflux-test`):

- Every starter registers auto-configuration classes via `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
- Low-precedence sensible defaults (Virtual Threads, Actuator probes, HTTP/2, HikariCP/Flyway, Redis timeouts) are contributed via `EnvironmentPostProcessor` implementations registered in `META-INF/spring.factories` and appended via `addLast(...)` so consumer `application.yml` and environment variables **always win**.
- All starter beans use `@ConditionalOnMissingBean` and `@ConditionalOnProperty(prefix = "gsswain.<module>", name = "enabled", havingValue = "true", matchIfMissing = true)` so consumers can override or disable any piece cleanly.
- All JSON serialization uses **Jackson 3** (`tools.jackson.*`) and Logstash Logback Encoder `9.0`.

## 3. Strict WebMVC vs WebFlux Isolation

Blocking and reactive server stacks are strictly isolated:

- **`gsswain-starter-web`** targets Tomcat 11 + Spring WebMVC + Java 25 Virtual Threads (`spring.threads.virtual.enabled=true`). ArchUnit enforces zero WebFlux server auto-configuration (`spring-boot-starter-webflux`) on the classpath.
- **`gsswain-starter-webflux`** targets Reactor Netty + Spring WebFlux. ArchUnit enforces zero `jakarta.servlet`, Tomcat, or WebMVC classes on the classpath.
- **`gsswain-starter-webclient`** is server-agnostic and conditionally configures reactive `WebClient` (Reactor Netty HTTP/2) and/or blocking `RestClient` (JDK 25 `HttpClient` HTTP/2) depending on which client APIs are present.

## 4. HTTP/2 & Dual JSON / Protobuf Design

- Both web starters enable HTTP/2 (`server.http2.enabled=true`) by default (`h2c` in cleartext dev/mesh environments, ALPN `h2` when TLS is configured).
- **WebMVC** auto-configures `BinaryProtobufHttpMessageConverter` for both `application/x-protobuf` and `application/protobuf` while preserving Jackson 3 JSON as the default when no Protobuf media type is negotiated.
- **WebFlux** auto-configures reactive Protobuf codecs (`OffloadingProtobufDecoder` / `OffloadingProtobufEncoder`) that offload payloads exceeding `64KB` off Reactor Netty event loops onto `Schedulers.boundedElastic()` with strict `DataBuffer` release discipline, and exposes `BinarySafeMediaTypes` to prevent body-logging filters from buffering binary Protobuf streams.
- `io.github.gsswain.starters.spring-boot-app` automatically configures `com.google.protobuf:protoc:4.36.2` whenever `com.google.protobuf` is applied and automatically excludes generated Protobuf classes from Spotless, JaCoCo, and PITest.

## 5. Observability & GCP Cloud Logging

- **`gsswain-starter-core`** bundles `spring-boot-starter-opentelemetry`, `micrometer-tracing-bridge-otel`, `opentelemetry-exporter-otlp`, `spring-boot-starter-actuator`, and `micrometer-registry-prometheus`.
- W3C `traceparent` / `tracestate` context propagation is enabled by default across inbound HTTP, outbound `WebClient`/`RestClient`, Reactor pipelines (`spring.reactor.context-propagation=auto`), JDBC (`datasource-micrometer`), Redis/Lettuce, Spanner, and GCP Pub/Sub message attributes.
- Structured JSON logs emit Google Cloud Logging fields (`severity`, `logging.googleapis.com/trace`, `logging.googleapis.com/spanId`, `logging.googleapis.com/trace_sampled`) so Cloud Logging automatically correlates log entries with Cloud Trace spans.
- Kubernetes probes (`/actuator/health/liveness`, `/actuator/health/readiness`) and Prometheus metrics (`/actuator/prometheus`) are exposed by default while sensitive actuator endpoints remain closed.
