# Spec: Convention Plugins — V1

## Objective

Build and publish a self-contained Gradle 9.9.2 Kotlin DSL convention plugin bundle (`io.github.gsswain.starters:springboot-starters-convention-plugins`) that standardizes builds across both this monorepo (via `includeBuild("convention-plugins")`) and every downstream consumer repository.

It exposes three composable plugin IDs:
1. **`io.github.gsswain.starters.quality`** — Configures separate Gradle JVM Test Suites (`test`, `integrationTest`, `contractTest`, `archTest`), Spotless (Google Java Format), JaCoCo (`>= 80%` line / `>= 70%` branch), PITest (`>= 60%` mutation score on JUnit 6), CycloneDX SBOM generation, and Trivy vulnerability scanning.
2. **`io.github.gsswain.starters.java-library`** — Applies `java-library`, `maven-publish`, `io.github.gsswain.starters.quality`, Java 25 LTS toolchain, auto-imports `springboot-starters-bom` at the plugin's own version, and configures GitHub Packages publishing.
3. **`io.github.gsswain.starters.spring-boot-app`** — The **single-version consumer plugin**: applies `java`, Spring Boot Gradle Plugin (`4.1.3`), `io.github.gsswain.starters.quality`, Java 25 LTS toolchain, and **automatically imports `platform("io.github.gsswain.starters:springboot-starters-bom:<pluginVersion>")`** across all main, annotation-processor, and test-suite configurations so consumers declare **zero versions** on any starter or managed dependency.

---

## Tech Stack

- **Gradle:** `9.9.2` (`kotlin-dsl`, `java-gradle-plugin`, `jvm-test-suite`, `maven-publish`, Configuration Cache compatible)
- **JDK Toolchain:** Java `25` LTS (overridable via `-Pspringboot.javaVersion=21` for environments without JDK 25 installed)
- **Bundled / Applied Gradle Plugins (all pinned in `gradle/libs.versions.toml`):**
  - Spring Boot Gradle Plugin: `org.springframework.boot` `4.1.3`
  - Protobuf Gradle Plugin: `com.google.protobuf` `0.10.1` (bundled on the convention plugin classpath; when a consumer applies `id("com.google.protobuf")` with no version, the convention plugin auto-configures `protoc` artifact `com.google.protobuf:protoc:4.36.2` so Protobuf consumers keep the single-version guarantee)
  - Spotless: `com.diffplug.spotless` `8.12.0` (Google Java Format)
  - JaCoCo: `jacoco` core plugin configured with tool version `0.8.16`
  - PITest: `info.solidsoft.pitest` `1.19.0` + PIT core `1.30.2` + `pitest-junit5-plugin` `1.2.3`
  - CycloneDX: `org.cyclonedx.bom` `3.6.1`
- **Test & Security Tooling Wired by `quality`:**
  - JUnit 6 Platform (`junit-platform-launcher` explicitly aligned across all test suites)
  - Testcontainers `2.0.5` (in `integrationTest`)
  - Pact JVM `4.7.7` (`au.com.dius.pact.consumer:junit5`, `au.com.dius.pact.provider:spring7` in `contractTest`)
  - ArchUnit `1.5.0` (`com.tngtech.archunit:archunit-junit6` in `archTest`)
  - Trivy CLI `v0.76.2` invoked via a `trivyScan` Gradle task scanning the project / CycloneDX SBOM
- **Publishing Target:** GitHub Packages (`https://maven.pkg.github.com/gsswain/gsswain-springboot-starters`)

---

## Commands

```bash
# Build and run all Gradle TestKit functional tests for convention-plugins
./gradlew -p convention-plugins build check

# Verify Gradle 9 Configuration Cache compatibility inside TestKit
./gradlew -p convention-plugins test --info

# Publish convention plugins locally for testing external consumer builds
./gradlew -p convention-plugins publishToMavenLocal

# Consumer / monorepo quality tasks exposed by the plugins:
./gradlew spotlessCheck spotlessApply
./gradlew test archTest integrationTest contractTest
./gradlew jacocoTestReport jacocoTestCoverageVerification
./gradlew pitest
./gradlew cyclonedxBom trivyScan
./gradlew qualityCheck
```

---

## Project Structure

