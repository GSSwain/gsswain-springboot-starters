# Spec: `starter-spanner` (`springboot-starter-spanner` & `springboot-starter-spanner-test`) — V1

## Objective

Provide an opinionated, production-ready Google Cloud Spanner Spring Boot 4 starter (`springboot-starter-spanner`) and matching zero-boilerplate Testcontainers test starter (`springboot-starter-spanner-test`) for services built on the `gsswain-springboot-starters` platform.

Consumers add `implementation("io.github.gsswain.starters:springboot-starter-spanner")` and `testImplementation("io.github.gsswain.starters:springboot-starter-spanner-test")` (with zero version numbers via `io.github.gsswain.starters.spring-boot-app`) and immediately receive:

- Tuned Cloud Spanner session pool and RPC timeout defaults suitable for cloud-native microservices (preventing cold-start session exhaustion and runaway queries).
- OpenTelemetry / Micrometer query and transaction tracing integrated with `starter-core` without leaking SQL bind values by default.
- A Spring Boot 4 Actuator `HealthIndicator` executing a bounded `SELECT 1` readiness probe.
- Zero-boilerplate integration testing via Testcontainers 2.0 `SpannerEmulatorContainer` with automatic instance, database, and DDL schema bootstrapping.

---

## Tech Stack

| Component | Version / Coordinate | Purpose |
|---|---|---|
| Java | **25 LTS** (Gradle toolchain; Java 21 fallback) | Records, Virtual Threads (`JEP 491`), pattern matching |
| Gradle | **9.9.2** (Kotlin DSL) | Multi-module build via `io.github.gsswain.starters.java-library` & `.quality` |
| Spring Boot | **4.1.3** | Auto-configuration (`AutoConfiguration.imports`), modular Actuator health (`org.springframework.boot.health.contributor.*`) |
| Spring Cloud | **2025.1.x (Oakwood)** | Spring Cloud alignment with Boot 4.1.x |
| Spring Cloud GCP | **8.3.1** (`com.google.cloud:spring-cloud-gcp-starter-data-spanner`) | Spring Data Cloud Spanner repositories, `SpannerTemplate`, `SpannerOptions` |
| Core Starter | `io.github.gsswain.starters:springboot-starter-core` | Structured GCP JSON logging, OTel/Micrometer tracing, Actuator defaults, Virtual Threads |
| Observability | Micrometer `ObservationRegistry` + OpenTelemetry SDK (managed by Boot 4 BOM + GCP BOM) | Query/transaction spans, latency timers, session pool gauges |
| Test Runtime | `io.github.gsswain.starters:springboot-starter-core-test`, **JUnit 6**, **Testcontainers 2.0.5** (`org.testcontainers:testcontainers-gcloud`, `testcontainers-junit-jupiter`), `spring-boot-testcontainers` | `SpannerEmulatorContainer` lifecycle and DDL bootstrapper |
| Quality Gates | Spotless **8.12.0** (Google Java Format), JaCoCo **0.8.16**, PITest **1.19.0 / 1.30.2** (`pitest-junit5-plugin` **1.2.3**), ArchUnit **1.5.0** (`archunit-junit6`), CycloneDX **3.6.1**, Trivy **v0.76.2** | Enforced by `convention-plugins` |

---

## Commands

Run from monorepo root (`/Users/gsswain/ai-code/code/spring-boot-starters`):

```bash
# Fast local gate (Spotless, unit tests, ArchUnit, JaCoCo >= 80% line / 70% branch; excludes integrationTest & pitest)
./gradlew :starters:starter-spanner:check :starters:starter-spanner-test:check

# Run unit tests only (ApplicationContextRunner, options customizer, DDL parser, health indicator)
./gradlew :starters:starter-spanner:test :starters:starter-spanner-test:test

# Run Testcontainers SpannerEmulatorContainer integration tests (requires Docker)
./gradlew :starters:starter-spanner:integrationTest :starters:starter-spanner-test:integrationTest

# Run ArchUnit architecture checks
./gradlew :starters:starter-spanner:archTest :starters:starter-spanner-test:archTest

# Run PITest mutation tests (>= 60% mutation score)
./gradlew :starters:starter-spanner:pitest :starters:starter-spanner-test:pitest

# Generate CycloneDX SBOM & run Trivy vulnerability scan
./gradlew :starters:starter-spanner:cyclonedxBom :starters:starter-spanner-test:cyclonedxBom trivyScan

# Full CI verification gate (check + integrationTest + pitest + cyclonedxBom + trivyScan)
./gradlew :starters:starter-spanner:qualityCheck :starters:starter-spanner-test:qualityCheck

# Auto-format source files with Spotless
./gradlew :starters:starter-spanner:spotlessApply :starters:starter-spanner-test:spotlessApply
```

---

