# Implementation Plan: `gsswain-springboot-starters` — V1

## 0. Verified Environment & Approved Decisions

### Local Toolchain Probe (Verified 2026-11-26)
- **Workspace:** `/Users/gsswain/ai-code/code/spring-boot-starters` (contains `spec/` with 13 verified specs; sandbox shell execution works cleanly)
- **Java:** OpenJDK `25.0.5` LTS (Zulu `25.38+107-CA`, macOS aarch64) — exact baseline match
- **Gradle:** `9.9.2` (Kotlin `2.4.21`, Launcher JVM `25.0.5`) — exact baseline match
- **Docker:** `29.9.3` (build `5457199`) — compatible with Testcontainers `2.0.5` (Docker API `1.44+`)
- **GitHub CLI (`gh`):** Authenticated as `GSSwain` (`https`, scopes: `gist`, `project`, `read:org`, `repo`, `workflow`)
- **Note:** Verify `trivy` binary availability when running local `trivyScan` (locally optional by default; enforced via `-Pspringboot.trivy.required=true` in CI).

### Approved Product & Release Decisions
- **Release Version Format:** `spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>` (example: `spring-bootV4.1.3_26112026_1`, where `<spring-boot-version>` is read from `gradle/libs.versions.toml`, `<ddMMYYYY>` is UTC date, and `<buildNumber>` is `GITHUB_RUN_NUMBER` / incremented build number).
- **Local Dev Default:** `version=spring-bootV4.1.3_26112026_0-SNAPSHOT` in `gradle.properties` (overridable via `-PreleaseVersion=spring-bootV<boot>_<ddMMYYYY>_<buildNumber>`).
- **Release Auth (V1):** Default to `GITHUB_TOKEN` (with optional GitHub App `RELEASE_APP_ID` / `RELEASE_APP_PRIVATE_KEY` when configured) and support `workflow_dispatch` + `push` on `main`; downstream consumer repo auto-propagation is parked for V2.
- **Publishing Registry:** GitHub Packages (`https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`), Group ID & base package `io.github.gsswain.starters`.

---

## 1. Architecture & Parallel Ownership Strategy

To maximize parallel throughput across swarm workers while guaranteeing **zero file collisions**:

1. **Zero-Collision Root Wiring (Wave 1):**
   - Root `settings.gradle.kts` pre-registers all 20 Gradle subprojects (`:platform:bom`, `:platform:catalog`, 16 `:starters:*` modules, 2 `:samples:*` apps) using a directory-existence guard (`if (file(path).resolve("build.gradle.kts").exists()) include(projectPath)`), and configures `includeBuild("convention-plugins")` plus `dependencySubstitution` mapping `io.github.gsswain.starters:springboot-starters-bom` and all 16 `springboot-starter-*` coordinates to local `:platform:bom` / `:starters:*` projects whenever they exist in the workspace.
   - `platform/bom/build.gradle.kts` declares all 16 internal starter constraints dynamically only for included starter projects (or all 16 once Wave 4 lands, verified in Wave 5 BOM completeness test), so **no Wave 4 starter worker ever edits root `settings.gradle.kts`, `gradle/libs.versions.toml`, or `platform/bom/build.gradle.kts`**.
   - If a Wave 4 worker discovers a genuinely missing third-party coordinate in `gradle/libs.versions.toml`, it requests a coordinator/foundation patch rather than editing shared root files concurrently.

2. **Exclusive File Ownership Matrix:**

| Wave | Stream / Worker | Exclusive File Ownership (No Overlap) | Runs In Parallel With |
|---|---|---|---|
| **Wave 1** | `foundation-platform` | Root `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`, `gradle/wrapper/*`, `gradle/libs.versions.toml`, `platform/bom/**`, `platform/catalog/**` | *(Sequential foundation)* |
| **Wave 2** | `foundation-plugins` | `convention-plugins/**` | *(Sequential — depends on Wave 1 `libs.versions.toml` & BOM coordinates)* |
| **Wave 3** | `core-starter` | `starters/starter-core/**`, `starters/starter-core-test/**` | *(Sequential — depended on by all Wave 4 starters)* |
| **Wave 4A** | `web-starters` (or 3 parallel workers) | `starters/starter-web/**`, `starters/starter-web-test/**`, `starters/starter-webflux/**`, `starters/starter-webflux-test/**`, `starters/starter-webclient/**`, `starters/starter-webclient-test/**` | Wave 4B, 4C |
| **Wave 4B** | `gcp-messaging-spanner` | `starters/starter-pubsub/**`, `starters/starter-pubsub-test/**`, `starters/starter-spanner/**`, `starters/starter-spanner-test/**` | Wave 4A, 4C |
| **Wave 4C** | `gcp-data-postgres-redis` | `starters/starter-postgres/**`, `starters/starter-postgres-test/**`, `starters/starter-redis/**`, `starters/starter-redis-test/**` | Wave 4A, 4B |
| **Wave 5A** | `samples-worker` | `samples/sample-mvc-app/**`, `samples/sample-webflux-app/**` | Wave 5B (docs/CI) |
| **Wave 5B** | `delivery-worker` | `.github/**`, `README.md`, `docs/**`, `platform/*/README.md`, `convention-plugins/README.md`, `starters/*/README.md` | Wave 5A (samples) |

