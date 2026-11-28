# Spec: Platform BOM & Version Catalog — V1

## Objective

Provide the monorepo's single authoritative dependency-management foundation via two published Gradle platform artifacts:

1. **`io.github.gsswain.starters:springboot-starters-bom`** (`platform/bom`): A Maven Bill of Materials (`java-platform`) that imports the curated upstream BOMs (Spring Boot, Spring Cloud, Spring Cloud GCP, Testcontainers) and constrains every internal starter (`springboot-starter-*`, `springboot-starter-*-test`) and non-BOM library to verified, compatible versions.
2. **`io.github.gsswain.starters:gsswain-starters-catalog`** (`platform/catalog`): A published Gradle Version Catalog (`version-catalog`) mirroring `gradle/libs.versions.toml` plus typed aliases for all `springboot-starter-*` modules for consumers who opt into Gradle catalog aliases alongside the `spring-boot-app` convention plugin.

Together with `convention-plugins`, `springboot-starters-bom` guarantees the **single-version consumer contract**: upgrading one version number in a downstream `build.gradle.kts` atomically upgrades Spring Boot, Spring Cloud GCP, all starters, and all test/quality libraries with zero version conflicts.

---

## Tech Stack

- **Build Tool:** Gradle `9.9.2` (Kotlin DSL) using core plugins `java-platform`, `version-catalog`, and `maven-publish`
- **Single Version Source of Truth:** Root `gradle/libs.versions.toml`
- **Managed Upstream BOMs (imported via `api(platform(...))`):**
  - `org.springframework.boot:spring-boot-dependencies:4.1.3`
  - `org.springframework.cloud:spring-cloud-dependencies:2025.1.2` (Oakwood release train for Boot `4.1.x`)
  - `com.google.cloud:spring-cloud-gcp-dependencies:8.3.1` (*Spring Framework on Google Cloud*)
  - `org.testcontainers:testcontainers-bom:2.0.5`
- **Explicitly Constrained Non-BOM & Aligned Libraries:**
  - `net.logstash.logback:logstash-logback-encoder:9.0` (Jackson 3 compatible)
  - `com.google.protobuf:protobuf-java:4.36.2` & `com.google.protobuf:protobuf-java-util:4.36.2` (verified against GCP `libraries-bom` alignment to prevent 3.x/4.x classpath conflicts)
  - `au.com.dius.pact.consumer:junit5:4.7.7` & `au.com.dius.pact.provider:spring7:4.7.7`
  - `com.tngtech.archunit:archunit-junit6:1.5.0`
  - `org.wiremock:wiremock-jetty12:3.13.2` (matches `starter-webclient-test` & avoids Testcontainers 1.x conflicts)
  - `net.ttddyy.observation:datasource-micrometer:2.3.0` & `net.ttddyy.observation:datasource-micrometer-spring-boot:2.3.0` (Spring Boot 4 `2.x` JDBC Micrometer/OTel observability used by `starter-postgres`)
  - All 16 internal starter artifacts (`springboot-starter-{core,web,webflux,webclient,pubsub,spanner,postgres,redis}` and their `-test` companions) constrained to `${project.version}`
- **Publishing Target:** GitHub Packages (`https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`)

---

## Commands

```bash
# Validate BOM POM and Version Catalog TOML generation
./gradlew :platform:bom:build :platform:catalog:build

# Inspect generated Maven BOM POM and Gradle Catalog TOML
./gradlew :platform:bom:generatePomFileForMavenPublication :platform:catalog:generateCatalogAsToml

# Run BOM & Catalog verification tests (resolution, zero-conflict, zero-version consumer TestKit check)
./gradlew :platform:bom:check :platform:catalog:check

# Publish locally for local consumer testing
./gradlew :platform:bom:publishToMavenLocal :platform:catalog:publishToMavenLocal

# Publish to GitHub Packages (CI release pipeline — stamps atomic version across BOM, Catalog, plugins & starters)
./gradlew :platform:bom:publish :platform:catalog:publish -PreleaseVersion=spring-bootV4.1.3_26112026_1
```

---

## Project Structure

```text
gradle/
└── libs.versions.toml                  # Single version source of truth for monorepo, BOM & catalog
platform/
├── bom/
│   ├── build.gradle.kts                # java-platform + maven-publish (springboot-starters-bom)
│   └── src/
│       └── test/
│           └── kotlin/
│               └── io/github/gsswain/starters/platform/
│                   └── BomVerificationTest.kt   # Verifies POM completeness & zero-conflict resolution
└── catalog/
    ├── build.gradle.kts                # version-catalog + maven-publish (gsswain-starters-catalog)
    └── src/
        └── test/
            └── kotlin/
                └── io/github/gsswain/starters/platform/
                    └── CatalogVerificationTest.kt # Verifies generated TOML & starter aliases
```

