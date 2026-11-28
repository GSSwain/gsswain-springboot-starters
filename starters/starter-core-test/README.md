# `springboot-starter-core-test` (`starters/starter-core-test`)

Reusable JUnit 6 test foundation for asserting GCP Cloud Logging JSON output, OpenTelemetry W3C traces, Testcontainers `2.0.5` defaults, and ArchUnit `1.5.0` architecture rules.

## 1. Coordinates

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-core-test")
}
```

## 2. Included Test Utilities

| Class | Package | Purpose |
|---|---|---|
| `LogCaptureExtension` & `CapturedLogRecord` | `io.github.gsswain.starters.core.test.logging` | JUnit 6 extension capturing Logback events serialized through `GcpCloudLoggingJsonProvider` for assertions on `severity`, `logging.googleapis.com/trace`, `logging.googleapis.com/spanId`, and message text. |
| `TracingTestSupport` | `io.github.gsswain.starters.core.test.tracing` | In-memory OpenTelemetry `SpanExporter` and W3C `traceparent` header helpers for deterministic span assertions. |
| `TestcontainersDefaults` | `io.github.gsswain.starters.core.test.containers` | Shared Testcontainers `2.0.5` startup/reusability helpers used across `*-test` starters. |
| `CoreArchRules` | `io.github.gsswain.starters.core.test.arch` | Reusable ArchUnit `1.5.0` (`archunit-junit6`) rules forbidding field injection, `java.util.logging`, stdout printing, and legacy Jackson imports. |

## 3. Transitive Test Dependencies

Brings `spring-boot-starter-test` (JUnit 6, AssertJ, Mockito), `org.testcontainers:testcontainers-junit-jupiter:2.0.5`, `com.tngtech.archunit:archunit-junit6:1.5.0`, and `io.opentelemetry:opentelemetry-sdk-testing`.

## 4. Usage Example

```java
package com.example.service;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.core.test.logging.LogCaptureExtension;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.RegisterExtension;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

class LoggingVerificationTest {

  private static final Logger log = LoggerFactory.getLogger(LoggingVerificationTest.class);

  @RegisterExtension
  static final LogCaptureExtension logs = LogCaptureExtension.forLogger(LoggingVerificationTest.class);

  @Test
  void emitsGcpSeverityField() {
    log.warn("Inventory threshold reached");
    assertThat(logs.records())
        .anySatisfy(record -> {
          assertThat(record.severity()).isEqualTo("WARNING");
          assertThat(record.message()).contains("Inventory threshold reached");
        });
  }
}
```

## 5. Verification

```bash
./gradlew :starters:starter-core-test:qualityCheck
```
