package io.github.gsswain.starters.redis.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.RedisKeyCommands;
import org.springframework.data.redis.connection.RedisServerCommands;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;

class RedisTestcontainersAutoConfigurationTest {

  @Test
  void appliesPropertyDefaults() {
    RedisTestProperties props = new RedisTestProperties(true, " ", false, true);
    assertThat(props.image()).isEqualTo("redis:7-alpine");
    assertThat(props.enabled()).isTrue();
    assertThat(props.reuse()).isFalse();
    assertThat(props.disableMemorystoreSecurity()).isTrue();
  }

  @Test
  void createsContainerRegistrarAndHelper() {
    RedisTestcontainersAutoConfiguration config = new RedisTestcontainersAutoConfiguration();
    RedisTestProperties props = new RedisTestProperties(true, "redis:7-alpine", true, true);
    try (GenericContainer<?> container = config.redisContainer(props)) {
      assertThat(container.getExposedPorts()).containsExactly(6379);
      assertThat(container.isShouldBeReused()).isTrue();
    }

    GenericContainer<?> mockRedis = mock(GenericContainer.class);
    when(mockRedis.isRunning()).thenReturn(true);
    when(mockRedis.getHost()).thenReturn("localhost");
    when(mockRedis.getMappedPort(6379)).thenReturn(16379);

    DynamicPropertyRegistrar registrar = config.redisContainerProperties(mockRedis, props);
    Map<String, Object> registered = new HashMap<>();
    registrar.accept((name, supplier) -> registered.put(name, supplier.get()));
    assertThat(registered)
        .containsEntry("spring.data.redis.host", "localhost")
        .containsEntry("spring.data.redis.port", 16379)
        .containsEntry("gsswain.redis.tls.enabled", "false")
        .containsEntry("gsswain.redis.auth.mode", "NONE");

    GenericContainer<?> stoppedRedis = mock(GenericContainer.class);
    when(stoppedRedis.isRunning()).thenReturn(false);
    when(stoppedRedis.getHost()).thenReturn("127.0.0.1");
    when(stoppedRedis.getMappedPort(6379)).thenReturn(26379);
    RedisTestProperties keepSec = new RedisTestProperties(true, "redis:7-alpine", false, false);
    Map<String, Object> regKeep = new HashMap<>();
    config
        .redisContainerProperties(stoppedRedis, keepSec)
        .accept((name, supplier) -> regKeep.put(name, supplier.get()));
    verify(stoppedRedis).start();
    assertThat(regKeep).doesNotContainKey("gsswain.redis.tls.enabled");

    RedisConnectionFactory factory = mock(RedisConnectionFactory.class);
    RedisConnection conn = mock(RedisConnection.class);
    RedisServerCommands serverCmds = mock(RedisServerCommands.class);
    RedisKeyCommands keyCmds = mock(RedisKeyCommands.class);
    when(factory.getConnection()).thenReturn(conn);
    when(conn.serverCommands()).thenReturn(serverCmds);
    when(conn.keyCommands()).thenReturn(keyCmds);
    when(keyCmds.exists("k1".getBytes(StandardCharsets.UTF_8))).thenReturn(true);

    RedisTestHelper helper = config.redisTestHelper(factory);
    helper.flushAll();
    verify(serverCmds).flushAll();
    assertThat(helper.hasKey("k1")).isTrue();
  }

  @Test
  void backsOffWhenDisabled() {
    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(RedisTestcontainersAutoConfiguration.class))
        .withPropertyValues("gsswain.redis.test.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean("redisContainer");
          assertThat(context).doesNotHaveBean(DynamicPropertyRegistrar.class);
        });
  }
}
