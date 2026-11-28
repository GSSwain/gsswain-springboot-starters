# Spec: `starter-redis` (`springboot-starter-redis` & `springboot-starter-redis-test`) — V1

## Objective

Provide an opinionated, production-ready Redis on GCP (Cloud Memorystore for Redis) Spring Boot 4 starter (`springboot-starter-redis`) and matching zero-boilerplate Testcontainers test starter (`springboot-starter-redis-test`) for services built on the `gsswain-springboot-starters` platform.

Consumers add `implementation("io.github.gsswain.starters:springboot-starter-redis")` and `testImplementation("io.github.gsswain.starters:springboot-starter-redis-test")` (with zero version numbers via `io.github.gsswain.starters.spring-boot-app`) and immediately receive:

- Spring Data Redis configured with **Lettuce** (Netty-based, Java 25 Virtual Thread friendly) and hardened connection, command, and shutdown timeouts.
- First-class GCP Memorystore security options via `gsswain.redis.*`: optional TLS with Memorystore server CA PEM loading, password AUTH, and optional GCP IAM token-based authentication via Lettuce `RedisCredentialsProvider`.
- Choice of **Jackson 3** (`tools.jackson.*`) JSON or **Protobuf** (`protobuf-java` 4.36.2) value serializers (avoiding JDK serialization vulnerabilities and Jackson 2 clashes) plus key-prefix namespacing for `RedisTemplate` and Spring `CacheManager`.
- Micrometer Lettuce command latency metrics and OpenTelemetry tracing integrated with `starter-core`.
- Zero-boilerplate integration testing via Testcontainers 2.0 `GenericContainer("redis:7-alpine")` wired with Spring Boot 4 `@ServiceConnection(name = "redis")`, automatically disabling Memorystore TLS/IAM in test mode.

---

## Tech Stack

| Component | Version / Coordinate | Purpose |
|---|---|---|
| Java | **25 LTS** (Gradle toolchain; Java 21 fallback) | Records, Virtual Threads (`JEP 491`), pattern matching |
| Gradle | **9.9.2** (Kotlin DSL) | Multi-module build via `io.github.gsswain.starters.java-library` & `.quality` |
| Spring Boot | **4.1.3** | Modular starters (`spring-boot-starter-data-redis`, `spring-boot-starter-cache`, `spring-boot-starter-actuator`) |
| Redis Client | **Lettuce** (managed by Boot 4.1.3 BOM) | Non-blocking Netty client, TLS, `RedisCredentialsProvider`, Micrometer `ClientResources` |
| Core Starter | `io.github.gsswain.starters:springboot-starter-core` | Structured GCP JSON logging, OTel/Micrometer tracing, Actuator defaults |
| Serialization | **Jackson 3** (`tools.jackson.*`) & **`protobuf-java` 4.36.2** | Safe, fast JSON and Protobuf `RedisSerializer` implementations |
| GCP IAM Auth (optional) | `com.google.auth:google-auth-library-oauth2-http` (aligned with GCP BOM 8.3.1, `compileOnly`/`optional` or runtime via BOM) | Memorystore IAM short-lived OAuth2 access tokens |
| Test Runtime | `io.github.gsswain.starters:springboot-starter-core-test`, **JUnit 6**, **Testcontainers 2.0.5** (`testcontainers`, `testcontainers-junit-jupiter`), `spring-boot-testcontainers` | `@ServiceConnection(name = "redis")` container auto-wiring |
| Quality Gates | Spotless **8.12.0** (Google Java Format), JaCoCo **0.8.16**, PITest **1.19.0 / 1.30.2** (`pitest-junit5-plugin` **1.2.3**), ArchUnit **1.5.0** (`archunit-junit6`), CycloneDX **3.6.1**, Trivy **v0.76.2** | Enforced by `convention-plugins` |

---

## Commands

Run from monorepo root (`/Users/gsswain/ai-code/code/spring-boot-starters`):

