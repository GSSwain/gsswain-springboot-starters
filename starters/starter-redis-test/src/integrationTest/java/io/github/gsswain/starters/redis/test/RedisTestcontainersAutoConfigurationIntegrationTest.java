package io.github.gsswain.starters.redis.test;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;

@SpringBootTest(
    classes = RedisTestcontainersAutoConfigurationIntegrationTest.TestApp.class,
    properties = "gsswain.core.logging.format=CONSOLE")
@EnableRedisTest(flushBeforeEach = true)
class RedisTestcontainersAutoConfigurationIntegrationTest {

  @SpringBootApplication
  static class TestApp {}

  @Autowired GenericContainer<?> redisContainer;
  @Autowired StringRedisTemplate stringRedisTemplate;
  @Autowired RedisTestHelper redisTestHelper;

  @Test
  void autoWiresRedisContainerViaServiceConnection() {
    assertThat(redisContainer.isRunning()).isTrue();
    stringRedisTemplate.opsForValue().set("ping", "pong");
    assertThat(stringRedisTemplate.opsForValue().get("ping")).isEqualTo("pong");
    assertThat(redisTestHelper.hasKey("ping")).isTrue();
  }
}
