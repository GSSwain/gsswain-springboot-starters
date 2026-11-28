# Spec: `starter-postgres` (`springboot-starter-postgres` & `springboot-starter-postgres-test`) — V1

## Objective

Provide an opinionated, production-ready PostgreSQL on Google Cloud SQL Spring Boot 4 JDBC starter (`springboot-starter-postgres`) and matching zero-boilerplate Testcontainers test starter (`springboot-starter-postgres-test`) for services built on the `gsswain-springboot-starters` platform.

Consumers add `implementation("io.github.gsswain.starters:springboot-starter-postgres")` and `testImplementation("io.github.gsswain.starters:springboot-starter-postgres-test")` (with zero version numbers via `io.github.gsswain.starters.spring-boot-app`) and immediately receive:

- Google Cloud SQL PostgreSQL connectivity via `spring-cloud-gcp-starter-cloud-sql-postgresql` (Cloud SQL Java Socket Factory with IAM/mTLS support).
- Battle-tested HikariCP connection pool and PostgreSQL statement/lock timeout defaults tuned for Cloud SQL and Java 25 Virtual Threads.
- Flyway schema migration support enabled with safe production defaults (`validate-on-migrate=true`, `baseline-on-migrate=false`).
- Micrometer JDBC/HikariCP metrics and OpenTelemetry SQL query tracing integrated with `starter-core`.
- Zero-boilerplate local and CI testing via Testcontainers 2.0 `PostgreSQLContainer` wired with Spring Boot 4 `@ServiceConnection`, automatically disabling the Cloud SQL Socket Factory so tests never touch GCP APIs.

> **Scope Note**: V1 is strictly **JDBC** (HikariCP + Spring JDBC / Spring Data JPA / Flyway). **R2DBC is explicitly deferred to V2.**

---

## Tech Stack

| Component | Version / Coordinate | Purpose |
|---|---|---|
| Java | **25 LTS** (Gradle toolchain; Java 21 fallback) | Virtual Threads (`JEP 491` removes `synchronized` pinning in JDBC drivers/HikariCP) |
| Gradle | **9.9.2** (Kotlin DSL) | Multi-module build via `io.github.gsswain.starters.java-library` & `.quality` |
| Spring Boot | **4.1.3** | Modular starters (`spring-boot-starter-jdbc`, `spring-boot-starter-flyway`, `spring-boot-starter-actuator`) |
| Spring Cloud | **2025.1.x (Oakwood)** | Spring Cloud alignment with Boot 4.1.x |
| Spring Cloud GCP | **8.3.1** (`com.google.cloud:spring-cloud-gcp-starter-cloud-sql-postgresql`) | Cloud SQL PostgreSQL Socket Factory & auto-configuration |
| Database / Pool / Migrations | PostgreSQL JDBC driver, **HikariCP**, **Flyway** (`org.flywaydb:flyway-database-postgresql`) | Managed by Spring Boot 4.1.3 BOM |
| Core Starter | `io.github.gsswain.starters:springboot-starter-core` | Structured GCP JSON logging, OTel/Micrometer tracing, Actuator defaults |
| JDBC Observability | `net.ttddyy.observation:datasource-micrometer-spring-boot` (Boot 4 compatible) + Hikari `MicrometerMetricsTrackerFactory` | SQL query OTel spans + `hikaricp.*` metrics |
| Test Runtime | `io.github.gsswain.starters:springboot-starter-core-test`, **JUnit 6**, **Testcontainers 2.0.5** (`org.testcontainers:testcontainers-postgresql`, `testcontainers-junit-jupiter`), `spring-boot-testcontainers` | `@ServiceConnection` `PostgreSQLContainer` auto-wiring |
| Quality Gates | Spotless **8.12.0** (Google Java Format), JaCoCo **0.8.16**, PITest **1.19.0 / 1.30.2** (`pitest-junit5-plugin` **1.2.3**), ArchUnit **1.5.0** (`archunit-junit6`), CycloneDX **3.6.1**, Trivy **v0.76.2** | Enforced by `convention-plugins` |