## Project Structure

```text
starters/
├── starter-spanner/
│   ├── build.gradle.kts
│   ├── README.md
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/spanner/
│       │   │   ├── SpannerStarterAutoConfiguration.java
│       │   │   ├── SpannerStarterProperties.java
│       │   │   ├── SpannerOptionsConfiguration.java
│       │   │   ├── health/
│       │   │   │   └── SpannerHealthIndicator.java
│       │   │   └── observability/
│       │   │       ├── SpannerObservationHelper.java
│       │   │       └── SpannerOpenTelemetryCustomizer.java
│       │   └── resources/
│       │       └── META-INF/spring/
│       │           └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       ├── test/java/io/github/gsswain/starters/spanner/       # Unit & ApplicationContextRunner tests
│       └── integrationTest/java/io/github/gsswain/starters/spanner/
│           └── SpannerStarterIntegrationTest.java
│
└── starter-spanner-test/
    ├── build.gradle.kts
    ├── README.md
    └── src/
        ├── main/
        │   ├── java/io/github/gsswain/starters/spanner/test/
        │   │   ├── EnableSpannerEmulatorTest.java
        │   │   ├── SpannerTestProperties.java
        │   │   ├── SpannerTestcontainersAutoConfiguration.java
        │   │   ├── SpannerEmulatorBootstrapper.java
        │   │   └── SpannerDdlScriptParser.java
        │   └── resources/
        │       └── META-INF/spring/
        │           └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
        ├── test/java/io/github/gsswain/starters/spanner/test/
        └── integrationTest/java/io/github/gsswain/starters/spanner/test/
            └── SpannerEmulatorAutoConfigurationIntegrationTest.java
```

### Configuration Properties Contract

#### Runtime (`gsswain.spanner.*`)
- `gsswain.spanner.enabled` (boolean, default `true`): Master toggle for starter auto-configuration.
- `gsswain.spanner.session-pool.min-sessions` (int, default `10`): Warm minimum sessions.
- `gsswain.spanner.session-pool.max-sessions` (int, default `100`): Upper bound on concurrent sessions.
- `gsswain.spanner.session-pool.max-idle-sessions` (int, default `10`): Idle sessions retained for bursts.
- `gsswain.spanner.session-pool.keep-alive-interval` (Duration, default `30m`): Idle session keep-alive ping interval.
- `gsswain.spanner.session-pool.acquire-session-timeout` (Duration, default `10s`): Max wait to acquire a session before failing fast.
- `gsswain.spanner.session-pool.fail-if-pool-exhausted` (boolean, default `false`): Whether to fail immediately or block up to `acquire-session-timeout`.
- `gsswain.spanner.timeouts.execute-sql-timeout` (Duration, default `10s`), `commit-timeout` (Duration, default `15s`), `read-timeout` (Duration, default `10s`).
- `gsswain.spanner.observability.tracing-enabled` (boolean, default `true`), `metrics-enabled` (boolean, default `true`), `record-statement` (boolean, default `false` — protects PII).
- `gsswain.spanner.health.enabled` (boolean, default `true`), `timeout` (Duration, default `3s`), `query` (String, default `SELECT 1`).

#### Test (`gsswain.spanner.test.*`)
- `gsswain.spanner.test.enabled` (boolean, default `true`): Master toggle for Testcontainers emulator auto-wiring.
- `gsswain.spanner.test.image` (String, default `gcr.io/cloud-spanner-emulator/emulator:1.5.29`): Pinned emulator image (configurable).
- `gsswain.spanner.test.project-id` (String, default `test-project`).
- `gsswain.spanner.test.instance-id` (String, default `test-instance`).
- `gsswain.spanner.test.database` (String, default `test-db`).
- `gsswain.spanner.test.ddl-locations` (`List<String>`, default `["classpath*:db/spanner/*.sql"]`): Resource patterns for DDL statements applied on bootstrap.
- `gsswain.spanner.test.reuse` (boolean, default `false`): Enables reusable container lifecycle.

### Test Annotation Contract (`@EnableSpannerEmulatorTest`)

- **Package**: `io.github.gsswain.starters.spanner.test.EnableSpannerEmulatorTest`
- **Target / Retention**: `@Target(ElementType.TYPE)`, `@Retention(RetentionPolicy.RUNTIME)`, `@Documented`, `@Inherited`
- **Meta-annotations**: `@ImportAutoConfiguration(SpannerTestcontainersAutoConfiguration.class)` + `@TestPropertySource(properties = "gsswain.spanner.test.enabled=true")`
- **Attributes**:
  - `String[] ddlLocations() default {}` — optional classpath/resource patterns overriding `gsswain.spanner.test.ddl-locations` for a specific test class.
  - `String database() default ""` — optional database ID override (defaults to `gsswain.spanner.test.database`).
