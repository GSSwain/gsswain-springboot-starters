# Testing & Quality Guide

Every starter and consumer application applying `io.github.gsswain.starters.quality` (included automatically by `java-library` and `spring-boot-app`) inherits a standardized multi-tier testing and quality harness.

## 1. Gradle Test Suites & Lifecycle Tasks

Four dedicated JVM Test Suites are configured on **JUnit 6** (`junit-platform-launcher` aligned automatically):

| Suite / Task | Source Directory | Purpose | Included In |
|---|---|---|---|
| `test` | `src/test/java` | Fast unit & Boot 4 slice tests (no Docker) | `check`, `qualityCheck` |
| `archTest` | `src/archTest/java` | ArchUnit `1.5.0` (`archunit-junit6`) architectural rules | `check`, `qualityCheck` |
| `integrationTest` | `src/integrationTest/java` | Testcontainers `2.0.5` real container/emulator tests | `qualityCheck` |
| `contractTest` | `src/contractTest/java` | Pact JVM `4.7.7` consumer (`junit5`) & provider (`spring7`) tests | `qualityCheck` |

`integrationTest`, `contractTest`, and `archTest` automatically extend `testImplementation` and `testRuntimeOnly`, so declaring `testImplementation("io.github.gsswain.starters:springboot-starter-*-test")` makes test starters available across all four suites without duplication.

### Fast Local Gate vs Full CI Gate

```bash
# Fast local gate: spotlessCheck + test + archTest + jacocoTestReport + jacocoTestCoverageVerification
./gradlew check

# Full CI quality gate: check + integrationTest + contractTest + pitest + cyclonedxBom + trivyScan
./gradlew qualityCheck

# Enforce mandatory Trivy binary in CI (fails if trivy is missing or HIGH/CRITICAL CVEs exist)
./gradlew qualityCheck -Pspringboot.trivy.required=true
```

## 2. Quality Gates & Default Thresholds

| Tool | Version | Default Gate | Configuration DSL (`springbootQuality`) |
|---|---|---|---|
| Spotless | `8.12.0` | Google Java Format, unused import removal, trailing whitespace, newline EOF | Auto-excludes `**/build/generated/**` |
| JaCoCo | `0.8.16` | **>= 80% line** and **>= 70% branch** coverage | `lineCoverageMinimum`, `branchCoverageMinimum`, `coverageExclusions` |
| PITest | `1.19.0` / `1.30.2` / `pitest-junit5-plugin:1.2.3` | **>= 60% mutation score** (`HTML` + `XML` reports) | `mutationThreshold`, `pitestExcludedClasses` |
| CycloneDX | `3.6.1` | Generates `build/reports/sbom/bom.json` | Always enabled |
| Trivy | `0.76.2` | Fails on `HIGH,CRITICAL` CVEs in SBOM | `trivyFailOnSeverity`, `trivyRequired` |

Generated Protobuf classes (`**/proto/**`, `**/*Proto.class`, `**/*OuterClass*.class`) and Spring Boot `*Application` entrypoints are excluded from JaCoCo and PITest automatically.

Customizing thresholds in a module's `build.gradle.kts` (only when justified):

```kotlin
springbootQuality {
    lineCoverageMinimum.set(java.math.BigDecimal("0.85"))
    branchCoverageMinimum.set(java.math.BigDecimal("0.75"))
    mutationThreshold.set(70)
}
```

## 3. Zero-Boilerplate Testcontainers (`2.0.5`)

Never manually instantiate `PostgreSQLContainer`, `PubSubEmulatorContainer`, `SpannerEmulatorContainer`, or Redis containers in consumer tests. Add the companion `*-test` starter and annotate your test class:

- **PostgreSQL:** `@EnablePostgresTest` (`springboot-starter-postgres-test`) — starts `postgres:17-alpine` via `@ServiceConnection` and automatically disables Cloud SQL Socket Factory (`spring.cloud.gcp.sql.enabled=false`).
- **Redis:** `@EnableRedisTest(flushBeforeEach = true)` (`springboot-starter-redis-test`) — starts `redis:7-alpine` via `@ServiceConnection(name = "redis")` and disables Memorystore TLS/IAM security.
- **Pub/Sub:** `@EnablePubSubEmulatorTest` (`springboot-starter-pubsub-test`) — starts `PubSubEmulatorContainer` and bootstraps declared topics/subscriptions.
- **Spanner:** `@EnableSpannerEmulatorTest` (`springboot-starter-spanner-test`) — starts `SpannerEmulatorContainer` and applies DDL scripts from `classpath*:db/spanner/*.sql`.
- **WireMock:** `@EnableWireMockContainer` (`springboot-starter-webclient-test`) — starts `wiremock/wiremock:3.13.2` for HTTP/2 & Protobuf stubbing.

Requirements: Docker daemon running locally (`Docker 29.x` or compatible) for `integrationTest`.

## 4. Pact JVM (`4.7.7`) Contract Testing

- **Consumer tests** live in `src/contractTest/java` using `au.com.dius.pact.consumer:junit5` (`@PactTestFor`).
- **Provider verification tests** live in `src/contractTest/java` using `au.com.dius.pact.provider:spring7` (Boot 4 / JUnit 6 compatible), verifying checked-in pacts under `src/contractTest/resources/pacts/`.
- Run contract tests independently with `./gradlew contractTest`.

## 5. ArchUnit (`1.5.0`) Architecture Enforcement

All modules use `com.tngtech.archunit:archunit-junit6` and can import reusable rules from `CoreArchRules` (`springboot-starter-core-test`):

- No `@Autowired` field injection (constructor injection only)
- No legacy `com.fasterxml.jackson.*` imports (Jackson 3 `tools.jackson.*` only)
- No `java.util.logging` or `System.out`/`System.err` printing
- Stack isolation rules in web/sample modules (no WebFlux server in WebMVC apps; no Servlet/Tomcat/WebMVC in WebFlux apps)

## 6. Local Java Toolchain Fallback

The build targets Java `25` LTS via Gradle toolchains. If you need to test against a different local JDK temporarily, pass `-Pspringboot.javaVersion=25` (or `21` if testing fallback).