---

## Commands

Run from monorepo root (`/Users/gsswain/ai-code/code/spring-boot-starters`):

```bash
# Fast local gate (Spotless, unit tests, ArchUnit, JaCoCo >= 80% line / 70% branch; excludes integrationTest & pitest)
./gradlew :starters:starter-postgres:check :starters:starter-postgres-test:check

# Run unit tests only (ApplicationContextRunner, Hikari defaults, Cloud SQL toggle)
./gradlew :starters:starter-postgres:test :starters:starter-postgres-test:test

# Run Testcontainers PostgreSQLContainer + Flyway integration tests (requires Docker)
./gradlew :starters:starter-postgres:integrationTest :starters:starter-postgres-test:integrationTest

# Run ArchUnit architecture checks
./gradlew :starters:starter-postgres:archTest :starters:starter-postgres-test:archTest

# Run PITest mutation tests (>= 60% mutation score)
./gradlew :starters:starter-postgres:pitest :starters:starter-postgres-test:pitest

# Generate CycloneDX SBOM & run Trivy vulnerability scan
./gradlew :starters:starter-postgres:cyclonedxBom :starters:starter-postgres-test:cyclonedxBom trivyScan

# Full CI verification gate (check + integrationTest + pitest + cyclonedxBom + trivyScan)
./gradlew :starters:starter-postgres:qualityCheck :starters:starter-postgres-test:qualityCheck

# Auto-format source files with Spotless
./gradlew :starters:starter-postgres:spotlessApply :starters:starter-postgres-test:spotlessApply
```

---

## Project Structure

```text
starters/
├── starter-postgres/
│   ├── build.gradle.kts
│   ├── README.md
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/postgres/
│       │   │   ├── PostgresStarterAutoConfiguration.java
│       │   │   ├── PostgresStarterProperties.java
│       │   │   ├── PostgresDefaultsEnvironmentPostProcessor.java
│       │   │   ├── HikariDefaultsBeanPostProcessor.java
│       │   │   └── PostgresObservabilityAutoConfiguration.java
│       │   └── resources/
│       │       ├── META-INF/spring/
│       │       │   └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       │       └── META-INF/spring.factories                  # EnvironmentPostProcessor only
│       ├── test/java/io/github/gsswain/starters/postgres/      # Unit & ApplicationContextRunner tests
│       └── integrationTest/
│           ├── java/io/github/gsswain/starters/postgres/
│           │   └── PostgresStarterIntegrationTest.java
│           └── resources/db/migration/
│               └── V1__init_test_table.sql
│
└── starter-postgres-test/
    ├── build.gradle.kts
    ├── README.md
    └── src/
        ├── main/
        │   ├── java/io/github/gsswain/starters/postgres/test/
        │   │   ├── EnablePostgresTest.java
        │   │   ├── PostgresTestProperties.java
        │   │   ├── PostgresTestcontainersAutoConfiguration.java
        │   │   └── DisableCloudSqlEnvironmentPostProcessor.java
        │   └── resources/
        │       ├── META-INF/spring/
        │       │   └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
        │       └── META-INF/spring.factories                  # DisableCloudSqlEnvironmentPostProcessor
        ├── test/java/io/github/gsswain/starters/postgres/test/
        └── integrationTest/java/io/github/gsswain/starters/postgres/test/
            └── PostgresTestcontainersAutoConfigurationIntegrationTest.java
```

### Configuration Properties Contract

