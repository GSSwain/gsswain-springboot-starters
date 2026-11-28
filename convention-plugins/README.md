# `springboot-starters-convention-plugins` (`convention-plugins`)

Included Gradle `9.9.2` Kotlin DSL build publishing three convention plugins that power the single-version consumer experience and enforce consistent quality gates across starters and applications.

## Published Plugin IDs

| Plugin ID | Target | What It Configures |
|---|---|---|
| `io.github.gsswain.starters.spring-boot-app` | Spring Boot 4 applications | Java 25 toolchain (`-parameters`), `org.springframework.boot` + `buildInfo()`, auto-imports `springboot-starters-bom:<pluginVersion>`, auto-adds `springboot-starter-core`, configures `protoc:4.36.2` when `com.google.protobuf` is applied, applies `quality`. |
| `io.github.gsswain.starters.java-library` | Starters & shared libraries | Java 25 toolchain (`-parameters`), `java-library`, auto-imports `springboot-starters-bom:<pluginVersion>`, GitHub Packages Maven publishing, `protoc:4.36.2` hook, applies `quality`. |
| `io.github.gsswain.starters.quality` | Any JVM project | JVM Test Suites (`test`, `integrationTest`, `contractTest`, `archTest` on JUnit 6), Spotless `8.12.0` (Google Java Format), JaCoCo `0.8.16` (>=80% line / >=70% branch), PITest `1.19.0`/`1.30.2`/`1.2.3` (>=60% mutation), CycloneDX `3.6.1` (`build/reports/sbom/bom.json`), `trivyScan` (`0.76.2`), `check` & `qualityCheck`. |

## How Single-Version BOM Auto-Import Works

During build, `generateVersionProperties` writes `META-INF/springboot-starters-version.properties` containing the exact plugin release version (`-PreleaseVersion` or root `gradle.properties`). At apply time, `SpringBootAppConventionPlugin` and `JavaLibraryConventionPlugin` read that embedded version and apply `platform("io.github.gsswain.starters:springboot-starters-bom:<version>")` to `implementation`, `compileOnly`, `annotationProcessor`, `testImplementation`, `testAnnotationProcessor`, `integrationTestImplementation`, `contractTestImplementation`, and `archTestImplementation`.

## Extension DSL

```kotlin
plugins {
    id("io.github.gsswain.starters.spring-boot-app") version "spring-bootV4.1.3_26112026_1"
}

springbootApp {
    autoAddCore.set(true) // default: true
}

springbootQuality {
    lineCoverageMinimum.set(java.math.BigDecimal("0.80"))
    branchCoverageMinimum.set(java.math.BigDecimal("0.70"))
    mutationThreshold.set(60)
    trivyFailOnSeverity.set("HIGH,CRITICAL")
    trivyRequired.set(false) // set true in CI via -Pspringboot.trivy.required=true
}
```

## Build & Verification

Because `convention-plugins` is an `includeBuild`, invoke Gradle with `-p convention-plugins`:

```bash
./gradlew -p convention-plugins build check
./gradlew -p convention-plugins -PreleaseVersion=spring-bootV4.1.3_26112026_1 publishToMavenLocal
```