- **Behavior**: While `SpannerTestcontainersAutoConfiguration` auto-wires in full `@SpringBootTest` contexts by default (opt-out via `gsswain.spanner.test.enabled=false`), `@EnableSpannerEmulatorTest` enables explicit opt-in for sliced tests, re-enables the emulator when globally disabled, and lets individual tests pin custom DDL scripts or isolated database names.

---

## Code Style

All Java code uses **Java 25**, **Google Java Format** (Spotless), and **Spring Boot 4** modular auto-configuration and health APIs.

### Runtime Auto-Configuration & Health Indicator Example

```java
package io.github.gsswain.starters.spanner.health;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.Statement;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

public final class SpannerHealthIndicator implements HealthIndicator {

  private final DatabaseClient databaseClient;
  private final String validationQuery;
  private final Duration timeout;

  public SpannerHealthIndicator(
      DatabaseClient databaseClient, String validationQuery, Duration timeout) {
    this.databaseClient = Objects.requireNonNull(databaseClient, "databaseClient must not be null");
    this.validationQuery = Objects.requireNonNull(validationQuery, "validationQuery must not be null");
    this.timeout = Objects.requireNonNull(timeout, "timeout must not be null");
  }

  @Override
  public Health health() {
    try {
      long result =
          CompletableFuture.supplyAsync(this::executeProbe)
              .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
              .join();
      return Health.up()
          .withDetail("validationQuery", validationQuery)
          .withDetail("result", result)
          .build();
    } catch (Exception ex) {
      return Health.down(ex).withDetail("validationQuery", validationQuery).build();
    }
  }

  private long executeProbe() {
    try (var rs = databaseClient.singleUse().executeQuery(Statement.of(validationQuery))) {
      return rs.next() ? rs.getLong(0) : 0L;
    }
  }
}
```

### Test Starter Auto-Configuration Example (`SpannerEmulatorContainer` + `DynamicPropertyRegistrar`)

```java
package io.github.gsswain.starters.spanner.test;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.gcloud.SpannerEmulatorContainer;
import org.testcontainers.utility.DockerImageName;

@AutoConfiguration
@ConditionalOnClass(SpannerEmulatorContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.spanner.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(SpannerTestProperties.class)
public class SpannerTestcontainersAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  SpannerEmulatorContainer spannerEmulatorContainer(SpannerTestProperties props) {
    var container =
        new SpannerEmulatorContainer(DockerImageName.parse(props.image()))
            .withReuse(props.reuse());
    container.start();
    return container;
  }

  @Bean
  DynamicPropertyRegistrar spannerEmulatorProperties(
      SpannerEmulatorContainer container, SpannerTestProperties props) {
    return registry -> {
      registry.add("spring.cloud.gcp.spanner.emulator-host", container::getEmulatorGrpcEndpoint);
      registry.add("spring.cloud.gcp.spanner.emulator.enabled", () -> "true");
      registry.add("spring.cloud.gcp.project-id", props::projectId);
      registry.add("spring.cloud.gcp.spanner.instance-id", props::instanceId);
      registry.add("spring.cloud.gcp.spanner.database", props::database);
      registry.add("spring.cloud.gcp.credentials.enabled", () -> "false");
    };
  }
}
```

---

## Testing Strategy

1. **Unit & Auto-Configuration Tests (`test` source set, no Docker required):**
   - `ApplicationContextRunner` tests verifying:
     - `SpannerStarterProperties` binding and validation (`minSessions <= maxSessions`, positive timeouts).
     - `SpannerOptions` customization applies session pool bounds, timeouts, and OpenTelemetry hook when `OpenTelemetry` bean is present.
     - `gsswain.spanner.enabled=false` cleanly disables all starter beans.
     - Consumer-defined `HealthIndicator` or customizer overrides starter defaults.
   - Unit tests for `SpannerDdlScriptParser`: handles multi-line `CREATE TABLE`, `CREATE INDEX`, `--` and `/* */` comments, blank statements, and deterministic resource sorting.
   - Unit tests for `SpannerHealthIndicator`: `UP` on `SELECT 1`, `DOWN` on query error or timeout expiration.
   - Unit tests for `SpannerObservationHelper`: verifies `Observation` tags (`db.system=spanner`, `db.operation`) and verifies SQL statement text is omitted unless `record-statement=true`.
2. **Integration Tests (`integrationTest` source set, Testcontainers 2.0):**
   - Boot a Spring Boot 4 test context with `springboot-starter-spanner-test` and a test DDL file under `src/integrationTest/resources/db/spanner/01-schema.sql`.
   - Assert zero boilerplate: `SpannerEmulatorBootstrapper` creates the instance, creates the database, and applies DDL before any repository query executes.
   - Execute CRUD operations via Spring Data `SpannerRepository` and `SpannerTemplate`, assert persistence, verify OTel/Micrometer observation spans are recorded, and verify `/actuator/health` reports `spanner: UP`.
   - Verify re-running bootstrapper against an already-initialized emulator database is idempotent (for `reuse=true`).
