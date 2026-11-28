# `gsswain-springboot-starters`

Production-grade Spring Boot 4 starter platform, unified BOM, Gradle Version Catalog, and Convention Plugins for Google Cloud Platform (GCP) microservices.

## Single-Version Consumer Quickstart

Add GitHub Packages to `settings.gradle.kts`, apply **one** convention plugin with a single Spring Boot-aligned version, and declare starters with **zero version numbers**:

```kotlin
// settings.gradle.kts
pluginManagement {
    repositories {
        maven {
            url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: providers.gradleProperty("gpr.user").orNull
                password = System.getenv("GITHUB_TOKEN") ?: providers.gradleProperty("gpr.key").orNull
            }
        }
        gradlePluginPortal()
        mavenCentral()
    }
}

dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven {
            url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: providers.gradleProperty("gpr.user").orNull
                password = System.getenv("GITHUB_TOKEN") ?: providers.gradleProperty("gpr.key").orNull
            }
        }
        mavenCentral()
    }
}
```

```kotlin
// build.gradle.kts
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_1"
}

dependencies {
    // ZERO version numbers — gsswain-starter-core is added automatically,
    // and gsswain-starters-bom is auto-imported at the exact plugin version.
    implementation("io.github.gsswain.starters:gsswain-starter-web")
    implementation("io.github.gsswain.starters:gsswain-starter-postgres")
    implementation("io.github.gsswain.starters:gsswain-starter-redis")
    implementation("io.github.gsswain.starters:gsswain-starter-pubsub")
    implementation("io.github.gsswain.starters:gsswain-starter-webclient")

    testImplementation("io.github.gsswain.starters:gsswain-starter-web-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-postgres-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-redis-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-pubsub-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-webclient-test")
}
```

## Compatibility Matrix

| Component | Managed Version | Notes |
|---|---|---|
| Java LTS | `25` LTS | Virtual Threads enabled by default (`spring.threads.virtual.enabled=true`) |
| Gradle | `9.9.2` | Kotlin DSL, Configuration Cache enabled |
| Spring Boot | `4.1.3` | Spring Framework 7, Jakarta EE 11, Jackson 3 (`tools.jackson.*`), JUnit 6 |
| Spring Cloud | `2025.1.2` | Oakwood release train |
| Spring Cloud GCP | `8.3.1` | Pub/Sub, Cloud Spanner, Cloud SQL PostgreSQL |
| Structured Logging | `logstash-logback-encoder` `9.0` | GCP Cloud Logging JSON schema on Jackson 3 |
| Protobuf | `protobuf-java` `4.36.2` + plugin `0.10.1` | Aligned with GCP BOM; auto-configured `protoc` |
| Testcontainers | `2.0.5` | PostgreSQL, Redis, GCP Pub/Sub & Spanner emulators, WireMock |
| Pact JVM | `4.7.7` | Consumer `junit5` + Provider `spring7` |
| ArchUnit | `1.5.0` | `archunit-junit6` |
| Quality & Security | Spotless `8.12.0`, JaCoCo `0.8.16`, PITest `1.19.0`/`1.30.2`/`1.2.3`, CycloneDX `3.6.1`, Trivy `0.76.2` | Enforced by `io.github.gsswain.starters.quality` |

## Versioning Scheme

Published artifacts use a Spring Boot-aligned version format:

```text
spring-bootV<spring-boot-version>_<ddMMYYYY>_<buildNumber>
```

Example: `spring-bootV4.1.3_26112026_1` (Spring Boot `4.1.3`, UTC date `26/11/2026`, build `1`).

## Monorepo Modules

