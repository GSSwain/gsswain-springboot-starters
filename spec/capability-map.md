# Capability Map: `gsswain-springboot-starters` — V1

## Overview

`gsswain-springboot-starters` is a Gradle multi-project monorepo (`https://github.com/gsswain/gsswain-springboot-starters`, public) providing opinionated, production-ready Spring Boot 4 starters, paired Testcontainers `*-test` starters, a unified BOM and Gradle Version Catalog, and Gradle convention plugins published to **GitHub Packages** (`https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`).

- **Group ID & Base Package:** `io.github.gsswain.starters`
- **Single-Version Consumer Contract:** Downstream Spring Boot applications apply **one plugin at one version**:
  ```kotlin
  plugins {
      id("io.github.gsswain.starters.spring-boot-app") version "<X.Y.Z>"
  }
  ```
  The plugin automatically imports `platform("io.github.gsswain.starters:springboot-starters-bom:<X.Y.Z>")` using its own embedded version, so consumers declare **zero version numbers** on any `springboot-starter-*`, `springboot-starter-*-test`, or managed third-party dependency.

---

## Verified Technology Baseline (November 2026)

| Component | Version | Notes |
|---|---|---|
| **Java LTS** | `25` (Gradle Toolchain) | JEP 491 resolves Virtual Thread `synchronized` pinning; fallback property `springboot.javaVersion=21` supported if local JDK differs |
| **Gradle** | `9.9.2` (Kotlin DSL) | Minimum `9.1.0` for Java 25; `9.9.2` adds Kotlin DSL incremental compilation & JUnit Platform non-method filtering for ArchUnit |
| **Spring Boot** | `4.1.3` | Spring Framework 7, Jakarta EE 11, modularized starters (`spring-boot-starter-webmvc`), **Jackson 3** (`tools.jackson.*`), **JUnit 6** |
| **Spring Cloud** | `2025.1.x` (Oakwood) | Certified for Spring Boot `4.1.x` (`2025.1.2+`) |
| **Spring Cloud GCP** | `8.3.1` | `com.google.cloud:spring-cloud-gcp-dependencies` (*Spring Framework on Google Cloud*) |
| **Structured Logging** | `logstash-logback-encoder` `9.0` | Mandatory `9.0+` for Jackson 3 (`tools.jackson.*`) compatibility |
| **Protobuf** | `protobuf-java` `4.36.2` (aligned with GCP BOM) + `com.google.protobuf` plugin `0.10.1` | Aligned `protoc` & runtime to avoid 3.x/4.x clashes with GCP `libraries-bom` |
| **Testcontainers** | `2.0.5` | JUnit 4 removed; `testcontainers-*` artifact prefixes & relocated packages (`org.testcontainers.postgresql.*`, `org.testcontainers.gcloud.*`) |
| **Contract Testing** | Pact JVM `4.7.7` | Consumer: `au.com.dius.pact.consumer:junit5`; Provider: `au.com.dius.pact.provider:spring7` |
| **Mutation Testing** | `info.solidsoft.pitest` `1.19.0` + PIT `1.30.2` + `pitest-junit5-plugin` `1.2.3` | Gradle 9 & JUnit 6 Platform Launcher compatible |
| **Architecture Testing** | ArchUnit `1.5.0` | Uses `com.tngtech.archunit:archunit-junit6` (Java 25 bytecode + JUnit 6) |
| **Formatting** | Spotless `8.12.0` | Google Java Format + Gradle Kotlin DSL formatting |
| **Code Coverage** | JaCoCo `0.8.16` | Full Java 25 bytecode support (`>= 80%` line / `>= 70%` branch) |
| **SBOM & Vulnerability Scan** | CycloneDX `3.6.1` (`org.cyclonedx.bom`) + Trivy `v0.76.2` | Build-time CycloneDX SBOM + fast Trivy filesystem/SBOM vulnerability gate |

---

## 12-Module Capability Map & Build Order