```bash
# Fast local gate (Spotless, unit tests, ArchUnit, JaCoCo >= 80% line / 70% branch; excludes integrationTest & pitest)
./gradlew :starters:starter-redis:check :starters:starter-redis-test:check

# Run unit tests only (ApplicationContextRunner, Jackson 3 & Protobuf serializers, TLS/IAM builders)
./gradlew :starters:starter-redis:test :starters:starter-redis-test:test

# Run Testcontainers Redis integration tests (requires Docker)
./gradlew :starters:starter-redis:integrationTest :starters:starter-redis-test:integrationTest

# Run ArchUnit architecture checks
./gradlew :starters:starter-redis:archTest :starters:starter-redis-test:archTest

# Run PITest mutation tests (>= 60% mutation score)
./gradlew :starters:starter-redis:pitest :starters:starter-redis-test:pitest

# Generate CycloneDX SBOM & run Trivy vulnerability scan
./gradlew :starters:starter-redis:cyclonedxBom :starters:starter-redis-test:cyclonedxBom trivyScan

# Full CI verification gate (check + integrationTest + pitest + cyclonedxBom + trivyScan)
./gradlew :starters:starter-redis:qualityCheck :starters:starter-redis-test:qualityCheck

# Auto-format source files with Spotless
./gradlew :starters:starter-redis:spotlessApply :starters:starter-redis-test:spotlessApply
```

---

## Project Structure

```text
starters/
├── starter-redis/
│   ├── build.gradle.kts
│   ├── README.md
│   └── src/
│       ├── main/
│       │   ├── java/io/github/gsswain/starters/redis/
│       │   │   ├── RedisStarterAutoConfiguration.java
│       │   │   ├── RedisStarterProperties.java
│       │   │   ├── RedisDefaultsEnvironmentPostProcessor.java
│       │   │   ├── lettuce/
│       │   │   │   ├── LettuceDefaultsCustomizer.java
│       │   │   │   ├── MemorystoreSslOptionsFactory.java
│       │   │   │   └── GcpIamRedisCredentialsProvider.java
│       │   │   ├── serialization/
│       │   │   │   ├── Jackson3RedisSerializer.java
│       │   │   │   └── ProtobufRedisSerializer.java
│       │   │   └── observability/
│       │   │       └── LettuceObservabilityAutoConfiguration.java
│       │   └── resources/
│       │       ├── META-INF/spring/
│       │       │   └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
│       │       └── META-INF/spring.factories                  # EnvironmentPostProcessor only
│       ├── test/java/io/github/gsswain/starters/redis/         # Unit & ApplicationContextRunner tests
│       └── integrationTest/java/io/github/gsswain/starters/redis/
│           └── RedisStarterIntegrationTest.java
│
└── starter-redis-test/
    ├── build.gradle.kts
    ├── README.md
    └── src/
        ├── main/
        │   ├── java/io/github/gsswain/starters/redis/test/
        │   │   ├── EnableRedisTest.java
        │   │   ├── RedisTestProperties.java
        │   │   ├── RedisTestcontainersAutoConfiguration.java
        │   │   └── RedisTestHelper.java
        │   └── resources/
        │       └── META-INF/spring/
        │           └── org.springframework.boot.autoconfigure.AutoConfiguration.imports
        ├── test/java/io/github/gsswain/starters/redis/test/
        └── integrationTest/java/io/github/gsswain/starters/redis/test/
            └── RedisTestcontainersAutoConfigurationIntegrationTest.java
```

### Configuration Properties Contract

