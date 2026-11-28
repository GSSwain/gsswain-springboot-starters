# `springboot-starters-bom` (`platform/bom`)

Unified Gradle/Maven Bill of Materials (BOM) aligning Spring Boot `4.1.3`, Spring Cloud `2025.1.2`, Spring Cloud GCP `8.3.1`, Testcontainers `2.0.5`, curated non-BOM libraries, and all 16 internal `springboot-starter-*` runtime and test modules to a single platform version.

## Coordinates

```kotlin
// Usually auto-imported by id("io.github.gsswain.starters.spring-boot-app") or java-library.
// For manual import without the convention plugins:
dependencies {
    implementation(platform("io.github.gsswain.starters:springboot-starters-bom:spring-bootV4.1.3_26112026_1"))
}
```

## Managed Upstream BOMs (Strict Precedence Order)

1. `org.springframework.boot:spring-boot-dependencies:4.1.3`
2. `org.springframework.cloud:spring-cloud-dependencies:2025.1.2`
3. `com.google.cloud:spring-cloud-gcp-dependencies:8.3.1`
4. `org.testcontainers:testcontainers-bom:2.0.5`

## Curated Non-BOM Constraints

| Coordinate | Version | Purpose |
|---|---|---|
| `net.logstash.logback:logstash-logback-encoder` | `9.0` | Jackson 3 GCP Cloud Logging JSON encoder |
| `com.google.protobuf:protobuf-java` / `protobuf-java-util` | `4.36.2` | Single Protobuf 4.x aligned with GCP `libraries-bom` |
| `au.com.dius.pact.consumer:junit5` | `4.7.7` | Pact JVM consumer contract tests |
| `au.com.dius.pact.provider:spring7` | `4.7.7` | Pact JVM Boot 4 / JUnit 6 provider verification |
| `com.tngtech.archunit:archunit-junit6` | `1.5.0` | Architecture tests on JUnit 6 & Java 25 |
| `org.wiremock:wiremock-jetty12` | `3.13.2` | HTTP/2 & Protobuf stubbing without legacy Jetty conflicts |
| `net.ttddyy.observation:datasource-micrometer` / `-spring-boot` | `2.3.0` | JDBC Micrometer / OpenTelemetry query tracing |

Plus all 16 internal starters (`springboot-starter-{core,web,webflux,webclient,pubsub,spanner,postgres,redis}` and their `*-test` companions) pinned to the exact BOM release version.

## Verification

```bash
./gradlew :platform:bom:check
```

`verifyBomPom` validates the generated Maven POM (`type=pom`, `scope=import`, zero legacy `junit:junit`, `com.fasterxml.jackson.*`, or pre-2.0 Testcontainers entries) and `verifyBomResolution` resolves 430+ managed modules verifying a single `com.google.protobuf:protobuf-java:4.36.2` coordinate.
