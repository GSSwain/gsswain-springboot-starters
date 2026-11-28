# `springboot-starter-spanner`

Opinionated Google Cloud Spanner starter on **Spring Boot 4.1.3** + **Spring Cloud GCP 8.3.1** providing tuned session pool and RPC timeout defaults, OpenTelemetry/Micrometer query & transaction observability (PII-safe by default), `DatabaseClient` auto-wiring, and a bounded Actuator `HealthIndicator` (`SELECT 1`).

## Coordinates & Usage

Apply the single-version convention plugin and declare the starter with **no version**:

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_<ddMMYYYY>_<buildNumber>"
}

dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-spanner")
    testImplementation("io.github.gsswain.starters:springboot-starter-spanner-test")
}
```

## What's Included

- Transitive `springboot-starter-core` and `com.google.cloud:spring-cloud-gcp-starter-data-spanner` (Spring Cloud GCP `8.3.1`).
- **Tuned session pool & RPC timeouts (`SpannerOptionsAutoConfiguration` / `SpannerOptionsConfiguration`):** Registers `SessionPoolOptions` (`min=10`, `max=100`, `maxIdle=10`, `keepAlive=30m`, `acquireTimeout=10s`) and fail-fast validation (`minSessions <= maxSessions`, strictly positive timeouts), plus `Gson` bean compatibility for Spring Boot 4's modularized auto-configuration.
- **OpenTelemetry & Micrometer observability:** `SpannerOpenTelemetryCustomizer` wires `starter-core`'s `OpenTelemetry` SDK into `SpannerOptions.Builder`; `SpannerObservationHelper` wraps queries (`spanner.query`) and transactions (`spanner.transaction`) with `db.system=spanner` and `db.operation` tags while omitting raw SQL statements unless `record-statement=true`.
- **`DatabaseClient` & Actuator Health (`SpannerStarterAutoConfiguration`):** Auto-exposes `DatabaseClient` from Spring Cloud GCP's `Spanner` + `DatabaseIdProvider` (or `DatabaseId`) and registers `SpannerHealthIndicator` (`org.springframework.boot.health.contributor.HealthIndicator`) running a timeout-bounded `SELECT 1` probe.

## Configuration Properties (`gsswain.spanner.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.spanner.enabled` | `true` | Master toggle for starter auto-configuration. |
| `gsswain.spanner.session-pool.min-sessions` | `10` | Warm minimum sessions (`0 <= min <= max`). |
| `gsswain.spanner.session-pool.max-sessions` | `100` | Maximum concurrent sessions (`> 0`). |
| `gsswain.spanner.session-pool.max-idle-sessions` | `10` | Idle sessions retained for traffic bursts. |
| `gsswain.spanner.session-pool.keep-alive-interval` | `30m` | Idle session keep-alive interval. |
| `gsswain.spanner.session-pool.acquire-session-timeout` | `10s` | Max wait to acquire a session. |
| `gsswain.spanner.session-pool.fail-if-pool-exhausted` | `false` | Fails immediately when exhausted instead of blocking. |
| `gsswain.spanner.timeouts.execute-sql-timeout` | `10s` | RPC timeout for SQL execution. |
| `gsswain.spanner.timeouts.commit-timeout` | `15s` | RPC timeout for transaction commits. |
| `gsswain.spanner.timeouts.read-timeout` | `10s` | RPC timeout for read RPCs. |
| `gsswain.spanner.observability.tracing-enabled` | `true` | Enables Spanner OpenTelemetry traces. |
| `gsswain.spanner.observability.metrics-enabled` | `true` | Enables Spanner OpenTelemetry metrics. |
| `gsswain.spanner.observability.record-statement` | `false` | Records `db.statement` tag in observations (keep `false` to protect PII). |
| `gsswain.spanner.health.enabled` | `true` | Enables `SpannerHealthIndicator`. |
| `gsswain.spanner.health.timeout` | `3s` | Max duration for the health probe query. |
| `gsswain.spanner.health.query` | `SELECT 1` | Validation query executed by `SpannerHealthIndicator`. |

## Auto-Configured Beans & Override Hooks

| Auto-Configuration | Bean | Class |
|---|---|---|
| `SpannerOptionsAutoConfiguration` | `spannerOpenTelemetryCustomizer` | `io.github.gsswain.starters.spanner.observability.SpannerOpenTelemetryCustomizer` |
| `SpannerOptionsAutoConfiguration` | `spannerOptionsConfiguration` | `io.github.gsswain.starters.spanner.SpannerOptionsConfiguration` |
| `SpannerOptionsAutoConfiguration` | `spannerSessionPoolOptions` | `com.google.cloud.spanner.SessionPoolOptions` |
| `SpannerOptionsAutoConfiguration` | `spannerGson` | `com.google.gson.Gson` |
| `SpannerStarterAutoConfiguration` | `spannerDatabaseClient` | `com.google.cloud.spanner.DatabaseClient` |
| `SpannerStarterAutoConfiguration` | `spannerObservationHelper` | `io.github.gsswain.starters.spanner.observability.SpannerObservationHelper` |
| `SpannerStarterAutoConfiguration` | `gsswainSpannerHealthIndicator` | `io.github.gsswain.starters.spanner.health.SpannerHealthIndicator` |

## Verification

```bash
./gradlew :starters:starter-spanner:qualityCheck
```