#### Runtime (`gsswain.postgres.*`)
- `gsswain.postgres.enabled` (boolean, default `true`): Master toggle for starter auto-configuration.
- `gsswain.postgres.pool.maximum-pool-size` (int, default `10`): Conservative Cloud SQL per-instance pool size.
- `gsswain.postgres.pool.minimum-idle` (int, default `2`): Minimum warm connections.
- `gsswain.postgres.pool.connection-timeout` (Duration, default `5s`): Fail fast when pool is exhausted.
- `gsswain.postgres.pool.idle-timeout` (Duration, default `10m`): Reclaim idle connections cleanly.
- `gsswain.postgres.pool.max-lifetime` (Duration, default `25m`): Below typical 30m NAT/proxy/Cloud SQL idle cutoffs.
- `gsswain.postgres.pool.keepalive-time` (Duration, default `2m`): Prevents silent TCP half-open drops.
- `gsswain.postgres.pool.leak-detection-threshold` (Duration, default `30s`): Logs stack traces for unclosed connections.
- `gsswain.postgres.timeouts.statement-timeout` (Duration, default `15s`): PostgreSQL server-side `statement_timeout`.
- `gsswain.postgres.timeouts.lock-timeout` (Duration, default `5s`): PostgreSQL server-side `lock_timeout`.
- `gsswain.postgres.flyway.enabled` (boolean, default `true`), `validate-on-migrate` (boolean, default `true`), `baseline-on-migrate` (boolean, default `false`).
- `gsswain.postgres.observability.metrics-enabled` (boolean, default `true`), `tracing-enabled` (boolean, default `true`), `include-parameter-values` (boolean, default `false` — protects PII).

#### Test (`gsswain.postgres.test.*`)
- `gsswain.postgres.test.enabled` (boolean, default `true`): Master toggle for Testcontainers Postgres auto-wiring.
- `gsswain.postgres.test.image` (String, default `postgres:17-alpine`): Container image.
- `gsswain.postgres.test.database-name` (String, default `testdb`): Database name created in container.
- `gsswain.postgres.test.reuse` (boolean, default `false`): Enables reusable container lifecycle.
- `gsswain.postgres.test.disable-cloud-sql` (boolean, default `true`): Automatically sets `spring.cloud.gcp.sql.enabled=false` during tests.

### Test Annotation Contract (`@EnablePostgresTest`)

- **Package**: `io.github.gsswain.starters.postgres.test.EnablePostgresTest`
- **Target / Retention**: `@Target(ElementType.TYPE)`, `@Retention(RetentionPolicy.RUNTIME)`, `@Documented`, `@Inherited`
- **Meta-annotations**: `@ImportAutoConfiguration(PostgresTestcontainersAutoConfiguration.class)` + `@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)` + `@TestPropertySource(properties = {"gsswain.postgres.test.enabled=true", "spring.cloud.gcp.sql.enabled=false"})`
- **Attributes**:
  - `String databaseName() default ""` — optional database name override (defaults to `gsswain.postgres.test.database-name`).
- **Behavior**: Ensures sliced persistence tests (e.g., `@JdbcTest` / `@DataJpaTest`) as well as full `@SpringBootTest` suites bind to the Testcontainers `PostgreSQLContainer` via `@ServiceConnection` instead of Spring's embedded H2 replacement, while guaranteeing Cloud SQL Socket Factory stays disabled.

---

## Code Style

All Java code uses **Java 25**, **Google Java Format** (Spotless), and **Spring Boot 4** modular auto-configuration with Testcontainers 2.0 `@ServiceConnection`.

### Runtime HikariCP & PostgreSQL Timeout Customizer Example

```java
package io.github.gsswain.starters.postgres;

import com.zaxxer.hikari.HikariDataSource;
import java.util.Objects;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.config.BeanPostProcessor;

public final class HikariDefaultsBeanPostProcessor implements BeanPostProcessor {

  private final PostgresStarterProperties properties;

  public HikariDefaultsBeanPostProcessor(PostgresStarterProperties properties) {
    this.properties = Objects.requireNonNull(properties, "properties must not be null");
  }

  @Override
  public Object postProcessBeforeInitialization(Object bean, String beanName)
      throws BeansException {
    if (bean instanceof HikariDataSource hikari) {
      var timeouts = properties.timeouts();
      String options =
          "-c statement_timeout=%d -c lock_timeout=%d"
              .formatted(timeouts.statementTimeout().toMillis(), timeouts.lockTimeout().toMillis());
      hikari.addDataSourceProperty("options", options);
      hikari.addDataSourceProperty("reWriteBatchedInserts", "true");
      hikari.addDataSourceProperty("ApplicationName", hikari.getPoolName());
    }
    return bean;
  }
}
```