> Note: Within Wave 4A/4B/4C, each starter pair (`starter-<x>` + `starter-<x>-test`) is completely independent and can be further sharded 1-worker-per-starter if desired.

---

## 2. Five-Wave Implementation Plan

### Wave 1: Root Scaffold, Version Catalog, Platform BOM & Published Catalog
- Initialize root Gradle 9.9.2 workspace (`gradle wrapper --gradle-version 9.9.2`), `.gitignore`, `gradle.properties` (`version=0.1.0-SNAPSHOT`), root `settings.gradle.kts` (with `includeBuild("convention-plugins")`, dynamic subproject registration, and local `dependencySubstitution`), and `gradle/libs.versions.toml` containing **every** verified Nov 2026 library and plugin version needed across all 12 modules:
  - Spring Boot `4.1.3`, Spring Cloud `2025.1.2`, Spring Cloud GCP `8.3.1`, Testcontainers `2.0.5`
  - `logstash-logback-encoder` `9.0`, `protobuf-java` & `protobuf-java-util` `4.36.2` (verified against GCP `libraries-bom`), `pact-consumer-junit5` & `pact-provider-spring7` `4.7.7`, `archunit-junit6` `1.5.0`, `wiremock-jetty12` `3.13.2`, `datasource-micrometer` & `datasource-micrometer-spring-boot` `2.3.0`, `google-auth-library-oauth2-http` (from GCP BOM)
  - Plugins: `org.springframework.boot:4.1.3`, `com.google.protobuf:0.10.1`, `com.diffplug.spotless:8.12.0`, `info.solidsoft.pitest:1.19.0`, `org.cyclonedx.bom:3.6.1`; tool versions: JaCoCo `0.8.16`, PIT `1.30.2`, `pitest-junit5-plugin` `1.2.3`.
- Implement `platform/bom` (`springboot-starters-bom`) and `platform/catalog` (`gsswain-starters-catalog`) with `-PreleaseVersion` atomic version resolution and structural POM/TOML verification tests.
- **Wave 1 Gate:** `./gradlew :platform:bom:build :platform:bom:check :platform:catalog:build :platform:catalog:check` passes; POM imports all 4 upstream BOMs with zero resolution conflicts (especially `protobuf-java` vs GCP BOM).

### Wave 2: Convention Plugins (`convention-plugins`)
- Implement `convention-plugins` (`rootProject.name = "convention-plugins"`) sharing root `gradle/libs.versions.toml` and generating `META-INF/springboot-starters-version.properties` using `-PreleaseVersion` (fallback root `../gradle.properties`).
- Implement the 3 published plugin IDs:
  - `io.github.gsswain.starters.quality`: JVM Test Suites (`test`, `integrationTest` & `contractTest` extending `testImplementation`/`testRuntimeOnly`, `archTest`), JUnit 6 + aligned `junit-platform-launcher`, Spotless `8.12.0` (Google Java Format), JaCoCo `0.8.16` (`>=80%` line / `>=70%` branch), PITest `1.19.0` + `1.30.2` + `pitest-junit5-plugin:1.2.3` (`>=60%` mutation), CycloneDX `3.6.1` (`build/reports/sbom/bom.json`), Configuration-Cache-safe `TrivyScanTask` (`v0.76.2`), Protobuf generated code exclusions, and `check` vs `qualityCheck` lifecycle.
  - `io.github.gsswain.starters.java-library`: Java 25 toolchain (overridable `-Pspringboot.javaVersion`), `java-library`, `maven-publish` (GitHub Packages), BOM auto-import via `PluginVersion.current()`, bundled `com.google.protobuf:0.10.1` + auto `protoc:4.36.2` hook.
  - `io.github.gsswain.starters.spring-boot-app`: Java 25 toolchain, Spring Boot `4.1.3` (`boot.buildInfo()`), single-version BOM auto-import across all configurations, optional `autoAddCore = true`, bundled Protobuf plugin hook.