```text
convention-plugins/
├── settings.gradle.kts                                   # Sets rootProject.name = "convention-plugins" & shares root gradle/libs.versions.toml
├── build.gradle.kts                                      # kotlin-dsl, java-gradle-plugin, -PreleaseVersion resolution, version properties resource gen, publishing
├── src/
│   ├── main/
│   │   └── kotlin/
│   │       └── io/github/gsswain/starters/gradle/
│   │           ├── PluginVersion.kt                      # Reads embedded META-INF/springboot-starters-version.properties
│   │           ├── SpringBootQualityExtension.kt            # DSL: coverage/mutation thresholds, exclusions, trivy settings
│   │           ├── SpringBootAppExtension.kt                # DSL: autoAddCore (default true), javaVersion override
│   │           ├── QualityConventionPlugin.kt            # ID: io.github.gsswain.starters.quality
│   │           ├── JavaLibraryConventionPlugin.kt        # ID: io.github.gsswain.starters.java-library
│   │           ├── SpringBootAppConventionPlugin.kt      # ID: io.github.gsswain.starters.spring-boot-app
│   │           └── TrivyScanTask.kt                      # Configuration-cache-safe Exec task for Trivy CLI v0.76.2
│   └── test/
│       └── kotlin/
│           └── io/github/gsswain/starters/gradle/
│               ├── SpringBootAppPluginFunctionalTest.kt  # Single-version zero-dep-version consumer TestKit proof
│               ├── JavaLibraryPluginFunctionalTest.kt    # Library publishing & BOM import proof
│               └── QualityPluginFunctionalTest.kt        # Spotless, JaCoCo, PITest, ArchUnit, TestSuites, CycloneDX proof
```

---

## Code Style

Convention plugins are written as strongly typed Kotlin `Plugin<Project>` classes (registered via `gradlePlugin { plugins { ... } }`) for full Gradle 9 Configuration Cache compatibility and clean IDE navigation.

```kotlin
// convention-plugins/src/main/kotlin/io/github/gsswain/starters/gradle/SpringBootAppConventionPlugin.kt
package io.github.gsswain.starters.gradle

import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.jvm.toolchain.JavaLanguageVersion
import org.springframework.boot.gradle.dsl.SpringBootExtension

class SpringBootAppConventionPlugin : Plugin<Project> {

    override fun apply(project: Project) {
        project.pluginManager.apply("java")
        project.pluginManager.apply("org.springframework.boot")
        project.pluginManager.apply(QualityConventionPlugin::class.java)

        val extension = project.extensions.create("springbootApp", SpringBootAppExtension::class.java)
        extension.autoAddCore.convention(true)

        configureToolchain(project)
        configureBomAutoImport(project)
        configureSpringBootDefaults(project)

        project.afterEvaluate {
            if (extension.autoAddCore.get()) {
                project.dependencies.add(
                    "implementation",
                    "io.github.gsswain.starters:springboot-starter-core",
                )
            }
        }
    }

    private fun configureToolchain(project: Project) {
        val requestedJava = (project.findProperty("springboot.javaVersion") as String?)?.toIntOrNull() ?: 25
        project.extensions.configure(JavaPluginExtension::class.java) { java ->
            java.toolchain.languageVersion.set(JavaLanguageVersion.of(requestedJava))
        }
    }

    private fun configureBomAutoImport(project: Project) {
        val bomVersion = PluginVersion.current()
        val bomCoordinate = "io.github.gsswain.starters:springboot-starters-bom:$bomVersion"
        val bomPlatform = project.dependencies.platform(bomCoordinate)

        // Apply BOM across all compile, processor, and test-suite configurations
        listOf(
            "implementation",
            "annotationProcessor",
            "testImplementation",
            "testAnnotationProcessor",
            "integrationTestImplementation",
            "contractTestImplementation",
            "archTestImplementation",
        ).forEach { configName ->
            project.configurations.matching { it.name == configName }.configureEach {
                project.dependencies.add(configName, bomPlatform)
            }
        }
    }

    private fun configureSpringBootDefaults(project: Project) {
        project.extensions.configure(SpringBootExtension::class.java) { boot ->
            boot.buildInfo()
        }
    }
}
```

### Interface Contracts Exposed to All Modules & Consumers

