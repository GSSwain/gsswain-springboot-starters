# Consumer Onboarding Guide

This guide walks through adopting `gsswain-springboot-starters` in an external Spring Boot 4 application using a single platform version.

## 1. Authenticate to GitHub Packages

Published artifacts are hosted at `https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`.

Set your GitHub username and a token with `read:packages` scope either via environment variables or `~/.gradle/gradle.properties`:

```bash
export GITHUB_ACTOR="<your-github-username>"
export GITHUB_TOKEN="<your-github-token-with-read-packages>"
```

Or in `~/.gradle/gradle.properties`:

```properties
gpr.user=<your-github-username>
gpr.key=<your-github-token-with-read-packages>
```

## 2. Configure `settings.gradle.kts`

Add the GitHub Packages repository to both `pluginManagement` (to resolve `io.github.gsswain.starters.spring-boot-app`) and `dependencyResolutionManagement` (to resolve the BOM and starters):

```kotlin
pluginManagement {
    repositories {
        maven {
            name = "GitHubPackages"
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
            name = "GitHubPackages"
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

## 3. Apply the Single-Version Plugin in `build.gradle.kts`

### Spring WebMVC Microservice Recipe

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_1"
    id("com.google.protobuf") // optional, if compiling .proto files (protoc 4.36.2 auto-wired)
}

dependencies {
    // Zero versions on starters or managed Spring/GCP/Testcontainers dependencies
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

### Spring WebFlux Reactive Microservice Recipe

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_1"
    id("com.google.protobuf")
}

dependencies {
    implementation("io.github.gsswain.starters:gsswain-starter-webflux")
    implementation("io.github.gsswain.starters:gsswain-starter-spanner")
    implementation("io.github.gsswain.starters:gsswain-starter-pubsub")
    implementation("io.github.gsswain.starters:gsswain-starter-webclient")

    testImplementation("io.github.gsswain.starters:gsswain-starter-webflux-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-spanner-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-pubsub-test")
    testImplementation("io.github.gsswain.starters:gsswain-starter-webclient-test")
}
```

> **Note:** `gsswain-starter-core` is added automatically by `io.github.gsswain.starters.spring-boot-app`. To opt out (rare), configure `gsswainApp { autoAddCore.set(false) }`.

## 4. Optional: Use the Published Version Catalog

If you prefer type-safe `libs.*` accessors in `build.gradle.kts`, import `gsswain-starters-catalog` in `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
    versionCatalogs {
        create("starters") {
            from("io.github.gsswain.starters:gsswain-starters-catalog:spring-bootV4.1.3_26112026_1")
        }
    }
}
```

## 5. Configuration Property Reference (`gsswain.*`)

All starter properties have production-safe defaults and can be overridden in `application.yml` or environment variables:

| Prefix | Starter | Key Settings |
|---|---|---|
| `gsswain.core.*` | `starter-core` | `enabled`, `environment` (`local`), `logging.format` (`JSON` / `CONSOLE`), `logging.gcp-project-id`, `tracing.enabled`, `tracing.sampling-probability` |
| `gsswain.web.*` | `starter-web` | `enabled`, `http2.enabled`, `protobuf.*`, `problem-details.*` |
| `gsswain.webflux.*` | `starter-webflux` | `enabled`, `http2.*`, `protobuf.{enabled,max-in-memory-size,offload-threshold}`, `context-propagation.enabled`, `problem-details.*`, `logging.skip-binary-payloads` |
| `gsswain.webclient.*` | `starter-webclient` | `http2.{enabled,h2c-prior-knowledge}`, `timeouts.{connect,read,write,response}`, `pool.*`, `protobuf.*`, `observability.enabled`, `clients.<name>.*` |
| `gsswain.pubsub.*` | `starter-pubsub` | `enabled`, `serializer` (`JSON` / `PROTOBUF`), `tracing.{enabled,propagate-baggage}`, `publisher.*`, `subscriber.*`, `health.*` |
| `gsswain.spanner.*` | `starter-spanner` | `enabled`, `session-pool.*`, `timeouts.*`, `observability.{tracing-enabled,metrics-enabled,record-statement}`, `health.*` |
| `gsswain.postgres.*` | `starter-postgres` | `enabled`, `pool.*` (HikariCP defaults), `timeouts.{statement-timeout,lock-timeout}`, `flyway.*`, `observability.{metrics-enabled,tracing-enabled,include-parameter-values}` |
| `gsswain.redis.*` | `starter-redis` | `enabled`, `timeouts.{connect,command,shutdown}`, `tls.{enabled,ca-certificate,verify-peer}`, `auth.{mode,iam-username}`, `serializer.format` (`JSON` / `PROTOBUF` / `STRING`), `cache.*`, `observability.*` |

Test starters expose matching `gsswain.<module>.test.*` properties (e.g., `image`, `reuse`, `enabled`). See each starter's `README.md` for full property tables.

## 6. Upgrading the Starter Platform

To upgrade Spring Boot, Spring Cloud GCP, Testcontainers, and all starters atomically, bump **one single line** in `build.gradle.kts`:

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.4_03122026_1"
}
```

Then run `./gradlew qualityCheck` to verify compilation, formatting, tests, contracts, architecture rules, coverage, mutation score, and SBOM security checks.