- Write full Gradle TestKit functional tests (`SpringBootAppPluginFunctionalTest`, `JavaLibraryPluginFunctionalTest`, `QualityPluginFunctionalTest`) verifying zero-version consumer onboarding, `--configuration-cache`, and threshold failure modes.
- **Wave 2 Gate:** `./gradlew -p convention-plugins build check` passes 100% of TestKit tests (including single-version consumer proof, JaCoCo fail/pass, PITest fail/pass on JUnit 6, Spotless fail/pass, CycloneDX SBOM generation).

### Wave 3: Core Starter (`starter-core` & `starter-core-test`)
- Implement `starters/starter-core` (`springboot-starter-core`):
  - `GsswainCoreProperties` (`gsswain.core.*` record), `GsswainCoreEnvironmentPostProcessor` (`META-INF/spring.factories` setting lowest-precedence Virtual Threads, Actuator `health,info,prometheus` + probes, W3C tracing, and GCP JSON log config), `GsswainCoreAutoConfiguration` (`AutoConfiguration.imports`), `GcpCloudLoggingJsonProvider` + `GcpSeverityMapper` (`logstash-logback-encoder:9.0` + Jackson 3 `tools.jackson.core.JsonGenerator`), `logback-gcp-json.xml` & `logback-console.xml`, `CommonMetricsTagsCustomizer`.
- Implement `starters/starter-core-test` (`springboot-starter-core-test`):
  - `LogCaptureExtension` + `CapturedLogRecord`, `TracingTestSupport` (in-memory OTel `SpanExporter` + W3C `traceparent` helpers), `TestcontainersDefaults` (TC 2.0.5), `CoreArchRules` (`archunit-junit6`).
- **Wave 3 Gate:** `./gradlew :starters:starter-core:qualityCheck :starters:starter-core-test:qualityCheck` passes (`spotlessCheck`, `test`, `archTest` proving zero WebMVC/WebFlux/Jackson 2/GCP SDK deps, `jacocoTestCoverageVerification` >=80%/70%, `pitest` >=60%, `cyclonedxBom`).

### Wave 4: All 7 Domain Starters + Companion `*-test` Starters (Parallel Execution)
Once Wave 3 passes, all 7 starter pairs run in parallel across isolated directories:
- **4A — Web Tier (`starter-web`, `starter-webflux`, `starter-webclient` + `*-test`):**
  - `starter-web`: `spring-boot-starter-webmvc`, HTTP/2 (`h2c` + ALPN), `ProtobufHttpMessageConverter`, RFC 7807 `ProblemDetail` + `traceId`, strict WebFlux isolation; `starter-web-test`: `ProtobufMockMvcSupport`, `ProblemDetailResultMatchers`, `@WebIntegrationTest`.
  - `starter-webflux`: `spring-boot-starter-webflux` (Reactor Netty), HTTP/2 + `maxConcurrentStreams`, `OffloadingProtobufDecoder`/`Encoder` (`64KB` offload to `boundedElastic`, safe `DataBuffer` release, `PARANOID` leak check), `BinarySafeMediaTypes`, Reactor auto context propagation, RFC 7807 reactive handlers, strict Servlet/WebMVC isolation; `starter-webflux-test`: `ProtobufWebTestClientSupport`, `ProblemDetailWebTestClientAssertions`, `ReactiveContextPropagationAssertions`, `@WebFluxIntegrationTest`.
  - `starter-webclient`: dual `WebClient` (Reactor Netty HTTP/2) & `RestClient` (JDK 25 `HttpClient` HTTP/2) via modular Boot 4 customizers, `GsswainHttpClientFactory`, Protobuf codecs, W3C `traceparent` observation, `gsswain.webclient.*` timeouts/pools, zero server bleed; `starter-webclient-test`: `WireMockTestContainer` (`wiremock/wiremock:3.13.2` + `wiremock-jetty12`), `@EnableWireMockContainer`, `ProtobufWireMockSupport`.