---

## Code Style

All build scripts use Gradle 9.9.2 Kotlin DSL, pull every version strictly from `libs` (`gradle/libs.versions.toml`), and avoid hardcoded version strings.

```kotlin
// platform/bom/build.gradle.kts
plugins {
    `java-platform`
    `maven-publish`
}

group = "io.github.gsswain.starters"
version = (findProperty("releaseVersion") as String?) ?: rootProject.version
description = "Unified Bill of Materials (BOM) for gsswain-springboot-starters"

javaPlatform {
    allowDependencies()
}

dependencies {
    // Upstream BOMs imported in strict precedence order
    api(platform(libs.spring.boot.dependencies))
    api(platform(libs.spring.cloud.dependencies))
    api(platform(libs.spring.cloud.gcp.dependencies))
    api(platform(libs.testcontainers.bom))

    constraints {
        // Internal runtime & test starters (always aligned to BOM version)
        api(project(":starters:starter-core"))
        api(project(":starters:starter-core-test"))
        api(project(":starters:starter-web"))
        api(project(":starters:starter-web-test"))
        api(project(":starters:starter-webflux"))
        api(project(":starters:starter-webflux-test"))
        api(project(":starters:starter-webclient"))
        api(project(":starters:starter-webclient-test"))
        api(project(":starters:starter-pubsub"))
        api(project(":starters:starter-pubsub-test"))
        api(project(":starters:starter-spanner"))
        api(project(":starters:starter-spanner-test"))
        api(project(":starters:starter-postgres"))
        api(project(":starters:starter-postgres-test"))
        api(project(":starters:starter-redis"))
        api(project(":starters:starter-redis-test"))

        // Curated non-BOM libraries
        api(libs.logstash.logback.encoder)
        api(libs.protobuf.java)
        api(libs.protobuf.java.util)
        api(libs.pact.consumer.junit5)
        api(libs.pact.provider.spring7)
        api(libs.archunit.junit6)
        api(libs.wiremock.jetty12)
        api(libs.datasource.micrometer)
        api(libs.datasource.micrometer.spring.boot)
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "springboot-starters-bom"
            from(components["javaPlatform"])
            pom {
                name.set("springboot-starters-bom")
                description.set(project.description)
                url.set("https://github.com/gsswain/gsswain-springboot-starters")
            }
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: findProperty("gpr.user") as String?
                password = System.getenv("GITHUB_TOKEN") ?: findProperty("gpr.key") as String?
            }
        }
    }
}
```

```kotlin
// platform/catalog/build.gradle.kts
plugins {
    `version-catalog`
    `maven-publish`
}

group = "io.github.gsswain.starters"
description = "Published Gradle Version Catalog for gsswain-springboot-starters"

catalog {
    versionCatalog {
        from(files("../../gradle/libs.versions.toml"))
        val startersVersion = version("gsswain-starters", project.version.toString())

        listOf(
            "core", "web", "webflux", "webclient",
            "pubsub", "spanner", "postgres", "redis"
        ).forEach { name ->
            library("springboot-starter-$name", "io.github.gsswain.starters", "springboot-starter-$name")
                .versionRef(startersVersion)
            library("springboot-starter-$name-test", "io.github.gsswain.starters", "springboot-starter-$name-test")
                .versionRef(startersVersion)
        }
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            artifactId = "gsswain-starters-catalog"
            from(components["versionCatalog"])
        }
    }
    repositories {
        maven {
            name = "GitHubPackages"
            url = uri("https://maven.pkg.github.com/gsswain/gsswain-springboot-starters")
            credentials {
                username = System.getenv("GITHUB_ACTOR") ?: findProperty("gpr.user") as String?
                password = System.getenv("GITHUB_TOKEN") ?: findProperty("gpr.key") as String?
            }
        }
    }
}
```

---

## Testing Strategy

1. **BOM POM Structural Verification:** A Gradle verification task / JUnit test parses `platform/bom/build/publications/maven/pom-default.xml` and asserts:
   - All 4 upstream BOMs appear in `<dependencyManagement>` with `<type>pom</type>` and `<scope>import</scope>`.
   - All 16 internal starter coordinates (`springboot-starter-*` and `springboot-starter-*-test`) appear with the exact current `${project.version}`.
   - Zero `SNAPSHOT` or empty version entries exist in release mode.
   - Zero legacy Jackson 2 (`com.fasterxml.jackson.databind`), JUnit 4 (`junit:junit`), or Testcontainers 1.x (`org.testcontainers:postgresql` without `testcontainers-` prefix) entries are declared in BOM constraints.
