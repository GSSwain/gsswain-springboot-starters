# `gsswain-starters-catalog` (`platform/catalog`)

Published Gradle Version Catalog exposing the monorepo's `gradle/libs.versions.toml` along with aliases for all 16 `gsswain-starter-*` runtime and `*-test` starter artifacts pinned to the release version.

## Coordinates & Usage

Import in a consumer's `settings.gradle.kts`:

```kotlin
dependencyResolutionManagement {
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
    versionCatalogs {
        create("starters") {
            from("io.github.gsswain.starters:gsswain-starters-catalog:spring-bootV4.1.3_26112026_1")
        }
    }
}
```

Then reference starters in `build.gradle.kts` with type-safe accessors:

```kotlin
dependencies {
    implementation(starters.gsswain.starter.web)
    implementation(starters.gsswain.starter.postgres)
    testImplementation(starters.gsswain.starter.web.test)
    testImplementation(starters.gsswain.starter.postgres.test)
}
```

## Exported Starter Aliases

- `gsswain-starter-core`, `gsswain-starter-core-test`
- `gsswain-starter-web`, `gsswain-starter-web-test`
- `gsswain-starter-webflux`, `gsswain-starter-webflux-test`
- `gsswain-starter-webclient`, `gsswain-starter-webclient-test`
- `gsswain-starter-pubsub`, `gsswain-starter-pubsub-test`
- `gsswain-starter-spanner`, `gsswain-starter-spanner-test`
- `gsswain-starter-postgres`, `gsswain-starter-postgres-test`
- `gsswain-starter-redis`, `gsswain-starter-redis-test`

## Verification

```bash
./gradlew :platform:catalog:check
```

`verifyCatalogToml` generates `build/version-catalog/libs.versions.toml` and asserts all 16 starter aliases and the stamped `gsswain-starters` release version are present.
