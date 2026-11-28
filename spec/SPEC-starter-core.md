# Spec: Starter Core — V1

## Objective

Provide the universal, stack-agnostic runtime foundation (`io.github.gsswain.starters:springboot-starter-core`) and companion test foundation (`io.github.gsswain.starters:springboot-starter-core-test`) depended on by every other starter (`web`, `webflux`, `webclient`, `pubsub`, `spanner`, `postgres`, `redis`) and every consumer application.

`springboot-starter-core` delivers zero-boilerplate, production-hardened observability and runtime defaults for GCP-hosted Spring Boot 4 services:
1. **GCP Cloud Logging Structured JSON Logging** (`logstash-logback-encoder:9.0` on Jackson 3 `tools.jackson.*`): emits JSON matching Google Cloud Logging's structured log schema (`severity`, `message`, `timestamp`, `logger`, `thread`, `logging.googleapis.com/trace`, `logging.googleapis.com/spanId`, `logging.googleapis.com/trace_sampled`, plus structured MDC/key-value fields), with an opt-in human-readable console mode for local development (`gsswain.core.logging.format=console`).
2. **OpenTelemetry & Micrometer Distributed Tracing**: built on Spring Boot 4's official `spring-boot-starter-opentelemetry` + `micrometer-tracing-bridge-otel` + `opentelemetry-exporter-otlp`, W3C `traceparent`/`tracestate` propagation enabled by default, and automatic `traceId`/`spanId` MDC correlation.
3. **Spring Boot Actuator & Prometheus Defaults**: `spring-boot-starter-actuator` + `micrometer-registry-prometheus` pre-configured with Kubernetes liveness & readiness probes (`health`, `info`, `prometheus` exposed; sensitive endpoints kept closed; common metric tags `application` and `environment`).
4. **Java 25 Virtual Threads Enabled by Default**: sets `spring.threads.virtual.enabled=true` via a low-precedence `EnvironmentPostProcessor` (always overridable by consumer `application.yml`).
5. **Reusable Test Foundation (`springboot-starter-core-test`)**: provides JUnit 6 extensions and helpers for structured GCP log assertions (`LogCaptureExtension`), OpenTelemetry/Micrometer span & W3C `traceparent` verification (`TracingTestSupport`), Testcontainers 2.0.5 shared defaults (`TestcontainersDefaults`), and baseline ArchUnit `1.5.0` (`archunit-junit6`) architectural rules (`CoreArchRules`).

---

## Tech Stack

- **Java:** `25` LTS (Virtual Threads + JEP 491)
- **Spring Boot:** `4.1.3` (`spring-boot-autoconfigure`, `spring-boot-starter-actuator`, `spring-boot-starter-opentelemetry`)
- **Tracing & Metrics:** `io.micrometer:micrometer-tracing-bridge-otel`, `io.opentelemetry:opentelemetry-exporter-otlp`, `io.micrometer:micrometer-registry-prometheus` (versions managed by Boot 4 BOM)
- **Logging:** `net.logstash.logback:logstash-logback-encoder:9.0` (Jackson 3 `tools.jackson.*`) + Logback (managed by Boot 4 BOM)
- **Test Starter (`starter-core-test`):** `spring-boot-starter-test` (JUnit 6, AssertJ, Mockito), `org.testcontainers:testcontainers-junit-jupiter:2.0.5`, `com.tngtech.archunit:archunit-junit6:1.5.0`, `io.opentelemetry:opentelemetry-sdk-testing`
- **Build Convention:** `id("io.github.gsswain.starters.java-library")`

---

## Commands

```bash
# Build and run unit, ArchUnit, Spotless, and JaCoCo coverage checks
./gradlew :starters:starter-core:check :starters:starter-core-test:check

# Run mutation testing (PITest >= 60% mutation score)
./gradlew :starters:starter-core:pitest :starters:starter-core-test:pitest

# Run full quality gate (including CycloneDX SBOM & Trivy)
./gradlew :starters:starter-core:qualityCheck :starters:starter-core-test:qualityCheck
```

---

## Project Structure

