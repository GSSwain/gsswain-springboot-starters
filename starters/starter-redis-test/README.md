# `springboot-starter-redis-test` (`starters/starter-redis-test`)

Zero-boilerplate Testcontainers `2.0.5` Redis integration test starter for `springboot-starter-redis`.

## 1. Coordinates

```kotlin
dependencies {
    testImplementation("io.github.gsswain.starters:springboot-starter-redis-test")
}
```

## 2. Auto-Configured Test Behavior

- **Testcontainers Redis Container:** `RedisTestcontainersAutoConfiguration` boots `GenericContainer("redis:7-alpine")` exposed on port `6379` and binds it via Spring Boot `@ServiceConnection(name = "redis")`.
- **Memorystore Security Auto-Disabled:** `@EnableRedisTest` automatically disables Memorystore TLS and IAM authentication (`gsswain.redis.tls.enabled=false`, `gsswain.redis.auth.mode=NONE`) during tests.
- **Test Isolation:** Set `@EnableRedisTest(flushBeforeEach = true)` to invoke `RedisFlushBeforeEachExtension` before every test method, or inject `RedisTestHelper` (`flushAll()`) manually.

## 3. Configuration Properties (`gsswain.redis.test.*`)

| Property | Default | Description |
|---|---|---|
| `gsswain.redis.test.enabled` | `true` | Enables or disables Testcontainers Redis auto-configuration. |
| `gsswain.redis.test.image` | `redis:7-alpine` | Docker image for the Redis container. |
| `gsswain.redis.test.reuse` | `false` | Enables Testcontainers container reuse across local runs. |
| `gsswain.redis.test.disable-memorystore-security` | `true` | Disables Memorystore TLS/IAM auth in tests. |

## 4. Usage Example

```java
package com.example.orders;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.redis.test.EnableRedisTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.RedisTemplate;

@SpringBootTest
@EnableRedisTest(flushBeforeEach = true)
class OrderCacheIntegrationTest {

  @Autowired RedisTemplate<String, Object> redisTemplate;

  @Test
  void storesAndReadsJsonPayload() {
    redisTemplate.opsForValue().set("order:42", "CONFIRMED");
    assertThat(redisTemplate.opsForValue().get("order:42")).isEqualTo("CONFIRMED");
  }
}
```

## 5. Verification

```bash
./gradlew :starters:starter-redis:qualityCheck :starters:starter-redis-test:qualityCheck
```