#### Runtime (`gsswain.redis.*`)
- `gsswain.redis.enabled` (boolean, default `true`): Master toggle for starter auto-configuration.
- `gsswain.redis.timeouts.connect` (Duration, default `2s`): Lettuce TCP socket connect timeout.
- `gsswain.redis.timeouts.command` (Duration, default `2s`): Per-command timeout.
- `gsswain.redis.timeouts.shutdown` (Duration, default `100ms`): Graceful Lettuce shutdown quiet period.
- `gsswain.redis.tls.enabled` (boolean, default `false`): Enables TLS for Memorystore in-transit encryption.
- `gsswain.redis.tls.ca-certificate` (optional Spring `Resource` path, e.g., `file:/etc/memorystore/server-ca.pem`): Custom CA PEM bundle for Memorystore TLS verification.
- `gsswain.redis.tls.verify-peer` (boolean, default `true`): Enables hostname/certificate verification (never disable in prod).
- `gsswain.redis.auth.mode` (enum `NONE | PASSWORD | GCP_IAM`, default `NONE`): Authentication strategy (`PASSWORD` delegates to standard `spring.data.redis.password`; `GCP_IAM` enables `GcpIamRedisCredentialsProvider`).
- `gsswain.redis.auth.iam-username` (String, default `default`): Redis ACL username for Memorystore IAM auth.
- `gsswain.redis.serializer.format` (enum `JSON | PROTOBUF | STRING`, default `JSON`): Default value serializer for `RedisTemplate` and `RedisCacheConfiguration`.
- `gsswain.redis.cache.default-ttl` (Duration, default `10m`), `key-prefix` (optional String, defaults to `${spring.application.name:app}:`), `cache-null-values` (boolean, default `false`).
- `gsswain.redis.observability.metrics-enabled` (boolean, default `true`), `tracing-enabled` (boolean, default `true`).

#### Test (`gsswain.redis.test.*`)
- `gsswain.redis.test.enabled` (boolean, default `true`): Master toggle for Testcontainers Redis auto-wiring.
- `gsswain.redis.test.image` (String, default `redis:7-alpine`): Container image.
- `gsswain.redis.test.reuse` (boolean, default `false`): Enables reusable container lifecycle.
- `gsswain.redis.test.disable-memorystore-security` (boolean, default `true`): Automatically sets `gsswain.redis.tls.enabled=false` and `gsswain.redis.auth.mode=NONE` in tests.

### Test Annotation Contract (`@EnableRedisTest`)

- **Package**: `io.github.gsswain.starters.redis.test.EnableRedisTest`
- **Target / Retention**: `@Target(ElementType.TYPE)`, `@Retention(RetentionPolicy.RUNTIME)`, `@Documented`, `@Inherited`
- **Meta-annotations**: `@ImportAutoConfiguration(RedisTestcontainersAutoConfiguration.class)` + `@TestPropertySource(properties = {"gsswain.redis.test.enabled=true", "gsswain.redis.tls.enabled=false", "gsswain.redis.auth.mode=NONE"})`
- **Attributes**:
  - `boolean flushBeforeEach() default false` — when `true`, registers a JUnit 6 `BeforeEachCallback` delegating to `RedisTestHelper.flushAll()` for per-test state isolation.
- **Behavior**: While `RedisTestcontainersAutoConfiguration` auto-wires in full `@SpringBootTest` contexts by default (opt-out via `gsswain.redis.test.enabled=false`), `@EnableRedisTest` supports sliced Redis/cache tests (`@DataRedisTest`), guarantees Memorystore TLS/IAM stays disabled against the local container, and provides opt-in key flushing between test methods.

---

## Code Style

All Java code uses **Java 25**, **Google Java Format** (Spotless), **Jackson 3** (`tools.jackson.*`), and **Spring Boot 4** modular auto-configuration with Testcontainers 2.0 `@ServiceConnection`.

### Runtime Jackson 3 `RedisSerializer` Example (No Jackson 2 Imports)

```java
package io.github.gsswain.starters.redis.serialization;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

public final class Jackson3RedisSerializer<T> implements RedisSerializer<T> {

  private final ObjectMapper objectMapper;
  private final Class<T> targetType;

  public Jackson3RedisSerializer(ObjectMapper objectMapper, Class<T> targetType) {
    this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
    this.targetType = Objects.requireNonNull(targetType, "targetType must not be null");
  }

  @Override
  public byte[] serialize(@Nullable T value) throws SerializationException {
    if (value == null) {
      return new byte[0];
    }
    try {
      return objectMapper.writeValueAsBytes(value);
    } catch (JacksonException ex) {
      throw new SerializationException("Failed to serialize Redis value as JSON", ex);
    }
  }

  @Override
  public @Nullable T deserialize(byte @Nullable [] bytes) throws SerializationException {
    if (bytes == null || bytes.length == 0) {
      return null;
    }
    try {
      return objectMapper.readValue(bytes, targetType);
    } catch (JacksonException ex) {
      throw new SerializationException("Failed to deserialize Redis JSON payload", ex);
    }
  }
}
```