| Module | Artifact / Plugin ID | Purpose | Documentation |
|---|---|---|---|
| `platform/bom` | `io.github.gsswain.starters:gsswain-starters-bom` | Unified BOM importing Boot, Cloud, GCP, Testcontainers & curated libs | [BOM README](platform/bom/README.md) |
| `platform/catalog` | `io.github.gsswain.starters:gsswain-starters-catalog` | Published Gradle Version Catalog | [Catalog README](platform/catalog/README.md) |
| `convention-plugins` | `io.github.gsswain.starters.{spring-boot-app,java-library,quality}` | Single-version BOM auto-import & quality gates | [Convention Plugins README](convention-plugins/README.md) |
| `starters/starter-core` | `gsswain-starter-core` (+ `-test`) | GCP JSON logging, OTel tracing, Actuator probes, Virtual Threads | [Core](starters/starter-core/README.md) / [Test](starters/starter-core-test/README.md) |
| `starters/starter-web` | `gsswain-starter-web` (+ `-test`) | Spring WebMVC, HTTP/2, JSON + Protobuf, RFC 7807 `ProblemDetail` | [Web](starters/starter-web/README.md) / [Test](starters/starter-web-test/README.md) |
| `starters/starter-webflux` | `gsswain-starter-webflux` (+ `-test`) | Spring WebFlux (Netty), HTTP/2, reactive Protobuf, Reactor OTel/MDC | [WebFlux](starters/starter-webflux/README.md) / [Test](starters/starter-webflux-test/README.md) |
| `starters/starter-webclient` | `gsswain-starter-webclient` (+ `-test`) | HTTP/2 `WebClient` & `RestClient`, Protobuf, W3C tracing, WireMock | [WebClient](starters/starter-webclient/README.md) / [Test](starters/starter-webclient-test/README.md) |
| `starters/starter-pubsub` | `gsswain-starter-pubsub` (+ `-test`) | GCP Pub/Sub defaults, W3C trace attributes, JSON/Protobuf, emulator | [Pub/Sub](starters/starter-pubsub/README.md) / [Test](starters/starter-pubsub-test/README.md) |
| `starters/starter-spanner` | `gsswain-starter-spanner` (+ `-test`) | GCP Spanner session pool, timeouts, OTel tracing, emulator + DDL | [Spanner](starters/starter-spanner/README.md) / [Test](starters/starter-spanner-test/README.md) |
| `starters/starter-postgres` | `gsswain-starter-postgres` (+ `-test`) | Cloud SQL PostgreSQL (JDBC), HikariCP, Flyway, `datasource-micrometer` | [Postgres](starters/starter-postgres/README.md) / [Test](starters/starter-postgres-test/README.md) |
| `starters/starter-redis` | `gsswain-starter-redis` (+ `-test`) | Memorystore Redis (Lettuce), TLS/IAM, Jackson 3/Protobuf, Testcontainers | [Redis](starters/starter-redis/README.md) / [Test](starters/starter-redis-test/README.md) |
| `samples/sample-mvc-app` | Order Service (WebMVC) | Single-version MVC proof (`web`, `postgres`, `redis`, `pubsub`, `webclient`, HTTP/2, Protobuf, Pact, ArchUnit, PITest) | [Sample Specs](spec/SPEC-sample-apps.md) |
| `samples/sample-webflux-app` | Event Ledger Service (WebFlux) | Single-version Reactive proof (`webflux`, `spanner`, `pubsub`, `webclient`, HTTP/2, Protobuf, OTel/MDC, Pact, ArchUnit, PITest) | [Sample Specs](spec/SPEC-sample-apps.md) |

## Documentation

- [Architecture Guide](docs/architecture.md) — Modular Boot 4 design, single-version BOM auto-import, WebMVC vs WebFlux isolation, HTTP/2 & Protobuf, observability.
- [Consumer Onboarding Guide](docs/consumer-guide.md) — GitHub Packages authentication, starter recipes, `gsswain.*` property reference, upgrading.
- [Testing & Quality Guide](docs/testing-and-quality.md) — Test suites, Testcontainers `2.0.5`, Pact JVM `4.7.7`, ArchUnit `1.5.0`, JaCoCo, PITest, Spotless, Trivy.
- [Release & Dependabot Guide](docs/release-and-dependabot.md) — CI gates, Dependabot grouping & auto-merge, Boot-aligned automated releases to GitHub Packages.

## Local Build & Verification

```bash
# Fast local check (Spotless, unit tests, ArchUnit, JaCoCo >=80%/70%)
./gradlew check

# Full quality gate (adds integrationTest, contractTest, pitest >=60%, cyclonedxBom, trivyScan)
./gradlew qualityCheck

# Verify convention-plugins via Gradle TestKit
./gradlew -p convention-plugins build check
```
