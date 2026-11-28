# `springboot-starter-redis` (`starters/starter-redis`)

Google Cloud Memorystore for Redis starter built on Spring Data Redis and Netty-based **Lettuce**, with Jackson 3 / Protobuf serializers, Memorystore TLS & GCP IAM authentication hooks, Spring Cache defaults, and Micrometer/OpenTelemetry observability.

## 1. Coordinates

```kotlin
dependencies {
    implementation("io.github.gsswain.starters:springboot-starter-redis")
    testImplementation("io.github.gsswain.starters:springboot-starter-redis-test")
}
```

## 2. Auto-Configured Defaults

- **Lettuce Client Defaults:** `LettuceDefaultsCustomizer` configures connect (`2s`), command (`2s`), and shutdown (`100ms`) timeouts cleanly paired with Java 25 Virtual Threads.
- **Memorystore Security:** `MemorystoreSslOptionsFactory` supports custom CA PEM certificates (`gsswain.redis.tls.*`), and `GcpIamRedisCredentialsProvider` supports `GCP_IAM` token authentication (`gsswain.redis.auth.mode=GCP_IAM`) in addition to `PASSWORD` and `NONE`.
- **Serialization (Jackson 3 & Protobuf):** Replaces JDK serialization with `Jackson3RedisSerializer` (`tools.jackson.*`, default) or `ProtobufRedisSerializer` / UTF-8 `STRING` via `gsswain.redis.serializer.format`.
- **Spring Cache Defaults:** Configures `RedisCacheConfiguration` with `10m` default TTL, optional key prefix, and `cache-null-values=false`.
- **Observability:** `LettuceObservabilityAutoConfiguration` wires Micrometer Lettuce command metrics (`lettuce.command.*`) and OpenTelemetry tracing.

## 3. Configuration Properties (`gsswain.redis.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.redis.enabled` | `true` | Enables or disables `RedisStarterAutoConfiguration`. |
| `gsswain.redis.timeouts.connect` | `2s` | Lettuce TCP connect timeout. |
| `gsswain.redis.timeouts.command` | `2s` | Lettuce command execution timeout. |
| `gsswain.redis.timeouts.shutdown` | `100ms` | Lettuce quiet shutdown timeout. |
| `gsswain.redis.tls.enabled` | `false` | Enables Memorystore TLS encryption. |
| `gsswain.redis.tls.ca-certificate` | *(none)* | Resource path or PEM string for Memorystore server CA certificate. |
| `gsswain.redis.tls.verify-peer` | `true` | Verifies TLS peer certificate hostname/chain. |
| `gsswain.redis.auth.mode` | `NONE` | Authentication mode: `NONE`, `PASSWORD`, or `GCP_IAM`. |
| `gsswain.redis.auth.iam-username` | `default` | Username used when `auth.mode=GCP_IAM`. |
| `gsswain.redis.serializer.format` | `JSON` | Value serializer preset: `JSON` (Jackson 3), `PROTOBUF`, or `STRING`. |
| `gsswain.redis.cache.default-ttl` | `10m` | Default TTL for Spring `@Cacheable` entries. |
| `gsswain.redis.cache.key-prefix` | *(none)* | Optional prefix prepended to cache keys. |
| `gsswain.redis.cache.cache-null-values` | `false` | Whether to cache `null` return values. |
| `gsswain.redis.observability.metrics-enabled` | `true` | Enables Lettuce Micrometer command metrics. |
| `gsswain.redis.observability.tracing-enabled` | `true` | Enables OpenTelemetry tracing for Lettuce commands. |

## 4. Usage Example

```java
package com.example.orders;

import java.time.Duration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;

@Component
public class OrderCache {

  private final RedisTemplate<String, Object> redisTemplate;

  public OrderCache(RedisTemplate<String, Object> redisTemplate) {
    this.redisTemplate = redisTemplate;
  }

  public void put(String id, Object order) {
    redisTemplate.opsForValue().set("order:" + id, order, Duration.ofMinutes(5));
  }
}
```

## 5. Test Starter & Testcontainers Behavior

Add [`springboot-starter-redis-test`](../starter-redis-test/README.md) and annotate tests with `@EnableRedisTest(flushBeforeEach = true)` to automatically start a Testcontainers `2.0.5` `redis:7-alpine` container via `@ServiceConnection(name = "redis")` while disabling Memorystore TLS/IAM security.
