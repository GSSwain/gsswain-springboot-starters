package io.github.gsswain.starters.redis.test;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.test.context.TestPropertySource;

/**
 * Enables Testcontainers 2.0 Redis {@code @ServiceConnection(name = "redis")} auto-configuration,
 * disables Memorystore TLS/IAM security, and optionally flushes Redis before each test method.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@ImportAutoConfiguration(RedisTestcontainersAutoConfiguration.class)
@ExtendWith(RedisFlushBeforeEachExtension.class)
@TestPropertySource(
    properties = {
      "gsswain.redis.test.enabled=true",
      "gsswain.redis.tls.enabled=false",
      "gsswain.redis.auth.mode=NONE"
    })
public @interface EnableRedisTest {

  /**
   * When {@code true}, flushes all keys from the Redis container before each test method.
   *
   * @return whether to flush before each test
   */
  boolean flushBeforeEach() default false;
}