### Test Starter Auto-Configuration Example (`@ServiceConnection(name = "redis")`)

```java
package io.github.gsswain.starters.redis.test;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

@AutoConfiguration
@ConditionalOnClass(GenericContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.redis.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(RedisTestProperties.class)
public class RedisTestcontainersAutoConfiguration {

  private static final int REDIS_PORT = 6379;

  @Bean
  @ServiceConnection(name = "redis")
  @ConditionalOnMissingBean(name = "redisContainer")
  GenericContainer<?> redisContainer(RedisTestProperties props) {
    return new GenericContainer<>(DockerImageName.parse(props.image()))
        .withExposedPorts(REDIS_PORT)
        .withReuse(props.reuse());
  }

  @Bean
  @ConditionalOnProperty(
      prefix = "gsswain.redis.test",
      name = "disable-memorystore-security",
      havingValue = "true",
      matchIfMissing = true)
  DynamicPropertyRegistrar disableMemorystoreSecurityInTests() {
    return registry -> {
      registry.add("gsswain.redis.tls.enabled", () -> "false");
      registry.add("gsswain.redis.auth.mode", () -> "NONE");
    };
  }
}
```

---

## Testing Strategy

1. **Unit & Auto-Configuration Tests (`test` source set, no Docker required):**
   - `ApplicationContextRunner` tests verifying:
     - Default Lettuce timeout/socket/client customizers, `RedisTemplate`, and `RedisCacheConfiguration` register cleanly.
     - `gsswain.redis.enabled=false` backs off all starter beans cleanly.
     - Consumer-supplied `RedisTemplate`, `RedisSerializer`, or `LettuceClientConfigurationBuilderCustomizer` overrides defaults.
     - `MemorystoreSslOptionsFactory` loads a test PEM CA certificate resource and fails fast with a clear message on missing/invalid PEM files.
     - `GcpIamRedisCredentialsProvider` refreshes OAuth2 access tokens via injected `GoogleCredentials` mock and propagates token failures clearly.
   - Serializer unit tests for `Jackson3RedisSerializer` (records, nested DTOs, null/empty byte arrays, malformed JSON) and `ProtobufRedisSerializer` (generated `Message` round-trip, invalid bytes).
2. **Integration Tests (`integrationTest` source set, Testcontainers 2.0):**
   - Boot a Spring Boot 4 test context with `springboot-starter-redis` + `springboot-starter-redis-test` with ZERO manual `@DynamicPropertySource` configuration.
   - Assert `RedisTemplate` set/get round-trips for JSON (Jackson 3) and Protobuf payloads, and assert `@Cacheable` applies configured `key-prefix` and TTL.
   - Assert `RedisTestHelper.flushAll()` isolates test state cleanly.
   - Verify Lettuce Micrometer metrics (`lettuce.command.*`) appear in `MeterRegistry`, OTel spans are emitted for Redis commands, and `/actuator/health` reports `redis: UP`.
   - Verify Memorystore security auto-disable works even if `application.yml` configures `gsswain.redis.tls.enabled=true` and `gsswain.redis.auth.mode=GCP_IAM`.
3. **Architecture & Mutation Tests (`archTest`, `pitest`):**
   - ArchUnit (`archunit-junit6`) enforces zero `com.fasterxml.jackson.*` (Jackson 2) imports, zero Jedis imports (`redis.clients.jedis.*`), and zero JUnit 4 imports.
   - JaCoCo >= 80% line / 70% branch coverage; PITest >= 60% mutation score.

---

## Boundaries

### Always
- Depend on `springboot-starter-core` (runtime) and `springboot-starter-core-test` (test).
- Register auto-configurations exclusively in `META-INF/spring/org.springframework.boot.autoconfigure.AutoConfiguration.imports` (use `META-INF/spring.factories` only for `EnvironmentPostProcessor`).
- Use **Lettuce** exclusively (never Jedis) and **Jackson 3** (`tools.jackson.*`) exclusively (never Jackson 2 or `JdkSerializationRedisSerializer`).
- Use `@ServiceConnection(name = "redis")` with `GenericContainer("redis:7-alpine")` in `starter-redis-test`.
- Guard every bean with `@ConditionalOnMissingBean` and honor explicit `spring.data.redis.*` overrides.
- Sanitize Redis command arguments in traces/logs so cached secrets or auth tokens are never exposed.