### Test Starter Auto-Configuration Example (`@ServiceConnection` + Cloud SQL Auto-Disable)

```java
package io.github.gsswain.starters.postgres.test;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

@AutoConfiguration
@ConditionalOnClass(PostgreSQLContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.postgres.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(PostgresTestProperties.class)
public class PostgresTestcontainersAutoConfiguration {

  @Bean
  @ServiceConnection
  @ConditionalOnMissingBean
  PostgreSQLContainer postgresContainer(PostgresTestProperties props) {
    return new PostgreSQLContainer(DockerImageName.parse(props.image()))
        .withDatabaseName(props.databaseName())
        .withReuse(props.reuse());
  }

  @Bean
  @ConditionalOnProperty(
      prefix = "gsswain.postgres.test",
      name = "disable-cloud-sql",
      havingValue = "true",
      matchIfMissing = true)
  DynamicPropertyRegistrar disableCloudSqlInTests() {
    return registry -> registry.add("spring.cloud.gcp.sql.enabled", () -> "false");
  }
}
```

---

## Testing Strategy

1. **Unit & Auto-Configuration Tests (`test` source set, no Docker required):**
   - `ApplicationContextRunner` tests verifying:
     - `PostgresDefaultsEnvironmentPostProcessor` populates HikariCP & Flyway defaults at lowest property precedence so explicit `spring.datasource.hikari.*` or `spring.flyway.*` properties always win.
     - `HikariDefaultsBeanPostProcessor` attaches `statement_timeout`, `lock_timeout`, and `reWriteBatchedInserts=true` to `HikariDataSource`.
     - `gsswain.postgres.enabled=false` cleanly backs off starter auto-configurations.
     - `DisableCloudSqlEnvironmentPostProcessor` sets `spring.cloud.gcp.sql.enabled=false` whenever `starter-postgres-test` is active (even if `application.yml` defines a Cloud SQL `instance-connection-name`).
     - Validation fails fast on invalid pool bounds (`minimum-idle > maximum-pool-size` or `max-lifetime <= idle-timeout`).
2. **Integration Tests (`integrationTest` source set, Testcontainers 2.0):**
   - Boot a Spring Boot 4 test context with `springboot-starter-postgres` + `springboot-starter-postgres-test` and a simulated Cloud SQL config (`spring.cloud.gcp.sql.instance-connection-name=proj:region:inst`) to prove Cloud SQL Socket Factory is automatically disabled and `@ServiceConnection` binds Testcontainers `PostgreSQLContainer`.
   - Verify Flyway executes `db/migration/V1__init_test_table.sql` automatically.
   - Verify `SHOW statement_timeout` and `SHOW lock_timeout` on an acquired JDBC connection match `gsswain.postgres.timeouts.*`.
   - Execute `JdbcClient` queries, verify `hikaricp.connections.*` metrics appear in `MeterRegistry`, verify Micrometer/OTel JDBC span is recorded without bound parameter values, and verify `/actuator/health` reports `db: UP`.
3. **Architecture & Mutation Tests (`archTest`, `pitest`):**
   - ArchUnit (`archunit-junit6`) verifies zero R2DBC dependencies (`io.r2dbc.*`), zero Jackson 2 imports, and zero JUnit 4 imports.
   - JaCoCo >= 80% line / 70% branch coverage; PITest >= 60% mutation score.

---

## Boundaries

