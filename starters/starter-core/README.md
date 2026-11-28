# `springboot-starter-core` (`starters/starter-core`)

Universal, stack-agnostic runtime foundation depended on by every other `springboot-starter-*` module and auto-added by `io.github.gsswain.starters.spring-boot-app`.

## 1. Coordinates

```kotlin
dependencies {
    // Auto-added by id("io.github.gsswain.starters.spring-boot-app"); declare explicitly only if opting out
    implementation("io.github.gsswain.starters:springboot-starter-core")
    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
}
```

## 2. Auto-Configured Defaults

- **Java 25 Virtual Threads:** `GsswainCoreEnvironmentPostProcessor` sets low-precedence `spring.threads.virtual.enabled=true` (always overridable in `application.yml`).
- **GCP Cloud Logging Structured JSON:** Uses `logstash-logback-encoder:9.0` on Jackson 3 (`tools.jackson.core.JsonGenerator`) with `GcpCloudLoggingJsonProvider` and `GcpSeverityMapper` emitting `severity`, `logging.googleapis.com/trace`, `logging.googleapis.com/spanId`, and `logging.googleapis.com/trace_sampled` (`logback-gcp-json.xml`, or `logback-console.xml` for local development).
- **OpenTelemetry & Micrometer Tracing:** Bundles `spring-boot-starter-opentelemetry`, `micrometer-tracing-bridge-otel`, and `opentelemetry-exporter-otlp` with W3C `traceparent`/`tracestate` propagation and automatic MDC correlation.
- **Actuator & Prometheus:** Bundles `spring-boot-starter-actuator` and `micrometer-registry-prometheus`, exposing `health` (with Kubernetes liveness/readiness probes), `info`, and `prometheus`, plus `CommonMetricsTagsCustomizer` adding `application` and `environment` tags.
- **Stack-Agnostic:** Contains zero WebMVC, WebFlux, Servlet, or GCP client SDK dependencies.

## 3. Configuration Properties (`gsswain.core.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.core.enabled` | `true` | Enables or disables `GsswainCoreAutoConfiguration`. |
| `gsswain.core.environment` | `local` | Environment tag attached to Micrometer metrics via `CommonMetricsTagsCustomizer`. |
| `gsswain.core.logging.format` | `JSON` | Output format (`JSON` for GCP Cloud Logging JSON, `CONSOLE` for local dev). |
| `gsswain.core.logging.gcp-project-id` | *(none)* | When set, formats `logging.googleapis.com/trace` as `projects/<projectId>/traces/<traceId>`. |
| `gsswain.core.tracing.enabled` | `true` | Enables OpenTelemetry / Micrometer tracing defaults. |
| `gsswain.core.tracing.sampling-probability` | `1.0` | Trace sampling probability (`0.0` to `1.0`). |

## 4. Usage Example

```yaml
# src/main/resources/application.yml
spring:
  application:
    name: order-service

gsswain:
  core:
    environment: prod
    logging:
      format: JSON
      gcp-project-id: my-gcp-project
    tracing:
      sampling-probability: 0.25
```

## 5. Test Starter & Testcontainers Behavior

Pair with [`springboot-starter-core-test`](../starter-core-test/README.md) for structured GCP JSON log capture (`LogCaptureExtension`), in-memory OpenTelemetry span verification (`TracingTestSupport`), shared Testcontainers `2.0.5` defaults (`TestcontainersDefaults`), and baseline ArchUnit `1.5.0` rules (`CoreArchRules`).