- **4B — GCP Messaging & Spanner (`starter-pubsub`, `starter-spanner` + `*-test`):**
  - `starter-pubsub`: Spring Cloud GCP `8.3.1` Pub/Sub defaults, W3C trace attributes (`PubSubTraceContextPropagator`, `TracedPubSubPublisher`, `TracedPubSubMessageHandler`), Jackson 3 & Protobuf serializers, `PubSubHealthIndicator`; `starter-pubsub-test`: `PubSubEmulatorContainer` (`org.testcontainers.gcloud`), `PubSubEmulatorBootstrapper`, `@EnablePubSubEmulatorTest`.
  - `starter-spanner`: Spring Cloud GCP `8.3.1` Spanner session pool/timeout defaults, OTel query/tx tracing (PII-safe), `SpannerHealthIndicator`; `starter-spanner-test`: `SpannerEmulatorContainer`, `SpannerEmulatorBootstrapper`, `SpannerDdlScriptParser` (`classpath*:db/spanner/*.sql`), `@EnableSpannerEmulatorTest`.
- **4C — GCP Data (`starter-postgres`, `starter-redis` + `*-test`):**
  - `starter-postgres`: `spring-cloud-gcp-starter-cloud-sql-postgresql`, HikariCP + PostgreSQL `statement_timeout`/`lock_timeout` defaults, Flyway defaults, `datasource-micrometer-spring-boot:2.3.0` + Hikari metrics (no R2DBC in V1); `starter-postgres-test`: `PostgreSQLContainer` (`org.testcontainers.postgresql`) via `@ServiceConnection`, `DisableCloudSqlEnvironmentPostProcessor`, `@EnablePostgresTest`.
  - `starter-redis`: Spring Data Redis + Lettuce timeouts, Memorystore TLS CA PEM & optional GCP IAM `RedisCredentialsProvider`, Jackson 3 (`tools.jackson.*`) & Protobuf `RedisSerializer`, Lettuce Micrometer/OTel observability; `starter-redis-test`: `GenericContainer("redis:7-alpine")` via `@ServiceConnection(name = "redis")`, `RedisTestHelper`, `@EnableRedisTest`.
- **Wave 4 Gate:** `./gradlew :starters:starter-web:qualityCheck ...` across all 16 starter projects (unit, Testcontainers integration against real Docker 29.9.3, Pact contract where applicable, ArchUnit isolation, JaCoCo >=80%/70%, PITest >=60%, Spotless, CycloneDX) + re-run `:platform:bom:check` verifying all 16 starters appear in the generated BOM POM.

### Wave 5: Sample Apps, CI/CD, Dependabot Auto-Release & Documentation
- **5A — Sample Applications (`samples/sample-mvc-app`, `samples/sample-webflux-app`):**
  - Both apply ONLY `id("io.github.gsswain.starters.spring-boot-app")` (+ unversioned `id("com.google.protobuf")`) and declare ZERO versions on all `springboot-starter-*` and `*-test` dependencies.
  - `sample-mvc-app` (Order Service): MVC + Virtual Threads + HTTP/2 + JSON & `order.proto` Protobuf + Postgres/Flyway + Redis + Pub/Sub + `RestClient` (WireMock) + Pact consumer (`junit5`) & provider (`spring7`) + ArchUnit + full Testcontainers E2E.
  - `sample-webflux-app` (Event Ledger Service): WebFlux/Netty + HTTP/2 + JSON & `event.proto` Protobuf + Spanner (`db/spanner/01-schema.sql`) + Pub/Sub + `WebClient` (WireMock) + Reactor OTel/MDC trace propagation E2E + Pact consumer & provider + ArchUnit.
- **5B — CI, Release Pipeline & Docs:**
  - `.github/workflows/ci.yml` (`build-and-verify`, `integration-tests`, `mutation-tests`, `security-and-sbom`, `consumer-smoke-test`, single `ci-gate`), `.github/dependabot.yml`, `.github/workflows/dependabot-auto-merge.yml` (GitHub App token), `.github/workflows/release.yml` (staged publish: BOM -> Catalog -> Convention Plugins -> 16 Starters with `-PreleaseVersion`), `.github/scripts/compute-next-version.sh`, `.github/scripts/verify-consumer-smoke.sh`.
  - Documentation: root `README.md`, `docs/{architecture,consumer-guide,testing-and-quality,release-and-dependabot}.md`, plus module READMEs for `platform/*`, `convention-plugins`, and all 16 starters.