```text
starters/
├── starter-core/
│   ├── build.gradle.kts                                         # artifactId: springboot-starter-core
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/core/
│       │   │   ├── autoconfigure/
│       │   │   │   ├── GsswainCoreAutoConfiguration.java        # @AutoConfiguration for metrics tags, tracing & core beans
│       │   │   │   └── GsswainCoreEnvironmentPostProcessor.java # Lowest-precedence defaults (virtual threads, probes, W3C)
│       │   │   ├── properties/
│       │   │   │   └── GsswainCoreProperties.java               # @ConfigurationProperties("gsswain.core")
│       │   │   ├── logging/
│       │   │   │   ├── GcpCloudLoggingJsonProvider.java         # Logstash 9.0 / Jackson 3 provider (severity, gcp trace/span)
│       │   │   │   └── GcpSeverityMapper.java                   # Maps Logback Level -> GCP LogSeverity
│       │   │   └── observability/
│       │   │       └── CommonMetricsTagsCustomizer.java         # Adds application & environment tags to MeterRegistry
│       │   └── resources/
│       │       ├── META-INF/
│       │       │   ├── spring.factories                         # Registers GsswainCoreEnvironmentPostProcessor
│       │       │   └── spring/
│       │       │       └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       │       └── io/github/gsswain/starters/core/logging/
│       │           ├── logback-gcp-json.xml                     # Included by consumers or auto-selected via logging.config
│       │           └── logback-console.xml                      # Human-readable dev format
│       ├── test/java/io/github/gsswain/starters/core/...        # ApplicationContextRunner & unit tests
│       └── archTest/java/io/github/gsswain/starters/core/
│           └── StarterCoreArchTest.java                         # Enforces zero WebMVC/WebFlux/Jackson2/GCP SDK deps
└── starter-core-test/
    ├── build.gradle.kts                                         # artifactId: springboot-starter-core-test
    └── src/
        ├── main/java/io/github/gsswain/starters/core/test/
        │   ├── logging/
        │   │   ├── LogCaptureExtension.java                     # JUnit 6 extension capturing & parsing GCP JSON logs
        │   │   └── CapturedLogRecord.java                       # Typed record for asserting severity, trace, span, message
        │   ├── tracing/
        │   │   └── TracingTestSupport.java                      # In-memory OTel SpanExporter + W3C traceparent helpers
        │   ├── containers/
        │   │   └── TestcontainersDefaults.java                  # Shared Testcontainers 2.0.5 reusable/startup helpers
        │   └── arch/
        │       └── CoreArchRules.java                           # Reusable ArchUnit 1.5.0 rules (no field injection, no JUL/stdout, no Jackson 2)
        └── test/java/io/github/gsswain/starters/core/test/...   # Self-tests for all test helpers
```

---

## Code Style

Java 25 idioms (records, switch expressions, pattern matching), strict Jackson 3 (`tools.jackson.*`) imports, and Spring Boot 4 modular `@AutoConfiguration` with `@ConditionalOnMissingBean` / `@ConditionalOnProperty`.

```java
// starters/starter-core/src/main/java/io/github/gsswain/starters/core/properties/GsswainCoreProperties.java
package io.github.gsswain.starters.core.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

@ConfigurationProperties(prefix = "gsswain.core")
public record GsswainCoreProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("local") String environment,
    @DefaultValue Logging logging,
    @DefaultValue Tracing tracing) {

  public enum LogFormat {
    JSON,
    CONSOLE
  }

  public record Logging(
      @DefaultValue("JSON") LogFormat format,
      String gcpProjectId) {}

  public record Tracing(
      @DefaultValue("true") boolean enabled,
      @DefaultValue("1.0") double samplingProbability) {}
}
```

```java
// starters/starter-core/src/main/java/io/github/gsswain/starters/core/logging/GcpCloudLoggingJsonProvider.java
package io.github.gsswain.starters.core.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import java.io.IOException;
import java.util.Map;
import net.logstash.logback.composite.AbstractJsonProvider;
import net.logstash.logback.composite.JsonWritingUtils;
import tools.jackson.core.JsonGenerator;

public class GcpCloudLoggingJsonProvider extends AbstractJsonProvider<ILoggingEvent> {

  private static final String TRACE_FIELD = "logging.googleapis.com/trace";
  private static final String SPAN_ID_FIELD = "logging.googleapis.com/spanId";
  private static final String TRACE_SAMPLED_FIELD = "logging.googleapis.com/trace_sampled";

  private String gcpProjectId;

  public void setGcpProjectId(String gcpProjectId) {
    this.gcpProjectId = gcpProjectId;
  }

  @Override
  public void writeTo(JsonGenerator generator, ILoggingEvent event) throws IOException {
    JsonWritingUtils.writeStringField(
        generator, "severity", GcpSeverityMapper.toGcpSeverity(event.getLevel()));

    Map<String, String> mdc = event.getMDCPropertyMap();
    String traceId = mdc.get("traceId");
    String spanId = mdc.get("spanId");

    if (traceId != null && !traceId.isBlank()) {
      String formattedTrace =
          (gcpProjectId != null && !gcpProjectId.isBlank())
              ? "projects/" + gcpProjectId + "/traces/" + traceId
              : traceId;
      JsonWritingUtils.writeStringField(generator, TRACE_FIELD, formattedTrace);
      generator.writeBooleanProperty(TRACE_SAMPLED_FIELD, true);
    }
    if (spanId != null && !spanId.isBlank()) {
      JsonWritingUtils.writeStringField(generator, SPAN_ID_FIELD, spanId);
    }
  }
}
```

