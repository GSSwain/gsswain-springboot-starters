# `springboot-starter-postgres` (`starters/starter-postgres`)

Production-hardened JDBC PostgreSQL starter for Google Cloud SQL combining `com.google.cloud:spring-cloud-gcp-starter-sql-postgresql`, HikariCP pool & server-side timeout defaults, Flyway migrations, and `datasource-micrometer` observability. *(JDBC-only in V1; R2DBC is deferred to V2.)*

## 1. Coordinates

```kotlin
dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-postgres")
    testImplementation("io.github.gsswain.starters:springboot-starter-postgres-test")
}
```

## 2. Auto-Configured Defaults

- **Cloud SQL PostgreSQL Socket Factory:** Bundles `com.google.cloud:spring-cloud-gcp-starter-sql-postgresql` (`8.3.1`), `spring-boot-starter-jdbc`, and `spring-boot-starter-flyway`.
- **HikariCP & PostgreSQL Timeouts:** `HikariDefaultsBeanPostProcessor` tunes Hikari pool sizing/lifetimes and configures PostgreSQL server-side `statement_timeout` (`15s`) and `lock_timeout` (`5s`) via `connectionInitSql` / JDBC options.
- **Flyway Migrations:** Enabled and validated on migrate by default (`db/migration/V*.sql`).
- **JDBC Observability:** `PostgresObservabilityAutoConfiguration` wires `datasource-micrometer-spring-boot` (`2.3.0`) and HikariCP Micrometer metrics (`hikaricp.connections.*`) with PII-safe tracing (`include-parameter-values=false`).

## 3. Configuration Properties (`gsswain.postgres.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.postgres.enabled` | `true` | Enables or disables `PostgresStarterAutoConfiguration`. |
| `gsswain.postgres.pool.maximum-pool-size` | `10` | Maximum HikariCP pool size. |
| `gsswain.postgres.pool.minimum-idle` | `2` | Minimum idle connections (`0 <= minimumIdle <= maximumPoolSize`). |
| `gsswain.postgres.pool.connection-timeout` | `5s` | Maximum wait for a connection from the pool. |
| `gsswain.postgres.pool.idle-timeout` | `10m` | Maximum idle connection lifetime. |
| `gsswain.postgres.pool.max-lifetime` | `25m` | Maximum connection lifetime (must exceed `idle-timeout`). |
| `gsswain.postgres.pool.keepalive-time` | `2m` | HikariCP keepalive interval. |
| `gsswain.postgres.pool.leak-detection-threshold` | `30s` | Connection leak warning threshold. |
| `gsswain.postgres.timeouts.statement-timeout` | `15s` | PostgreSQL server-side `statement_timeout`. |
| `gsswain.postgres.timeouts.lock-timeout` | `5s` | PostgreSQL server-side `lock_timeout`. |
| `gsswain.postgres.flyway.enabled` | `true` | Enables Flyway migrations. |
| `gsswain.postgres.flyway.validate-on-migrate` | `true` | Validates migration checksums on startup. |
| `gsswain.postgres.flyway.baseline-on-migrate` | `false` | Disables implicit baselining of non-empty schemas. |
| `gsswain.postgres.observability.metrics-enabled` | `true` | Enables HikariCP & JDBC Micrometer metrics. |
| `gsswain.postgres.observability.tracing-enabled` | `true` | Enables OpenTelemetry JDBC query spans via `datasource-micrometer`. |
| `gsswain.postgres.observability.include-parameter-values` | `false` | Keeps bind parameter values out of trace attributes (PII-safe). |

## 4. Usage Example

```java
package com.example.orders;

import java.util.Optional;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
public class OrderRepository {

  private final JdbcClient jdbcClient;

  public OrderRepository(JdbcClient jdbcClient) {
    this.jdbcClient = jdbcClient;
  }

  public Optional<String> findStatusById(String id) {
    return jdbcClient
        .sql("SELECT status FROM orders WHERE id = :id")
        .param("id", id)
        .query(String.class)
        .optional();
  }
}
```

## 5. Test Starter & Testcontainers Behavior

Add [`springboot-starter-postgres-test`](../starter-postgres-test/README.md) and annotate integration tests with `@EnablePostgresTest` to automatically boot a Testcontainers `2.0.5` `PostgreSQLContainer` (`postgres:17-alpine`) via `@ServiceConnection` while disabling Cloud SQL Socket Factory automatically.