| # | Wave | Capability / Module | Directory | Published Artifact(s) | Spec File | Direct Dependencies | Summary |
|---|---|---|---|---|---|---|---|
| 1 | Wave 1 | **Platform BOM & Catalog** | `platform/bom`, `platform/catalog` | `springboot-starters-bom`, `gsswain-starters-catalog` | `spec/SPEC-platform-bom.md` | None (root `gradle/libs.versions.toml`) | Single version source of truth importing Boot 4.1.3, Cloud 2025.1.x, GCP 8.3.1, Testcontainers 2.0.5 BOMs + all internal starter constraints |
| 2 | Wave 2 | **Convention Plugins** | `convention-plugins` | `springboot-starters-convention-plugins` | `spec/SPEC-convention-plugins.md` | `platform-bom` (coordinates/version) | Publishes `java-library`, `spring-boot-app` (single-version BOM auto-import), and `quality` (test suites, Spotless, JaCoCo, PITest, ArchUnit, CycloneDX, Trivy) |
| 3 | Wave 3 | **Starter Core** | `starters/starter-core`, `starters/starter-core-test` | `springboot-starter-core`, `springboot-starter-core-test` | `spec/SPEC-starter-core.md` | `platform-bom`, `convention-plugins` | GCP Cloud Logging JSON, `spring-boot-starter-opentelemetry` + W3C tracing, Actuator/Prometheus probes, Virtual Threads on by default, base test helpers & ArchUnit rules |
| 4 | Wave 4 | **Starter Web (MVC)** | `starters/starter-web`, `starters/starter-web-test` | `springboot-starter-web`, `springboot-starter-web-test` | `spec/SPEC-starter-web.md` | `starter-core` | Spring MVC (`spring-boot-starter-webmvc`), HTTP/2 (h2c + ALPN) by default, `ProtobufHttpMessageConverter`, RFC 7807 `ProblemDetail`, MockMvc Protobuf test helpers |
| 5 | Wave 4 | **Starter WebFlux** | `starters/starter-webflux`, `starters/starter-webflux-test` | `springboot-starter-webflux`, `springboot-starter-webflux-test` | `spec/SPEC-starter-webflux.md` | `starter-core` | Reactive WebFlux on Reactor Netty, HTTP/2 by default, reactive `ProtobufEncoder`/`ProtobufDecoder`, Reactor context propagation, `WebTestClient` Protobuf helpers |
| 6 | Wave 4 | **Starter WebClient** | `starters/starter-webclient`, `starters/starter-webclient-test` | `springboot-starter-webclient`, `springboot-starter-webclient-test` | `spec/SPEC-starter-webclient.md` | `starter-core` | Reactive `WebClient` & blocking `RestClient` with HTTP/2, Protobuf codecs, W3C trace propagation, timeouts (`gsswain.webclient.*`), WireMock Testcontainers helper |
| 7 | Wave 4 | **Starter Pub/Sub** | `starters/starter-pubsub`, `starters/starter-pubsub-test` | `springboot-starter-pubsub`, `springboot-starter-pubsub-test` | `spec/SPEC-starter-pubsub.md` | `starter-core` | Spring Cloud GCP Pub/Sub defaults, W3C trace attributes, Protobuf/JSON payload helpers, Actuator health, `PubSubEmulatorContainer` test auto-wiring |
| 8 | Wave 4 | **Starter Spanner** | `starters/starter-spanner`, `starters/starter-spanner-test` | `springboot-starter-spanner`, `springboot-starter-spanner-test` | `spec/SPEC-starter-spanner.md` | `starter-core` | Spring Cloud GCP Spanner defaults, session pool & timeouts, OTel query tracing, Actuator health, `SpannerEmulatorContainer` + DDL bootstrapper |
| 9 | Wave 4 | **Starter Postgres (Cloud SQL)** | `starters/starter-postgres`, `starters/starter-postgres-test` | `springboot-starter-postgres`, `springboot-starter-postgres-test` | `spec/SPEC-starter-postgres.md` | `starter-core` | Cloud SQL Postgres Socket Factory + HikariCP defaults + Flyway + Micrometer JDBC/Hikari metrics, Testcontainers `PostgreSQLContainer` `@ServiceConnection` auto-wiring |
| 10 | Wave 4 | **Starter Redis (Memorystore)** | `starters/starter-redis`, `starters/starter-redis-test` | `springboot-starter-redis`, `springboot-starter-redis-test` | `spec/SPEC-starter-redis.md` | `starter-core` | Spring Data Redis + Lettuce defaults (TLS/IAM/AUTH, timeouts, Jackson 3 / Protobuf serializers, OTel metrics/tracing), Testcontainers Redis `@ServiceConnection` |
| 11 | Wave 5 | **Sample Apps** | `samples/sample-mvc-app`, `samples/sample-webflux-app` | *(Not published)* | `spec/SPEC-sample-apps.md` | All starters + `convention-plugins` | End-to-end single-version consumer proofs exercising MVC+Postgres+Redis+Pub/Sub+WebClient and WebFlux+Spanner+Pub/Sub+WebClient across every quality gate |
| 12 | Wave 5 | **CI, Release & Docs** | `.github/`, `docs/`, `README.md` | *(Repo automation & docs)* | `spec/SPEC-ci-release-docs.md` | All modules | Full GitHub Actions CI, Dependabot grouped updates, automated Dependabot auto-merge + semantic bump + GitHub Packages release pipeline, architecture & consumer docs |

---

## Dependency Graph & Execution Waves

