# `springboot-starter-spanner-test`

Companion test starter for [`springboot-starter-spanner`](../starter-spanner/README.md) providing zero-boilerplate Testcontainers 2.0.5 `SpannerEmulatorContainer` (`org.testcontainers.gcloud.SpannerEmulatorContainer`) auto-configuration, eager instance/database/DDL bootstrapping (`classpath*:db/spanner/*.sql`), and `@EnableSpannerEmulatorTest`.

## Coordinates & Usage

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-spanner-test")
}
```

## What's Included

- Transitive `springboot-starter-spanner`, `springboot-starter-core-test`, `spring-boot-testcontainers`, and `org.testcontainers:testcontainers-gcloud` (`2.0.5`).
- **`SpannerTestcontainersAutoConfiguration`:** Runs before `GcpContextAutoConfiguration` and `GcpSpannerAutoConfiguration`, starts `SpannerEmulatorContainer`, eagerly runs `SpannerEmulatorBootstrapper` (idempotent instance, database, and DDL creation), supplies `NoCredentials` (no GCP ADC needed in tests), and wires `spring.cloud.gcp.spanner.*` emulator properties via `DynamicPropertyRegistrar`.
- **`SpannerDdlScriptParser`:** Deterministically loads and parses DDL files from `classpath*:db/spanner/*.sql` (stripping `--` and `/* ... */` comments while preserving quoted literals).
- **`SpannerEmulatorBootstrapper.truncateAllTables(DatabaseClient)`:** Utility to wipe all user tables between integration tests cleanly.

## Configuration Properties (`gsswain.spanner.test.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.spanner.test.enabled` | `true` | Enables Testcontainers Spanner emulator auto-wiring. |
| `gsswain.spanner.test.image` | `gcr.io/cloud-spanner-emulator/emulator:1.5.29` | Docker image for the Cloud Spanner emulator. |
| `gsswain.spanner.test.project-id` | `test-project` | Synthetic GCP project ID in the emulator. |
| `gsswain.spanner.test.instance-id` | `test-instance` | Emulator instance ID created on bootstrap. |
| `gsswain.spanner.test.database` | `test-db` | Emulator database ID created on bootstrap. |
| `gsswain.spanner.test.ddl-locations` | `classpath*:db/spanner/*.sql` | Spring resource patterns for DDL scripts applied on startup. |
| `gsswain.spanner.test.reuse` | `false` | Enables Testcontainers reusable container lifecycle. |

## Test Annotation (`@EnableSpannerEmulatorTest`)

```java
@SpringBootTest
@EnableSpannerEmulatorTest(ddlLocations = "classpath*:db/spanner/*.sql")
class EventLedgerRepositoryIntegrationTest {

  @Autowired DatabaseClient databaseClient;
  @Autowired SpannerHealthIndicator healthIndicator;

  @Test
  void persistsAndQueriesEvents() {
    assertThat(healthIndicator.health().getStatus()).isEqualTo(Status.UP);
    // Schema from db/spanner/*.sql is already bootstrapped!
  }
}
```

## Verification

```bash
./gradlew :starters:starter-spanner-test:qualityCheck
```