3. **Architecture & Mutation Tests (`archTest`, `pitest`):**
   - ArchUnit (`archunit-junit6`) enforces zero Jackson 2 or JUnit 4 imports, clean package layering, and proper `@AutoConfiguration` registration.
   - JaCoCo >= 80% line / 70% branch coverage; PITest >= 60% mutation score.

---

## Boundaries

### Always
- Depend on `springboot-starter-core` (runtime) and `springboot-starter-core-test` (test).
- Register auto-configurations exclusively in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
- Configure Spanner's built-in OpenTelemetry integration (`SpannerOptions.enableOpenTelemetryTraces()` / `setOpenTelemetry(openTelemetry)`) using the `OpenTelemetry` bean provided by `starter-core` when present.
- Ensure `SpannerEmulatorBootstrapper` executes BEFORE `SpannerTemplate` / Spring Data repository initialization uses the database (e.g., via `BeanFactoryPostProcessor` / `@DependsOn` / eager bootstrap bean wired ahead of `SpannerDatabaseAdminTemplate` consumers).
- Use `org.testcontainers.gcloud.SpannerEmulatorContainer` (Testcontainers 2.0.5) and `org.springframework.boot.health.contributor.HealthIndicator`.

### Ask First
- Enabling Cloud Spanner PostgreSQL dialect support (V1 targets GoogleSQL dialect by default).
- Adding Liquibase/Flyway Spanner migration runner dependencies by default (heavy transitive footprint).
- Changing default session pool caps (`min=10`, `max=100`) or enabling `record-statement=true` by default.

### Never
- Log SQL parameter values or row data in traces, metrics, or health details.
- Hardcode production GCP project/instance/database names or credentials.
- Auto-drop or mutate schemas in non-test environments (`SpannerEmulatorBootstrapper` lives strictly in `starter-spanner-test`).
- Pull in Testcontainers 1.x or JUnit 4 dependencies.

---

## Success Criteria

1. Adding `springboot-starter-spanner` configures `SpannerOptions` session pool defaults, RPC timeouts, OTel/Micrometer tracing, and `SpannerHealthIndicator` automatically with zero user boilerplate.
2. Adding `springboot-starter-spanner-test` starts `SpannerEmulatorContainer`, wires emulator properties, creates the configured instance and database, and applies `classpath*:db/spanner/*.sql` DDL automatically before tests run.
3. Spring Data `SpannerRepository` and `SpannerTemplate` operations succeed in `integrationTest` against the bootstrapped emulator, emit Micrometer/OTel spans, and `/actuator/health` reports `spanner` as `UP`.
4. `SpannerOptions` validation fails fast at startup with a clear message if `min-sessions > max-sessions` or timeouts are non-positive.
5. `gsswain.spanner.enabled=false` and `gsswain.spanner.test.enabled=false` cleanly back off all beans.
6. `./gradlew :starters:starter-spanner:qualityCheck :starters:starter-spanner-test:qualityCheck` passes Spotless, unit tests, integration tests, ArchUnit, JaCoCo (>= 80% line / 70% branch), PITest (>= 60% mutation score), CycloneDX SBOM, and Trivy scan (and `:check` passes the fast local gate cleanly without Docker).

---

## Out of Scope (Deferred)

- **V2**: Cloud Spanner PostgreSQL dialect auto-configuration and JDBC driver integration.
- **V2**: Liquibase / Flyway Cloud Spanner schema migration integration for production deployments.
- **V2**: Spanner Change Streams consumer starter and partitioned DML batch helpers.
- **V2**: Multi-database / multi-instance dynamic routing configuration.

---

## Open Questions

1. **Spanner Emulator DDL timing**: Should `SpannerEmulatorBootstrapper` initialize instance/database/DDL eagerly inside the `SpannerEmulatorContainer` bean initialization (using the raw Spanner client right after `container.start()`) so that even `@PostConstruct` / `SmartInitializingSingleton` beans in consumer apps always see the schema already created? (Recommended: yes.)
2. **Spanner emulator image version**: Confirm exact latest stable `gcr.io/cloud-spanner-emulator/emulator:<tag>` during Phase 2 implementation and pin it in `SpannerTestProperties` (managed via BOM/catalog constants).
3. **Reactive Spanner**: Confirm whether `sample-webflux-app` will call `SpannerTemplate` wrapped on `Schedulers.boundedElastic()` or Java 25 Virtual Threads executor (Spanner Java SDK / Spring Data Spanner is blocking gRPC/JDBC-like under the hood).