1. **Embedded Version Property (`PluginVersion.current()`) & Atomic Release Versioning:** `convention-plugins/settings.gradle.kts` sets `rootProject.name = "convention-plugins"` (matching `:convention-plugins:publish` in CI). `convention-plugins/build.gradle.kts` resolves `version` from `-PreleaseVersion=<X.Y.Z>` (falling back to root `../gradle.properties`), generates `META-INF/springboot-starters-version.properties` containing `version=${project.version}`, and embeds it into the plugin JAR. At runtime, both `java-library` and `spring-boot-app` read this version to import `io.github.gsswain.starters:springboot-starters-bom:<version>`, stamping the exact same `<X.Y.Z>` across BOM, Catalog, convention plugins, and all 16 starters atomically. Inside the monorepo itself, Gradle dependency substitution maps `io.github.gsswain.starters:springboot-starters-bom` to `project(":platform:bom")` so local builds never require pre-publishing!
2. **Test Suites Contract (`io.github.gsswain.starters.quality`):**
   - `test` (`src/test/java`) — Fast unit tests (JUnit 6, no Docker).
   - `integrationTest` (`src/integrationTest/java`) — Testcontainers 2.0.5 integration tests; `integrationTestImplementation` extends `testImplementation` and `integrationTestRuntimeOnly` extends `testRuntimeOnly` (in addition to `main` output & runtime dependencies) so consumer `testImplementation("io.github.gsswain.starters:springboot-starter-*-test")` declarations work in `integrationTest` with zero duplicate dependency entries; runs after `test`.
   - `contractTest` (`src/contractTest/java`) — Pact JVM 4.7.7 consumer/provider contract tests (also extends `testImplementation`/`testRuntimeOnly`); runs after `test`.
   - `archTest` (`src/archTest/java`) — ArchUnit 1.5.0 (`archunit-junit6`) architecture tests; runs as part of `check`.
   - Every suite automatically configures `useJUnitPlatform()` and adds `junit-platform-launcher` on runtimeOnly to prevent JUnit 6 launcher mismatches.
   - **Bundled Protobuf Plugin Support:** Because `com.google.protobuf:protobuf-gradle-plugin:0.10.1` is bundled on the convention plugin classpath, consumers that use `.proto` schemas apply `id("com.google.protobuf")` with **zero version number**, and `spring-boot-app` / `java-library` react via `pluginManager.withPlugin("com.google.protobuf")` to pin `protoc` to `com.google.protobuf:protoc:4.36.2` automatically.
3. **Quality Threshold Defaults (`springbootQuality` extension):**
   - `lineCoverageMinimum` = `0.80` (80% via JaCoCo `0.8.16`)
   - `branchCoverageMinimum` = `0.70` (70% via JaCoCo `0.8.16`)
   - `mutationThreshold` = `60` (60% via PITest `1.19.0` / PIT `1.30.2` / `pitest-junit5-plugin` `1.2.3`)
   - `coverageExclusions` = default excludes generated Protobuf packages (`**/proto/**`, `**/*Proto.class`, `**/*OuterClass*.class`) and Spring Boot main application classes (`**/*Application.class`)
   - `pitestExcludedClasses` = mirrors generated Protobuf & `*Application` exclusions
   - `trivyFailOnSeverity` = `"HIGH,CRITICAL"`
   - `trivyRequired` = `false` locally by default (logs a clear warning if `trivy` binary is absent), `true` when `-Pspringboot.trivy.required=true` (enforced in CI)
4. **Task Lifecycle Contract:**
   - `./gradlew check` runs fast local verification: `spotlessCheck`, `test`, `archTest`, `jacocoTestReport`, `jacocoTestCoverageVerification`.
   - `./gradlew qualityCheck` runs the full release gate: `check` + `integrationTest` + `contractTest` + `pitest` + `cyclonedxBom` + `trivyScan`.

---

## Testing Strategy

All verification uses **Gradle TestKit** (`gradleTestKit()`) running real isolated Gradle 9.9.2 projects against a temporary local Maven repository containing the locally published BOM and plugins:

1. **Single-Version Consumer Proof (`SpringBootAppPluginFunctionalTest`):**
   - Creates a minimal consumer `build.gradle.kts` with ONLY `id("io.github.gsswain.starters.spring-boot-app") version "<version>"` and unversioned `implementation("io.github.gsswain.starters:springboot-starter-core")`.
   - Asserts `./gradlew dependencies --configuration runtimeClasspath` resolves Spring Boot `4.1.3` and `springboot-starter-core` with zero version declarations and passes `--configuration-cache`.
2. **Test Suite Isolation (`QualityPluginFunctionalTest`):**
   - Verifies `test`, `integrationTest`, `contractTest`, and `archTest` compile and run independently from their respective `src/<suite>/java` directories on JUnit 6.
