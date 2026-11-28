# Task Breakdown: `gsswain-springboot-starters` — V1

> Every task is discrete, ordered by wave, owns exclusive files (zero parallel overlap), and carries explicit **Acceptance** and **Verify** criteria.

---

## Wave 1: Root Scaffold, Version Catalog & Platform BOM *(Sequential Foundation)*

- [x] **T1.1: Initialize monorepo root Gradle 9.9.2 scaffold & `gradle/libs.versions.toml`**
  - **Owner:** `foundation-platform`
  - **Files:** `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, `.gitignore`, `gradle/wrapper/*`, `gradlew`, `gradlew.bat`, `gradle/libs.versions.toml`
  - **Acceptance:**
    - Gradle Wrapper pinned to `9.9.2`; `gradle.properties` sets `version=spring-bootV4.1.3_26112026_0-SNAPSHOT` and `group=io.github.gsswain.starters`; supports `-PreleaseVersion=spring-bootV<boot>_<ddMMYYYY>_<buildNumber>` override.
    - Root `settings.gradle.kts` includes `includeBuild("convention-plugins")` (guarded if present), conditionally includes all 20 subprojects (`:platform:bom`, `:platform:catalog`, 16 `:starters:*`, 2 `:samples:*`) when `build.gradle.kts` exists, and configures `dependencySubstitution` for local monorepo builds.
    - `gradle/libs.versions.toml` pins the full verified Nov 2026 baseline (Boot `4.1.3`, Cloud `2025.1.2`, GCP `8.3.1`, Testcontainers `2.0.5`, `logstash-logback-encoder` `9.0`, `protobuf-java` `4.36.2`, `protobuf` plugin `0.10.1`, Pact `4.7.7`, ArchUnit `1.5.0`, WireMock Jetty 12 `3.13.2`, `datasource-micrometer[:spring-boot]` `2.3.0`, Spotless `8.12.0`, JaCoCo `0.8.16`, PITest `1.19.0` / `1.30.2` / `pitest-junit5-plugin` `1.2.3`, CycloneDX `3.6.1`).
  - **Verify:** `./gradlew --version && ./gradlew projects`

- [x] **T1.2: Implement `platform/bom` (`springboot-starters-bom`) & `platform/catalog` (`gsswain-starters-catalog`) with verification tests**
  - **Owner:** `foundation-platform`
  - **Files:** `platform/bom/build.gradle.kts`, `platform/bom/src/test/kotlin/io/github/gsswain/starters/platform/BomVerificationTest.kt`, `platform/catalog/build.gradle.kts`, `platform/catalog/src/test/kotlin/io/github/gsswain/starters/platform/CatalogVerificationTest.kt`
  - **Acceptance:**
    - `platform/bom` imports all 4 upstream BOMs (`spring-boot-dependencies`, `spring-cloud-dependencies`, `spring-cloud-gcp-dependencies`, `testcontainers-bom`) and constrains all curated non-BOM libs + all 16 internal starters (dynamically or via published coords aligned to `project.version`).
    - `platform/catalog` publishes `libs.versions.toml` + all 16 `springboot-starter-*` / `springboot-starter-*-test` aliases.
    - Verification tests assert valid BOM POM, zero legacy Jackson 2 / JUnit 4 / TC 1.x constraints, zero `protobuf-java` resolution conflicts with GCP `libraries-bom`, valid Catalog TOML, and `-PreleaseVersion` stamping.
  - **Verify:** `./gradlew :platform:bom:build :platform:bom:check :platform:catalog:build :platform:catalog:check -PreleaseVersion=0.1.0-test`

---

## Wave 2: Convention Plugins (`convention-plugins`) *(Sequential — depends on Wave 1)*

- [x] **T2.1: Implement `convention-plugins` build & three published Gradle plugins**
  - **Owner:** `foundation-plugins`
  - **Files:** `convention-plugins/settings.gradle.kts`, `convention-plugins/build.gradle.kts`, `convention-plugins/src/main/kotlin/io/github/gsswain/starters/gradle/PluginVersion.kt`, `SpringBootQualityExtension.kt`, `SpringBootAppExtension.kt`, `QualityConventionPlugin.kt`, `JavaLibraryConventionPlugin.kt`, `SpringBootAppConventionPlugin.kt`, `TrivyScanTask.kt`
  - **Acceptance:**
    - `convention-plugins/settings.gradle.kts` sets `rootProject.name = "convention-plugins"` and imports `../gradle/libs.versions.toml`.
    - Resolves `version` from `-PreleaseVersion` (fallback `../gradle.properties`) and embeds `META-INF/springboot-starters-version.properties`.
    - `io.github.gsswain.starters.quality` wires JVM Test Suites (`test`, `integrationTest` & `contractTest` extending `testImplementation`/`testRuntimeOnly`, `archTest`) on JUnit 6 + `junit-platform-launcher`, Spotless `8.12.0` (Google Java Format), JaCoCo `0.8.16` (`>=80%` line / `>=70%` branch), PITest `1.19.0` + `1.30.2` + `pitest-junit5-plugin:1.2.3` (`>=60%`), CycloneDX `3.6.1` (`build/reports/sbom/bom.json`), Configuration-Cache-safe `trivyScan` (`v0.76.2`), Protobuf exclusions, and `check` vs `qualityCheck`.
    - `io.github.gsswain.starters.java-library` and `io.github.gsswain.starters.spring-boot-app` configure Java 25 toolchain (`-Pspringboot.javaVersion` fallback), auto-import `springboot-starters-bom:<pluginVersion>` across all configurations, bundle `com.google.protobuf:0.10.1` + auto `protoc:4.36.2`, and configure GitHub Packages publishing / Boot `buildInfo()`.
  - **Verify:** `./gradlew -p convention-plugins compileKotlin classes`

- [x] **T2.2: Write & pass Gradle TestKit functional test suite for `convention-plugins`**
  - **Owner:** `foundation-plugins`
  - **Files:** `convention-plugins/src/test/kotlin/io/github/gsswain/starters/gradle/SpringBootAppPluginFunctionalTest.kt`, `JavaLibraryPluginFunctionalTest.kt`, `QualityPluginFunctionalTest.kt`
  - **Acceptance:**
    - Proves single-version consumer builds resolve Spring Boot `4.1.3` + `springboot-starter-*` with ZERO version strings and pass `--configuration-cache`.
    - Proves `test`, `integrationTest`, `contractTest`, `archTest` run independently on JUnit 6 and `integrationTest` inherits `testImplementation`.
    - Proves Spotless, JaCoCo (80%/70%), PITest (60% on JUnit 6), CycloneDX (`build/reports/sbom/bom.json`), and `trivyScan` (`-Pspringboot.trivy.required=true`) pass/fail as specified.
  - **Verify:** `./gradlew :platform:bom:publishToMavenLocal && ./gradlew -p convention-plugins build check`

---

## Wave 3: Core Runtime & Test Foundation *(Sequential — depends on Wave 2)*

- [x] **T3.1: Implement `starters/starter-core` (`springboot-starter-core`)**
  - **Owner:** `core-starter`
  - **Files:** `starters/starter-core/**`
  - **Acceptance:**
    - `GsswainCoreProperties` (`gsswain.core.*`), `GsswainCoreEnvironmentPostProcessor` (`META-INF/spring.factories` setting lowest-precedence Virtual Threads, Actuator `health,info,prometheus` + k8s probes, W3C tracing, GCP JSON logging config), `GsswainCoreAutoConfiguration` (`AutoConfiguration.imports`), `GcpCloudLoggingJsonProvider` + `GcpSeverityMapper` (`logstash-logback-encoder:9.0` + Jackson 3 `tools.jackson.core.JsonGenerator`), `logback-gcp-json.xml`, `logback-console.xml`, `CommonMetricsTagsCustomizer`.
    - Unit (`ApplicationContextRunner`), ArchUnit (`archunit-junit6` proving zero WebMVC/WebFlux/Jackson 2/GCP SDK deps), JaCoCo >=80%/70%, PITest >=60%, Spotless all pass.
  - **Verify:** `./gradlew :starters:starter-core:qualityCheck`

- [x] **T3.2: Implement `starters/starter-core-test` (`springboot-starter-core-test`)**
  - **Owner:** `core-starter`
  - **Files:** `starters/starter-core-test/**`
  - **Acceptance:**
    - Provides `LogCaptureExtension` + `CapturedLogRecord`, `TracingTestSupport` (in-memory OTel `SpanExporter` + W3C `traceparent` parser/assertions), `TestcontainersDefaults` (TC 2.0.5), and `CoreArchRules` (`archunit-junit6`).
    - Self-tests pass unit, JaCoCo >=80%/70%, PITest >=60%, Spotless, CycloneDX.
  - **Verify:** `./gradlew :starters:starter-core-test:qualityCheck`

---

## Wave 4: Domain Starters & Companion `*-test` Starters *(Parallel — depends on Wave 3)*

- [x] **T4.1: Implement `starters/starter-web` & `starters/starter-web-test` [Parallel]**
  - **Owner:** `web-mvc-worker` (Wave 4A)
  - **Files:** `starters/starter-web/**`, `starters/starter-web-test/**`
  - **Acceptance:**
    - `WebStarterProperties` (`gsswain.web.*`), `WebDefaultsEnvironmentPostProcessor` (`server.http2.enabled=true`, `spring.mvc.problemdetails.enabled=true`), `WebProtobufAutoConfiguration` (`BinaryProtobufHttpMessageConverter` for `application/x-protobuf` & `application/protobuf` keeping Jackson 3 JSON default), `WebProblemDetailAutoConfiguration` + `GlobalWebExceptionHandler` (RFC 7807 + `traceId`, no stacktraces).
    - `starter-web-test`: `ProtobufMockMvcSupport`, `ProblemDetailResultMatchers`, `@WebIntegrationTest`.
    - Integration test verifies real Tomcat 11 HTTP/2 (`h2c` + TLS ALPN) & Protobuf round-trip; ArchUnit verifies zero WebFlux server deps; JaCoCo >=80%/70%, PITest >=60%.
  - **Verify:** `./gradlew :starters:starter-web:qualityCheck :starters:starter-web-test:qualityCheck`

- [x] **T4.2: Implement `starters/starter-webflux` & `starters/starter-webflux-test` [Parallel]**
  - **Owner:** `web-flux-worker` (Wave 4A)
  - **Files:** `starters/starter-webflux/**`, `starters/starter-webflux-test/**`
  - **Acceptance:**
    - `WebFluxStarterProperties` (`gsswain.webflux.*`), `WebFluxDefaultsEnvironmentPostProcessor` (`server.http2.enabled=true`, `spring.reactor.context-propagation=auto`, `spring.webflux.problemdetails.enabled=true`), `WebFluxNettyHttp2AutoConfiguration`, `WebFluxProtobufAutoConfiguration` (`OffloadingProtobufDecoder`/`Encoder` offloading >`64KB` to `boundedElastic` with safe `DataBuffer` release), `BinarySafeMediaTypes`, `WebFluxContextPropagationAutoConfiguration`, `WebFluxProblemDetailAutoConfiguration` (`GlobalReactiveExceptionHandler` + `FunctionalErrorWebExceptionHandler`).
    - `starter-webflux-test`: `ProtobufWebTestClientSupport`, `ProblemDetailWebTestClientAssertions`, `ReactiveContextPropagationAssertions`, `@WebFluxIntegrationTest`.
    - Integration tests verify Reactor Netty HTTP/2 (`h2c` + ALPN), Protobuf with Netty `PARANOID` leak detection, and OTel/MDC context propagation across `boundedElastic`; ArchUnit verifies zero Servlet/WebMVC/Tomcat deps; JaCoCo >=80%/70%, PITest >=60%.
  - **Verify:** `./gradlew :starters:starter-webflux:qualityCheck :starters:starter-webflux-test:qualityCheck`

- [x] **T4.3: Implement `starters/starter-webclient` & `starters/starter-webclient-test` [Parallel]**
  - **Owner:** `web-client-worker` (Wave 4A)
  - **Files:** `starters/starter-webclient/**`, `starters/starter-webclient-test/**`
  - **Acceptance:**
    - `WebClientStarterProperties` (`gsswain.webclient.*`), `ReactiveWebClientAutoConfiguration` (`WebClientCustomizer` on Reactor Netty HTTP/2), `BlockingRestClientAutoConfiguration` (`RestClientCustomizer` on JDK 25 `HttpClient` HTTP/2), `GsswainClientFactoryAutoConfiguration` + `GsswainHttpClientFactory`, Protobuf codecs, W3C `traceparent` observation, timeouts/pools.
    - `starter-webclient-test`: `WireMockTestContainer` (`wiremock/wiremock:3.13.2` + `wiremock-jetty12:3.13.2`), `@EnableWireMockContainer`, `WireMockContainerExtension`, `ProtobufWireMockSupport`.
    - Integration tests prove HTTP/2, Protobuf, W3C `traceparent`, and timeout enforcement against Testcontainers WireMock; Pact consumer contract test (`junit5`) passes; ArchUnit verifies zero Tomcat/Servlet/WebFlux-server bleed; JaCoCo >=80%/70%, PITest >=60%.
  - **Verify:** `./gradlew :starters:starter-webclient:qualityCheck :starters:starter-webclient-test:qualityCheck`

- [x] **T4.4: Implement `starters/starter-pubsub` & `starters/starter-pubsub-test` [Parallel]**
  - **Owner:** `gcp-pubsub-worker` (Wave 4B)
  - **Files:** `starters/starter-pubsub/**`, `starters/starter-pubsub-test/**`
  - **Acceptance:**
    - `PubSubStarterProperties` (`gsswain.pubsub.*`), `PubSubDefaultsEnvironmentPostProcessor`, `PubSubStarterAutoConfiguration`, `PubSubHealthIndicator`, Jackson 3 & Protobuf `PubSubPayloadSerializer`, `PubSubTraceContextPropagator`, `TracedPubSubPublisher`, `TracedPubSubMessageHandler`.
    - `starter-pubsub-test`: `PubSubTestProperties` (`gsswain.pubsub.test.*`), `PubSubTestcontainersAutoConfiguration` (`org.testcontainers.gcloud.PubSubEmulatorContainer`), `PubSubEmulatorContainerHolder`, `PubSubEmulatorBootstrapper`, `@EnablePubSubEmulatorTest`.
    - Testcontainers integration test proves publish/subscribe + W3C traceparent attribute round-trip + JSON/Protobuf codecs + health indicator; JaCoCo >=80%/70%, PITest >=60%.
  - **Verify:** `./gradlew :starters:starter-pubsub:qualityCheck :starters:starter-pubsub-test:qualityCheck`

- [x] **T4.5: Implement `starters/starter-spanner` & `starters/starter-spanner-test` [Parallel]**
  - **Owner:** `gcp-spanner-worker` (Wave 4B)
  - **Files:** `starters/starter-spanner/**`, `starters/starter-spanner-test/**`
  - **Acceptance:**
    - `SpannerStarterProperties` (`gsswain.spanner.*`), `SpannerStarterAutoConfiguration`, `SpannerOptionsConfiguration` (session pool & timeouts), `SpannerHealthIndicator` (`SELECT 1`), `SpannerObservationHelper` & `SpannerOpenTelemetryCustomizer` (PII-safe query tracing).
    - `starter-spanner-test`: `SpannerTestProperties` (`gsswain.spanner.test.*`, default `classpath*:db/spanner/*.sql`), `SpannerTestcontainersAutoConfiguration` (`org.testcontainers.gcloud.SpannerEmulatorContainer`), `SpannerEmulatorBootstrapper`, `SpannerDdlScriptParser`, `@EnableSpannerEmulatorTest`.
    - Testcontainers integration test proves emulator bootstrap, DDL execution, CRUD, tracing, and health check; JaCoCo >=80%/70%, PITest >=60%.
  - **Verify:** `./gradlew :starters:starter-spanner:qualityCheck :starters:starter-spanner-test:qualityCheck`

- [x] **T4.6: Implement `starters/starter-postgres` & `starters/starter-postgres-test` [Parallel]**
  - **Owner:** `gcp-postgres-worker` (Wave 4C)
  - **Files:** `starters/starter-postgres/**`, `starters/starter-postgres-test/**`
  - **Acceptance:**
    - `PostgresStarterProperties` (`gsswain.postgres.*`), `PostgresDefaultsEnvironmentPostProcessor`, `PostgresStarterAutoConfiguration`, `HikariDefaultsBeanPostProcessor` (pool + `statement_timeout`/`lock_timeout`), `PostgresObservabilityAutoConfiguration` (`datasource-micrometer-spring-boot:2.3.0` + Hikari metrics), Flyway defaults. Strictly JDBC (no R2DBC).
    - `starter-postgres-test`: `PostgresTestProperties` (`gsswain.postgres.test.*`), `PostgresTestcontainersAutoConfiguration` (`org.testcontainers.postgresql.PostgreSQLContainer` + `@ServiceConnection`), `DisableCloudSqlEnvironmentPostProcessor` (`spring.cloud.gcp.sql.enabled=false`), `@EnablePostgresTest`.
    - Testcontainers integration test proves Flyway migration, Hikari pool/timeout defaults, JDBC OTel spans/metrics, and disabled Cloud SQL Socket Factory; JaCoCo >=80%/70%, PITest >=60%.
  - **Verify:** `./gradlew :starters:starter-postgres:qualityCheck :starters:starter-postgres-test:qualityCheck`

- [x] **T4.7: Implement `starters/starter-redis` & `starters/starter-redis-test` [Parallel]**
  - **Owner:** `gcp-redis-worker` (Wave 4C)
  - **Files:** `starters/starter-redis/**`, `starters/starter-redis-test/**`
  - **Acceptance:**
    - `RedisStarterProperties` (`gsswain.redis.*`), `RedisDefaultsEnvironmentPostProcessor`, `RedisStarterAutoConfiguration`, `LettuceDefaultsCustomizer`, `MemorystoreSslOptionsFactory` (CA PEM), `GcpIamRedisCredentialsProvider`, `Jackson3RedisSerializer` (`tools.jackson.*`), `ProtobufRedisSerializer`, `LettuceObservabilityAutoConfiguration`.
    - `starter-redis-test`: `RedisTestProperties` (`gsswain.redis.test.*`), `RedisTestcontainersAutoConfiguration` (`GenericContainer("redis:7-alpine")` + `@ServiceConnection(name = "redis")`, disabling Memorystore TLS/IAM), `RedisTestHelper`, `@EnableRedisTest`.
    - Testcontainers integration test proves Jackson 3 & Protobuf round-trip, `CacheManager` key prefix/TTL, and Lettuce metrics/tracing; JaCoCo >=80%/70%, PITest >=60%.
  - **Verify:** `./gradlew :starters:starter-redis:qualityCheck :starters:starter-redis-test:qualityCheck`

- [x] **T4.8: Re-verify Platform BOM & Catalog completeness across all 16 starters**
  - **Owner:** `coordinator` / `foundation-platform`
  - **Files:** *(Verification only; update `platform/bom/build.gradle.kts` only if any constraint check flags a gap)*
  - **Acceptance:** Generated BOM POM & Catalog TOML list all 16 starters (`8` runtime + `8` `-test`) and pass all resolution/conflict checks.
  - **Verify:** `./gradlew :platform:bom:check :platform:catalog:check`

---

## Wave 5: Sample Apps, CI/CD, Automated Release & Documentation *(Parallel — depends on Wave 4)*

- [x] **T5.1: Implement `samples/sample-mvc-app` (Order Service) [Parallel]**
  - **Owner:** `samples-mvc-worker` (Wave 5A)
  - **Files:** `samples/sample-mvc-app/**`
  - **Acceptance:**
    - `build.gradle.kts` applies ONLY `id("io.github.gsswain.starters.spring-boot-app")` and unversioned `id("com.google.protobuf")` with ZERO versions on `springboot-starter-{web,postgres,redis,pubsub,webclient}` and their `-test` companions.
    - Exposes JSON + `order.proto` (`application/x-protobuf`) HTTP/2 endpoints, Flyway + Postgres repository, Redis cache, Pub/Sub event publisher, `RestClient` Inventory client, RFC 7807 `ProblemDetail`.
    - Passes unit tests, Testcontainers E2E (`@WebIntegrationTest`, Postgres, Redis, Pub/Sub, `@EnableWireMockContainer`), Pact consumer (`junit5`) & provider (`spring7`), ArchUnit (layers + no WebFlux server deps), JaCoCo >=80%/70%, PITest >=60%, Spotless, CycloneDX.
  - **Verify:** `./gradlew :samples:sample-mvc-app:qualityCheck`

- [x] **T5.2: Implement `samples/sample-webflux-app` (Event Ledger Service) [Parallel]**
  - **Owner:** `samples-webflux-worker` (Wave 5A)
  - **Files:** `samples/sample-webflux-app/**`
  - **Acceptance:**
    - `build.gradle.kts` applies ONLY `id("io.github.gsswain.starters.spring-boot-app")` and unversioned `id("com.google.protobuf")` with ZERO versions on `springboot-starter-{webflux,spanner,pubsub,webclient}` and their `-test` companions.
    - Exposes reactive `Mono`/`Flux` JSON + `event.proto` (`application/x-protobuf`) HTTP/2 endpoints, Spanner repository (`resources/db/spanner/01-schema.sql`), Pub/Sub publisher & subscriber, reactive `WebClient` Enrichment client.
    - Passes StepVerifier/WebFlux unit tests, Testcontainers E2E (Spanner, Pub/Sub, WireMock, HTTP/2, Protobuf, Reactor OTel/MDC trace propagation across `boundedElastic`), Pact consumer (`junit5`) & provider (`spring7`), ArchUnit (layers + no Servlet/WebMVC/Tomcat), JaCoCo >=80%/70%, PITest >=60%, Spotless, CycloneDX.
  - **Verify:** `./gradlew :samples:sample-webflux-app:qualityCheck`

- [x] **T5.3: Implement GitHub Actions CI, Dependabot, Auto-Merge, Release Pipeline & Scripts [Parallel]**
  - **Owner:** `delivery-worker` (Wave 5B)
  - **Files:** `.github/dependabot.yml`, `.github/workflows/ci.yml`, `.github/workflows/dependabot-auto-merge.yml`, `.github/workflows/release.yml`, `.github/scripts/compute-next-version.sh`, `.github/scripts/verify-consumer-smoke.sh`
  - **Acceptance:**
    - `ci.yml`: `build-and-verify`, `integration-tests`, `mutation-tests`, `security-and-sbom` (`build/reports/sbom/bom.json` + Trivy `v0.76.2` SARIF), `consumer-smoke-test`, and single `ci-gate` aggregator.
    - `dependabot.yml`: grouped Gradle & GitHub Actions updates.
    - `dependabot-auto-merge.yml`: defaults to `GITHUB_TOKEN` (optional `RELEASE_APP_ID` + `RELEASE_APP_PRIVATE_KEY`), auto-approve + `--auto --squash` for patch/minor; label & hold major updates.
    - `release.yml`: computes Boot-aligned version (`spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>`), tags `<version>`, executes staged GitHub Packages publish (`:platform:bom:publish`, `:platform:catalog:publish`, `-p convention-plugins publish`, all 16 `:starters:starter-*:publish`) with `-PreleaseVersion`, creates GitHub Release with attached SBOMs.
    - Scripts are executable (`chmod +x`), shell-clean, and pass dry-run / smoke verification.
  - **Verify:** `chmod +x .github/scripts/*.sh && bash -n .github/scripts/compute-next-version.sh .github/scripts/verify-consumer-smoke.sh && .github/scripts/compute-next-version.sh --dry-run`

- [x] **T5.4: Write Root, Architecture, Consumer, Testing, Release & Per-Module Documentation [Parallel]**
  - **Owner:** `delivery-worker` (Wave 5B)
  - **Files:** `README.md`, `docs/architecture.md`, `docs/consumer-guide.md`, `docs/testing-and-quality.md`, `docs/release-and-dependabot.md`, `platform/bom/README.md`, `platform/catalog/README.md`, `convention-plugins/README.md`, `starters/*/README.md` (16 starter READMEs)
  - **Acceptance:**
    - Root `README.md` provides copy-pasteable single-version onboarding, compatibility matrix, and full 12-module table.
    - `docs/*` cover architecture, GitHub Packages auth, `gsswain.*` property reference, test suites/quality gates, and Boot-aligned release / Dependabot automation.
    - Every starter and `*-test` starter has a uniform README documenting coordinates, properties, auto-configured beans, and test annotation usage.
  - **Verify:** Verify all markdown file links & zero stale version numbers (`3.5.x`, `4.0.x`, Jackson 2, JUnit 4, TC 1.x).

- [x] **T5.5: Final End-to-End Monorepo Verification & External Single-Version Consumer Smoke Test**
  - **Owner:** `verifier` (independent verification)
  - **Files:** *(Read-only verification + temporary smoke test directory outside repo)*
  - **Acceptance:**
    - Full monorepo `./gradlew qualityCheck` passes across all 20 subprojects and `./gradlew -p convention-plugins build check` passes.
    - Local atomic publish with `-PreleaseVersion=spring-bootV4.1.3_26112026_1` succeeds for BOM, Catalog, Convention Plugins, and all 16 starters.
    - `.github/scripts/verify-consumer-smoke.sh` passes on an isolated external project applying ONLY `id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_1"` with zero version numbers on starters.
  - **Verify:** `./gradlew -p convention-plugins build check && ./gradlew qualityCheck && ./gradlew -PreleaseVersion=spring-bootV4.1.3_26112026_1 :platform:bom:publishToMavenLocal :platform:catalog:publishToMavenLocal publishToMavenLocal && ./gradlew -p convention-plugins -PreleaseVersion=spring-bootV4.1.3_26112026_1 publishToMavenLocal && bash .github/scripts/verify-consumer-smoke.sh spring-bootV4.1.3_26112026_1`