2. **Dependency Resolution & Conflict Verification:** A dedicated resolution check resolves a synthetic configuration importing `project(":platform:bom")` alongside every managed library (Spring Boot 4.1.3, Spring Cloud GCP 8.3.1, Protobuf 4.x, Testcontainers 2.0.5, Pact 4.7.7, ArchUnit 1.5.0) and asserts zero broken coordinates and consistent `protobuf-java` major version (`4.x`) across gRPC/GCP and starter dependencies.
3. **Catalog TOML Verification:** Parses `platform/catalog/build/version-catalog/libs.versions.toml` and verifies every `springboot-starter-*` and `springboot-starter-*-test` alias resolves to `io.github.gsswain.starters` with the current project version.
4. **Consumer Zero-Version Smoke Test (via `convention-plugins` TestKit):** Confirms a published local BOM allows a standalone consumer build to declare starters without versions.

---

## Boundaries

### Always
- Keep `gradle/libs.versions.toml` as the single source of truth for every third-party library and plugin version.
- Include every new runtime starter and its companion `*-test` starter in both `platform/bom` constraints and `platform/catalog` aliases in the same commit.
- Verify `protobuf-java` version compatibility against `com.google.cloud:libraries-bom` transitively pulled by `spring-cloud-gcp-dependencies:8.3.1`.
- Ensure BOM and Catalog resolve `version` from `-PreleaseVersion=<X.Y.Z>` (falling back to root `gradle.properties`) so BOM, Catalog, `convention-plugins`, `META-INF/springboot-starters-version.properties`, and all 16 starter JARs stamp and publish the exact same `<X.Y.Z>` atomically.

### Ask First
- Upgrading major/minor versions of Spring Boot (e.g., `4.1.x` -> `4.2.x` before Spring Cloud GCP certifies Paddington), Spring Cloud, Spring Cloud GCP, or Java LTS.
- Adding a new upstream BOM to `platform/bom` that overlaps coordinates managed by Spring Boot or Spring Cloud GCP.
- Changing publishing registries (e.g., adding Maven Central / GPG signing).

### Never
- Hardcode duplicate version strings in `platform/bom/build.gradle.kts` or subproject build files instead of referencing `gradle/libs.versions.toml`.
- Add legacy JUnit 4 (`junit:junit`), Jackson 2 (`com.fasterxml.jackson.databind`), or Testcontainers 1.x coordinates to the BOM.
- Publish a BOM with unresolved `project(...)` coordinates or `SNAPSHOT` upstream versions in a tagged release.

---

## Success Criteria

- [ ] `./gradlew :platform:bom:generatePomFileForMavenPublication` produces a valid Maven POM with all 4 upstream BOM imports, all 16 internal starter constraints, and all curated non-BOM constraints.
- [ ] `./gradlew :platform:catalog:generateCatalogAsToml` produces a valid Gradle TOML catalog including all 16 starter aliases.
- [ ] Zero unresolved artifacts or incompatible `protobuf-java` / Jackson / JUnit version conflicts when resolving all managed dependencies together.
- [ ] Publishing to `mavenLocal` and importing `platform("io.github.gsswain.starters:springboot-starters-bom:<version>")` in an external Gradle build resolves every starter and managed dependency with zero explicit versions.
- [ ] GitHub Packages Maven publication metadata (`groupId`, `artifactId`, `version`, repository URL) matches `io.github.gsswain.starters` and `https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`.

---

## Out of Scope (Deferred)

- Spring Boot 3.5.x BOM (OSS EOL June 30, 2026).
- Maven Central / Sonatype Central Portal publication and GPG artifact signing.
- Managed entries for V2 starters (R2DBC Postgres, gRPC, GraphQL, Kafka, Security).
- Automated Renovate config (Dependabot is used in V1 per `SPEC-ci-release-docs.md`).

---

## Open Questions

1. **Protobuf Constraint Alignment:** Confirm during Wave 1 implementation whether `spring-cloud-gcp-dependencies:8.3.1` (`libraries-bom`) already pins `protobuf-java` to `4.36.x` (or slightly earlier `4.3x.x`) — if GCP pins an earlier `4.3x.x`, prefer aligning with GCP's tested `protobuf-java` patch or explicitly verifying `4.36.2` against Spanner/PubSub gRPC stubs in integration tests.
2. **Spring Cloud Oakwood Patch Version:** Confirm the exact latest `2025.1.x` patch (`2025.1.2` or newer) on Maven Central at implementation time.
