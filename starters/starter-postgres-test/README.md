# `springboot-starter-postgres-test` (`starters/starter-postgres-test`)

Zero-boilerplate Testcontainers `2.0.5` PostgreSQL integration test starter for `springboot-starter-postgres`.

## 1. Coordinates

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-postgres-test")
}
```

## 2. Auto-Configured Test Behavior

- **Testcontainers `PostgreSQLContainer`:** `PostgresTestcontainersAutoConfiguration` (ordered before Boot 4 `DataSourceAutoConfiguration`) starts `org.testcontainers.postgresql.PostgreSQLContainer` (`postgres:17-alpine`) and binds it via Spring Boot `@ServiceConnection` (with `JdbcConnectionDetails` fallback).
- **Cloud SQL Auto-Disabled:** `DisableCloudSqlEnvironmentPostProcessor` automatically sets `spring.cloud.gcp.sql.enabled=false` during tests even when `spring.cloud.gcp.sql.instance-connection-name` is present in `application.yml`.
- **Works in Sliced & Full Tests:** `@EnablePostgresTest` meta-annotates `@ImportAutoConfiguration(PostgresTestcontainersAutoConfiguration.class)` and `@AutoConfigureTestDatabase(replace = Replace.NONE)`.

## 3. Configuration Properties (`gsswain.postgres.test.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.postgres.test.enabled` | `true` | Enables or disables Testcontainers PostgreSQL auto-configuration. |
| `gsswain.postgres.test.image` | `postgres:17-alpine` | Docker image for `PostgreSQLContainer`. |
| `gsswain.postgres.test.database-name` | `testdb` | Default PostgreSQL database name created in the container. |
| `gsswain.postgres.test.reuse` | `false` | Enables Testcontainers container reuse across local runs. |
| `gsswain.postgres.test.disable-cloud-sql` | `true` | Disables Cloud SQL Socket Factory in test environments. |

## 4. Usage Example

```java
package com.example.orders;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.postgres.test.EnablePostgresTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest
@EnablePostgresTest
class OrderRepositoryIntegrationTest {

  @Autowired JdbcClient jdbcClient;

  @Test
  void executesAgainstRealPostgresContainer() {
    Integer one = jdbcClient.sql("SELECT 1").query(Integer.class).single();
    assertThat(one).isEqualTo(1);
  }
}
```

## 5. Verification

```bash
./gradlew :starters:starter-postgres:qualityCheck :starters:starter-postgres-test:qualityCheck
```