3. **Quality Gate Enforcement (`QualityPluginFunctionalTest`):**
   - **Spotless:** Unformatted Java file fails `spotlessCheck`; `spotlessApply` fixes it and passes.
   - **JaCoCo:** Class with `< 80%` line or `< 70%` branch coverage fails `jacocoTestCoverageVerification`; covering branches passes.
   - **PITest:** Class with surviving mutants (`< 60%` mutation score) fails `pitest`; adding assertions kills mutants and passes on JUnit 6 + Gradle 9.
   - **CycloneDX:** `cyclonedxBom` produces a valid JSON SBOM file under `build/reports/sbom/bom.json`.
   - **Trivy:** Verifies `trivyScan` task wiring, CLI argument construction, and `-Pspringboot.trivy.required=true` fail-closed behavior when binary is missing.
4. **Java Library Publishing (`JavaLibraryPluginFunctionalTest`):**
   - Verifies `sourcesJar`, `javadocJar`, BOM platform import, and GitHub Packages Maven repository configuration.

---

## Boundaries

### Always
- Keep `convention-plugins` version strictly synchronized with `platform/bom`, `platform/catalog`, and all 16 starters via `-PreleaseVersion=<X.Y.Z>` (falling back to root `gradle.properties`), and keep `rootProject.name = "convention-plugins"` in `convention-plugins/settings.gradle.kts`.
- Ensure every registered task and plugin is **Gradle 9 Configuration Cache compatible** (no `project` references inside `doLast` / task actions; use `Provider`/`Property` APIs).
- Exclude generated Protobuf sources (`build/generated/source/proto/**` and generated `*Proto*` classes) from Spotless, JaCoCo, and PITest automatically.
- Set `pitest { useClasspathFile.set(true); testPlugin.set("junit5") }` and align `junit-platform-launcher` with JUnit 6.

### Ask First
- Lowering default quality thresholds below 80% line coverage, 70% branch coverage, or 60% mutation score.
- Changing the Spotless formatter away from Google Java Format.
- Making `integrationTest`, `pitest`, or `trivyScan` mandatory inside default `./gradlew check` (impacts local developer inner loop when Docker/Trivy are absent).

### Never
- Hardcode GitHub Packages tokens or personal credentials anywhere in plugin code or tests.
- Require downstream consumers to manually add `platform("io.github.gsswain.starters:springboot-starters-bom:...")` or specify starter versions.
- Pull JUnit 4 (`junit:junit`) or legacy `junit-platform-runner` onto any test suite classpath.

---

## Success Criteria

- [ ] `./gradlew -p convention-plugins build check` passes 100% of Gradle TestKit functional tests on Gradle 9.9.2.
- [ ] All three plugin IDs (`io.github.gsswain.starters.quality`, `io.github.gsswain.starters.java-library`, `io.github.gsswain.starters.spring-boot-app`) publish cleanly with Gradle plugin marker artifacts to GitHub Packages / `mavenLocal`.
- [ ] A consumer project applying ONLY `id("io.github.gsswain.starters.spring-boot-app") version "<X.Y.Z>"` resolves starters and Spring Boot 4.1.3 dependencies with zero version strings.
- [ ] Spotless, JaCoCo (80%/70%), PITest (60% on JUnit 6), ArchUnit (`archunit-junit6`), CycloneDX (`3.6.1`), and Trivy (`v0.76.2`) tasks execute cleanly and fail builds when thresholds are breached.
- [ ] `--configuration-cache` succeeds for `test`, `archTest`, `spotlessCheck`, and `jacocoTestReport`.

---

## Out of Scope (Deferred)

- Publishing plugins to the public Gradle Plugin Portal (GitHub Packages Maven repo only in V1).
- Kotlin/Scala JVM source-set conventions for consumer apps.
- SonarQube / Checkstyle / PMD / ErrorProne plugins (Spotless + ArchUnit + JaCoCo + PITest + Trivy cover V1 quality gates).
- GraalVM Native Image / AOT build plugin wiring.

---

## Open Questions

1. **In-Monorepo Version Substitution:** Confirm using Gradle `dependencySubstitution` in root `settings.gradle.kts` (`substitute(module("io.github.gsswain.starters:springboot-starters-bom")).using(project(":platform:bom"))`, plus each starter) so monorepo subprojects and `samples/*` resolve against local workspace modules automatically while external consumers resolve from GitHub Packages.
2. **Trivy Scan Input:** Decide whether `trivyScan` defaults to scanning the CycloneDX SBOM (`trivy sbom build/reports/sbom/bom.json`, which reflects the exact Gradle-resolved graph) or `trivy fs .` (which also catches secrets/misconfigs); recommending `trivy sbom` in the per-module Gradle task + `trivy fs .` at repo root in CI gives both exact dependency accuracy and secret/IaC scanning.