```java
// starters/starter-core/src/main/java/io/github/gsswain/starters/core/autoconfigure/GsswainCoreAutoConfiguration.java
package io.github.gsswain.starters.core.autoconfigure;

import io.github.gsswain.starters.core.observability.CommonMetricsTagsCustomizer;
import io.github.gsswain.starters.core.properties.GsswainCoreProperties;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

@AutoConfiguration
@EnableConfigurationProperties(GsswainCoreProperties.class)
@ConditionalOnProperty(prefix = "gsswain.core", name = "enabled", havingValue = "true", matchIfMissing = true)
public class GsswainCoreAutoConfiguration {

  @Bean
  @ConditionalOnClass(MeterRegistry.class)
  @ConditionalOnMissingBean(name = "gsswainCommonMetricsTagsCustomizer")
  public MeterRegistryCustomizer<MeterRegistry> gsswainCommonMetricsTagsCustomizer(
      GsswainCoreProperties properties, Environment environment) {
    String appName = environment.getProperty("spring.application.name", "unknown");
    return new CommonMetricsTagsCustomizer(appName, properties.environment());
  }
}
```

### Interface Contracts Exposed to Downstream Starters

- **Property Prefix:** `gsswain.core.*` (`enabled`, `environment`, `logging.format`, `logging.gcp-project-id`, `tracing.enabled`, `tracing.sampling-probability`).
- **Low-Precedence Defaults Applied by `GsswainCoreEnvironmentPostProcessor`** (via `environment.getPropertySources().addLast(...)` so user `application.yml` always overrides):
  - `spring.threads.virtual.enabled=true`
  - `management.endpoints.web.exposure.include=health,info,prometheus`
  - `management.endpoint.health.probes.enabled=true`
  - `management.endpoint.health.show-details=when-authorized`
  - `management.tracing.propagation.type=w3c`
  - `logging.config=classpath:io/github/gsswain/starters/core/logging/logback-gcp-json.xml` (unless user defines custom `logging.config`, `logback-spring.xml`, or sets `gsswain.core.logging.format=CONSOLE`)
- **Test Starter Contracts (`springboot-starter-core-test`):**
  - `@ExtendWith(LogCaptureExtension.class)` injects `LogCapture` for asserting structured GCP JSON fields (`severity`, `logging.googleapis.com/trace`, `logging.googleapis.com/spanId`, `message`).
  - `TracingTestSupport` provides an in-memory OpenTelemetry `SpanExporter` and W3C `traceparent` parser/validator reusable by `starter-web-test`, `starter-webflux-test`, `starter-webclient-test`, and `starter-pubsub-test`.
  - `CoreArchRules` exports reusable `ArchRule` constants for all downstream starter and sample-app `archTest` suites.

---

## Testing Strategy

1. **Unit & Auto-Configuration Tests (`src/test/java`, JUnit 6 + `ApplicationContextRunner`):**
   - `GsswainCoreAutoConfigurationTest`: verifies auto-configuration activation, `@ConditionalOnProperty("gsswain.core.enabled=false")` opt-out, `@ConditionalOnMissingBean` user overrides, common metric tags (`application`, `environment`), and Actuator/Prometheus/OTel bean presence.
   - `GsswainCoreEnvironmentPostProcessorTest`: verifies default properties are injected at lowest precedence (`spring.threads.virtual.enabled=true`, W3C propagation, Actuator probes) and that explicit consumer properties override every default.
   - `GcpCloudLoggingJsonProviderTest` & `GcpSeverityMapperTest`: verifies valid JSON output via Jackson 3 `JsonMapper`, exact Logback-to-GCP severity mapping (`ERROR`->`ERROR`, `WARN`->`WARNING`, `INFO`->`INFO`, `DEBUG`->`DEBUG`, `TRACE`->`DEBUG`), `logging.googleapis.com/trace` with and without `gcpProjectId`, and omission of trace fields when MDC is empty.
2. **Architecture Tests (`src/archTest/java`, ArchUnit 1.5.0 `archunit-junit6`):**
   - Asserts `starter-core` has zero compile/runtime references to `org.springframework.web.servlet.*`, `org.springframework.web.reactive.*`, `com.fasterxml.jackson.databind.*`, or `com.google.cloud.*` SDKs.
   - Enforces `CoreArchRules` (no `@Autowired` field injection, no `System.out`/`System.err`, no `java.util.logging`).