### Always
- Depend on `springboot-starter-core` (runtime) and `springboot-starter-core-test` (test).
- Register auto-configurations exclusively in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` (use `META-INF/spring.factories` only for `EnvironmentPostProcessor`).
- Use `org.testcontainers.postgresql.PostgreSQLContainer` (Testcontainers 2.0.5) with Boot 4 `@ServiceConnection`.
- Disable Cloud SQL Socket Factory (`spring.cloud.gcp.sql.enabled=false`) automatically in `starter-postgres-test` so tests never require GCP credentials or Cloud SQL Auth Proxy.
- Apply defaults at low precedence (`EnvironmentPostProcessor` / `@ConditionalOnMissingBean`) so consumer overrides always take effect.
- Keep `include-parameter-values=false` by default in JDBC tracing to prevent logging PII/credentials.

### Ask First
- Bundling Spring Data JPA / Hibernate (`spring-boot-starter-data-jpa`) transitively — V1 provides JDBC (`spring-boot-starter-jdbc`) so consumers can choose `JdbcClient`, jOOQ, or add `spring-boot-starter-data-jpa` opt-in without Hibernate overhead.
- Enabling Flyway `clean-disabled=false` or `baseline-on-migrate=true`.
- Introducing multi-datasource (read-replica routing) auto-configuration.

### Never
- Include R2DBC drivers or reactive database pools in V1 (`starter-postgres` is strictly JDBC).
- Run destructive Flyway `clean` commands automatically in runtime or production profiles.
- Hardcode database usernames, passwords, or Cloud SQL instance connection names in starter code.
- Pull in Testcontainers 1.x (`org.testcontainers:postgresql`) or JUnit 4 dependencies.

---

## Success Criteria

1. Adding `springboot-starter-postgres` provides Cloud SQL PostgreSQL Socket Factory support, tuned HikariCP pool defaults, server-side `statement_timeout`/`lock_timeout`, Flyway migrations, HikariCP Micrometer metrics, and OTel JDBC tracing with zero boilerplate.
2. Adding `springboot-starter-postgres-test` automatically starts Testcontainers `PostgreSQLContainer` via `@ServiceConnection` and disables Cloud SQL Socket Factory even when `spring.cloud.gcp.sql.instance-connection-name` is configured in `application.yml`.
3. Integration tests verify Flyway migrations run automatically, `SHOW statement_timeout` matches configured defaults, `hikaricp.connections.active` metric is registered, OTel JDBC spans emit, and `/actuator/health` reports `db: UP`.
4. Explicit consumer `spring.datasource.hikari.*` properties override starter defaults without conflict.
5. `gsswain.postgres.enabled=false` and `gsswain.postgres.test.enabled=false` cleanly disable respective auto-configurations.
6. `./gradlew :starters:starter-postgres:qualityCheck :starters:starter-postgres-test:qualityCheck` passes Spotless, unit tests, integration tests, ArchUnit, JaCoCo (>= 80% line / 70% branch), PITest (>= 60% mutation score), CycloneDX SBOM, and Trivy scan (and `:check` passes the fast local gate cleanly without Docker).

---

## Out of Scope (Deferred)

- **V2**: R2DBC reactive PostgreSQL starter (`starter-postgres-r2dbc` + `r2dbc-postgresql` + Cloud SQL R2DBC connector).
- **V2**: Cloud SQL IAM database authentication token auto-refresh helpers beyond what `spring-cloud-gcp-starter-cloud-sql-postgresql` provides out of the box.
- **V2**: Read-replica routing `DataSource` (`@Transactional(readOnly = true)` split).
- **V2**: pgvector / PostGIS extension helpers and Liquibase alternative migration support.

---

## Open Questions

1. **JDBC tracing library Boot 4 compatibility**: Verify during Phase 2 whether `net.ttddyy.observation:datasource-micrometer-spring-boot` has a Spring Boot 4.1.x release; if not, provide a lightweight starter-owned `ObservationDataSourceProxy` using `datasource-micrometer` core (`net.ttddyy.observation:datasource-micrometer`) directly so there is zero Boot 3 auto-config incompatibility.
2. **Testcontainers PostgreSQL version**: Confirm `postgres:17-alpine` vs `postgres:16-alpine` to align with target Cloud SQL PostgreSQL major version.
3. **JPA opt-in**: Confirm that `starter-postgres` stays JDBC-only (`spring-boot-starter-jdbc`) and consumers (including `sample-mvc-app`) add `spring-boot-starter-data-jpa` only if they want JPA, or simply use Boot's `JdbcClient` / Spring Data JDBC.