### Ask First
- Adding Redis Cluster / Memorystore Redis Cluster (`ClusterClientOptions` topology refresh tuning) defaults — V1 targets standalone/HA Memorystore instances with standard Spring Data Redis cluster pass-through.
- Adding Redis Streams or distributed lock (Redisson/Spring Integration) abstractions.
- Enabling polymorphic type metadata (`@class`) in `Jackson3RedisSerializer` by default (security risk if untrusted keys exist; prefer explicit typed serializers or safe allow-lists).

### Never
- Default to `JdkSerializationRedisSerializer` (deserialization security vulnerability and brittle binary format).
- Log Redis passwords, Memorystore IAM bearer tokens, or raw cached payloads.
- Pull in Jedis, Jackson 2 (`com.fasterxml.jackson.*`), Testcontainers 1.x, or JUnit 4 dependencies.
- Disable TLS peer verification (`verify-peer=false`) by default.

---

## Success Criteria

1. Adding `springboot-starter-redis` configures Lettuce timeouts, `ClientOptions`, Micrometer Lettuce latency metrics, OTel tracing, Jackson 3 / Protobuf serializers, and `RedisCacheConfiguration` defaults with zero user boilerplate.
2. Configuring `gsswain.redis.tls.*` or `gsswain.redis.auth.mode=GCP_IAM` wires Memorystore CA PEM truststore and OAuth2 token-backed `RedisCredentialsProvider` cleanly.
3. Adding `springboot-starter-redis-test` starts Testcontainers `redis:7-alpine` via `@ServiceConnection(name = "redis")`, disables Memorystore TLS/IAM automatically, and passes full read/write/cache integration tests with zero test boilerplate.
4. Integration tests verify Lettuce Micrometer metrics (`lettuce.command.*`), OTel command spans, Jackson 3 & Protobuf round-trips, and `/actuator/health` `redis: UP`.
5. `gsswain.redis.enabled=false` and `gsswain.redis.test.enabled=false` cleanly back off all beans.
6. `./gradlew :starters:starter-redis:qualityCheck :starters:starter-redis-test:qualityCheck` passes Spotless, unit tests, integration tests, ArchUnit, JaCoCo (>= 80% line / 70% branch), PITest (>= 60% mutation score), CycloneDX SBOM, and Trivy scan (and `:check` passes the fast local gate cleanly without Docker).

---

## Out of Scope (Deferred)

- **V2**: Cloud Memorystore for Redis Cluster / Valkey cluster topology refresh and adaptive slot routing presets.
- **V2**: Reactive `ReactiveRedisTemplate` starter helpers and WebFlux caching auto-configuration (Spring Boot's reactive Lettuce beans remain usable directly if WebFlux is present).
- **V2**: Redis Streams pub/sub consumer group helpers and distributed lock / rate-limiter primitives.
- **V2**: Multi-region active-active Redis failover configuration.

---

## Open Questions

1. **Polymorphic vs typed `RedisTemplate<String, Object>`**: For the default `RedisTemplate<String, Object>` and `RedisCacheConfiguration`, should `Jackson3RedisSerializer` use Spring Data Redis 4's built-in Jackson 3 `GenericJacksonJsonRedisSerializer` (with restricted package allow-list) while also exposing typed `Jackson3RedisSerializer<T>` and `ProtobufRedisSerializer<T>` factories for explicit domain templates? (Recommended: yes.)
2. **Lettuce OpenTelemetry tracing bridge**: Verify during Phase 2 whether Lettuce's `MicrometerTracing` (`io.lettuce.core.tracing.MicrometerTracing`) is wired via `ObservationRegistry` automatically in Boot 4.1.3 or should be explicitly registered on `ClientResources` by `LettuceObservabilityAutoConfiguration`.
3. **Valkey vs Redis test image**: Confirm `redis:7-alpine` (matching Memorystore Redis 7.x) vs `valkey/valkey:8-alpine` for V1 default test container image.