3. **Mutation Testing (`pitest`):**
   - Achieves `>= 60%` mutation score across `GcpSeverityMapper`, `GcpCloudLoggingJsonProvider`, `GsswainCoreEnvironmentPostProcessor`, and `CommonMetricsTagsCustomizer`.
4. **Coverage (`jacocoTestCoverageVerification`):**
   - Achieves `>= 80%` line and `>= 70%` branch coverage for both `starter-core` and `starter-core-test`.
5. **Test Helper Self-Tests (`starter-core-test`):**
   - Verifies `LogCaptureExtension`, `TracingTestSupport`, `TestcontainersDefaults`, and `CoreArchRules` in isolation.

---

## Boundaries

### Always
- Keep `starter-core` completely stack-agnostic (zero dependency on WebMVC, WebFlux, JDBC, Redis, or Google Cloud client SDKs).
- Register `@AutoConfiguration` classes exclusively in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` and `EnvironmentPostProcessor` in `META-INF/spring.factories`.
- Apply default properties via `PropertySources.addLast(...)` so explicit consumer configuration always takes precedence.
- Use Jackson 3 (`tools.jackson.*`) and `logstash-logback-encoder:9.0` exclusively.
- Guard every `@Bean` with `@ConditionalOnMissingBean` and `@ConditionalOnClass`.

### Ask First
- Exposing any additional Actuator endpoint beyond `health`, `info`, and `prometheus` (security boundary).
- Adding any new transitive runtime dependency to `starter-core` (affects every starter and consumer in the ecosystem).
- Changing the default `logging.googleapis.com/trace` format or default log output mode away from GCP structured JSON.

### Never
- Pull `spring-boot-starter-webmvc`, `spring-boot-starter-webflux`, or Jackson 2 (`com.fasterxml.jackson.databind`) into `starter-core`.
- Log secrets, tokens, `Authorization` headers, or raw request/response bodies inside core logging utilities.
- Override user-specified `application.yml` properties with higher-precedence `addFirst(...)` property sources.

---

## Success Criteria

- [ ] A minimal Spring Boot 4.1.3 application depending only on `springboot-starter-core` boots with Java 25 Virtual Threads enabled (`spring.threads.virtual.enabled=true`), Actuator `/actuator/health/liveness`, `/actuator/health/readiness`, and `/actuator/prometheus` configured, and OpenTelemetry W3C tracing active.
- [ ] Every log event emitted in default `JSON` mode is valid JSON containing `severity`, `message`, `timestamp`, `logger`, and (when inside an active span) `logging.googleapis.com/trace`, `logging.googleapis.com/spanId`, and `logging.googleapis.com/trace_sampled`.
- [ ] Setting `gsswain.core.logging.format=CONSOLE` switches to human-readable local console logging without breaking MDC trace correlation.
- [ ] Setting `gsswain.core.enabled=false` cleanly disables all `GsswainCoreAutoConfiguration` beans.
- [ ] `starter-core` passes `test`, `archTest` (confirming zero WebMVC/WebFlux/Jackson 2 dependencies), `jacocoTestCoverageVerification` (`>= 80%` line / `>= 70%` branch), `pitest` (`>= 60%` mutation score), and `spotlessCheck`.
- [ ] `starter-core-test` exports working `LogCaptureExtension`, `TracingTestSupport`, `TestcontainersDefaults`, and `CoreArchRules` consumed by downstream `*-test` starters.

---

## Out of Scope (Deferred)

- Direct Google Cloud Trace Java exporter (V1 exports via standard OTLP to OpenTelemetry Collector / GCP Cloud Ops Agent).
- Bundling or configuring the OpenTelemetry Java Instrumentation Agent (`2.34.0`).
- Spring Security / OAuth2 / IAM authentication auto-configuration.
- Custom Micrometer SLO dashboards or Grafana JSON bundles.

---

## Open Questions

1. **Boot 4 Actuator Metrics Package Confirmation:** Verify the exact relocated package name of `MeterRegistryCustomizer` in Spring Boot `4.1.3` (`org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer` vs `org.springframework.boot.actuate.autoconfigure.metrics.MeterRegistryCustomizer`) during Wave 3 compilation.
2. **Default Tracing Sampling Probability:** Confirm whether default `management.tracing.sampling.probability` should remain `1.0` (best for dev/testing/sample apps, overridden via env var in high-traffic production) or `0.1` by default.
3. **GCP Project ID Auto-Detection for Log Trace Field:** Confirm fallback order: `gsswain.core.logging.gcp-project-id` -> `GOOGLE_CLOUD_PROJECT` environment variable -> raw `traceId` without `projects/.../traces/` prefix.