- **Wave 5 Final Gate (Full Monorepo Verification):**
  1. `./gradlew qualityCheck` passes across every module in the monorepo (all 20 subprojects + `convention-plugins`).
  2. Dry-run atomic publish to `mavenLocal` with `-PreleaseVersion=0.1.0-test` + run `.github/scripts/verify-consumer-smoke.sh` proving an external standalone Gradle project compiles and tests with a **single version string**.
  3. Test `.github/scripts/compute-next-version.sh --dry-run` across patch/minor/major/initial (`0.1.0`) scenarios.

---

## 3. Key Technical Risks & Mitigations

| Risk | Likelihood | Mitigation |
|---|---|---|
| **Spring Boot 4.1.3 relocated internal packages** (e.g., `MeterRegistryCustomizer`, `HealthIndicator`, `WebClientCustomizer`, `RestClientCustomizer`, `@AutoConfigureMockMvc`, `@AutoConfigureTestDatabase`) | High | Verify exact Boot `4.1.3` FQCNs during Wave 3/4 compilation via Gradle `compileJava` + `javap` on resolved JARs; never guess Boot 3 `actuate`/`autoconfigure` package paths. |
| **`protobuf-java` 4.36.2 vs GCP `libraries-bom` conflict** | Medium | Run `:platform:bom:check` dependency resolution test in Wave 1 and inspect `dependencyInsight --dependency protobuf-java`; align `libs.versions.toml` if GCP 8.3.1 pins a specific `4.3x.x` patch that diverges in runtime gRPC internals. |
| **PITest `1.19.0` / `1.30.2` + JUnit 6 launcher mismatch** | Medium | Pin `pitest-junit5-plugin:1.2.3`, `testPlugin = "junit5"`, `useClasspathFile = true`, and explicit `junit-platform-launcher` alignment in `QualityConventionPlugin`; prove with a real JUnit 6 failing/passing mutant TestKit test in Wave 2 before any starter is written. |
| **Jackson 3 (`tools.jackson.*`) vs Jackson 2 (`com.fasterxml.jackson.*`) bleed** | Medium | Enforce ArchUnit rule in `CoreArchRules` forbidding `com.fasterxml.jackson.databind..` in all starter and sample code; verify `logstash-logback-encoder:9.0` streaming methods (`JsonGenerator` / `JsonWritingUtils`). |
| **Testcontainers 2.0.5 API/image pull times on Apple Silicon (arm64)** | Medium | Docker `29.9.3` is native aarch64; confirm `gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators`, `gcr.io/cloud-spanner-emulator/emulator:1.5.29`, `postgres:17-alpine`, `redis:7-alpine`, `wiremock/wiremock:3.13.2` start cleanly in Wave 4 integration tests. |
| **Gradle 9.9.2 Configuration Cache regressions** | Medium | Author convention plugins with `Provider`/`Property` APIs and `TrivyScanTask` as a proper `DefaultTask` (no `project` captures in execution phase); verify `--configuration-cache` inside Wave 2 TestKit tests. |
| **In-monorepo vs external consumer BOM resolution mismatch** | Medium | Use `dependencySubstitution` in root `settings.gradle.kts` for local monorepo development AND verify external resolution from `mavenLocal` via `verify-consumer-smoke.sh` (without `includeBuild`) in Wave 5. |

---

## 4. Verification Checkpoints

- **Checkpoint 1 (End of Wave 1):** BOM POM + Catalog TOML generated & verified; zero dependency conflicts across Boot `4.1.3` + Cloud `2025.1.x` + GCP `8.3.1` + Testcontainers `2.0.5`.
- **Checkpoint 2 (End of Wave 2):** `convention-plugins` TestKit suite passes 100%, proving single-version consumer BOM auto-import, JUnit 6 test suites, Spotless, JaCoCo 80%/70%, PITest 60%, CycloneDX SBOM, and `--configuration-cache`.
- **Checkpoint 3 (End of Wave 3):** `starter-core` & `starter-core-test` pass full `qualityCheck` (GCP JSON logging, OTel W3C tracing, Virtual Threads, Actuator probes, stack-agnostic ArchUnit rule).
- **Checkpoint 4 (End of Wave 4):** All 14 domain starter/test-starter modules pass `qualityCheck` including real Testcontainers integration tests, WebMVC/WebFlux isolation ArchUnit tests, JaCoCo, and PITest; BOM POM verified with all 16 starters.
- **Checkpoint 5 (End of Wave 5):** Both sample apps pass `qualityCheck` (including Pact consumer+provider & E2E Testcontainers); `verify-consumer-smoke.sh` passes against a fresh external project; `compute-next-version.sh` & workflow YAML validations pass.