```mermaid
flowchart TD
    W1["Wave 1: platform-bom\n(springboot-starters-bom + catalog)"]
    W2["Wave 2: convention-plugins\n(java-library, spring-boot-app, quality)"]
    W3["Wave 3: starter-core\n(+ starter-core-test)"]

    W4_WEB["Wave 4: starter-web\n(+ starter-web-test)"]
    W4_FLUX["Wave 4: starter-webflux\n(+ starter-webflux-test)"]
    W4_CLIENT["Wave 4: starter-webclient\n(+ starter-webclient-test)"]
    W4_PUBSUB["Wave 4: starter-pubsub\n(+ starter-pubsub-test)"]
    W4_SPANNER["Wave 4: starter-spanner\n(+ starter-spanner-test)"]
    W4_PG["Wave 4: starter-postgres\n(+ starter-postgres-test)"]
    W4_REDIS["Wave 4: starter-redis\n(+ starter-redis-test)"]

    W5_SAMPLES["Wave 5: sample-apps\n(sample-mvc-app, sample-webflux-app)"]
    W5_CI["Wave 5: ci-release-docs\n(CI, Dependabot auto-release, Docs)"]

    W1 --> W2
    W2 --> W3
    W3 --> W4_WEB
    W3 --> W4_FLUX
    W3 --> W4_CLIENT
    W3 --> W4_PUBSUB
    W3 --> W4_SPANNER
    W3 --> W4_PG
    W3 --> W4_REDIS

    W4_WEB --> W5_SAMPLES
    W4_FLUX --> W5_SAMPLES
    W4_CLIENT --> W5_SAMPLES
    W4_PUBSUB --> W5_SAMPLES
    W4_SPANNER --> W5_SAMPLES
    W4_PG --> W5_SAMPLES
    W4_REDIS --> W5_SAMPLES

    W5_SAMPLES --> W5_CI
```

---

## Cross-Module Architecture Contracts

1. **Artifact & Package Naming**
   - Group ID: `io.github.gsswain.starters`
   - Artifact IDs: `springboot-starters-bom`, `gsswain-starters-catalog`, `springboot-starters-convention-plugins`, `springboot-starter-<name>`, `springboot-starter-<name>-test`.
   - Java base package per starter: `io.github.gsswain.starters.<name>` (with optional subpackages such as `.autoconfigure`, `.properties`, `.health`, `.serialization`, `.tracing`; test helpers under `io.github.gsswain.starters.<name>.test`).
2. **Configuration Property Prefix Registry**
   - `gsswain.core.*` — Logging format/GCP project ID, tracing defaults, virtual threads toggle (`starter-core`)
   - `gsswain.web.*` — MVC HTTP/2, Protobuf, RFC 7807 `ProblemDetail` (`starter-web`)
   - `gsswain.webflux.*` — WebFlux HTTP/2, Protobuf codec offloading, reactive error handling (`starter-webflux`)
   - `gsswain.webclient.*` — `WebClient`/`RestClient` timeouts, HTTP/2 mode, Protobuf (`starter-webclient`)
   - `gsswain.pubsub.*` — Pub/Sub tracing, serialization, emulator (`starter-pubsub`)
   - `gsswain.spanner.*` — Spanner session pools, timeouts, tracing (`starter-spanner`)
   - `gsswain.postgres.*` — Cloud SQL Postgres, HikariCP, Flyway (`starter-postgres`)
   - `gsswain.redis.*` — Memorystore Redis, Lettuce timeouts/TLS/IAM, serializers (`starter-redis`)
3. **Spring Boot 4 Starter Registration**
   - Auto-configurations MUST use `@AutoConfiguration` registered in `src/main/resources/META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports`.
   - Early-lifecycle `EnvironmentPostProcessor` implementations (when needed for low-precedence defaults) MUST be registered in `src/main/resources/META-INF/spring.factories` and use `addLast(...)` so consumer `application.yml` always overrides starter defaults.
   - All runtime starters MUST depend on modular Spring Boot 4 artifacts (e.g., `spring-boot-starter-webmvc`, not legacy `spring-boot-starter-web`), use Jackson 3 (`tools.jackson.*`), and keep WebMVC and WebFlux strictly isolated.
4. **Companion Test Starter Pairing**
   - Every runtime starter `springboot-starter-<name>` ships a paired `springboot-starter-<name>-test` built on `springboot-starter-core-test`, JUnit 6, and Testcontainers 2.0.5.
   - Testcontainers auto-configuration MUST use Spring Boot 4 `@ServiceConnection` or `DynamicPropertyRegistrar` with zero boilerplate required from consumers.
5. **Quality Gate Enforcement**
   - Every Java module applies `io.github.gsswain.starters.java-library` or `io.github.gsswain.starters.spring-boot-app` and must pass: Spotless (Google Java Format), `test`, `archTest` (`archunit-junit6`), `integrationTest` (Testcontainers), `contractTest` (Pact JVM where applicable), JaCoCo (`>= 80%` line / `>= 70%` branch), PITest (`>= 60%` mutation score), CycloneDX SBOM generation, and Trivy vulnerability scan.

---

## Deferred Backlog (V2+)

- Reactive Postgres via R2DBC (`starter-postgres-r2dbc`)
- Spring Boot 4.2.x / Spring Cloud 2026.0 (Paddington) upgrade once Spring Cloud GCP certifies 8.x/9.x against Paddington
- Additional starters: gRPC (`starter-grpc`), GraphQL (`starter-graphql`), Security/OAuth2 (`starter-security`), Kafka (`starter-kafka`)
- GraalVM Native Image / Spring AOT verification
- Publishing to Maven Central (Sonatype Central Portal) & Gradle Plugin Portal alongside GitHub Packages
