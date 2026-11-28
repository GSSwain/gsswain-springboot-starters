package io.github.gsswain.starters.redis.test;

import io.github.gsswain.starters.core.test.containers.TestcontainersDefaults;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Auto-configures a Testcontainers 2.0 Redis container via Spring Boot 4 {@link ServiceConnection}
 * while automatically disabling Memorystore TLS and GCP IAM auth in tests.
 */
@AutoConfiguration(
    beforeName = {
      "org.springframework.boot.data.redis.autoconfigure.DataRedisAutoConfiguration",
      "org.springframework.boot.autoconfigure.data.redis.RedisAutoConfiguration"
    })
@ConditionalOnClass(GenericContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.redis.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(RedisTestProperties.class)
public class RedisTestcontainersAutoConfiguration {

  private static final int REDIS_PORT = 6379;

  /**
   * Creates the Redis container bound via {@code @ServiceConnection(name = "redis")}.
   *
   * @param props redis test properties
   * @return Redis Testcontainers container
   */
  @Bean
  @ServiceConnection(name = "redis")
  @ConditionalOnMissingBean(name = "redisContainer")
  public GenericContainer<?> redisContainer(RedisTestProperties props) {
    return new GenericContainer<>(DockerImageName.parse(props.image()))
        .withExposedPorts(REDIS_PORT)
        .withStartupTimeout(TestcontainersDefaults.DEFAULT_STARTUP_TIMEOUT)
        .withReuse(props.reuse());
  }

  /**
   * Binds container host/port properties and disables Memorystore TLS and GCP IAM auth in tests.
   *
   * @param redisContainer managed Redis container
   * @param props redis test properties
   * @return dynamic property registrar
   */
  @Bean
  @ConditionalOnMissingBean(name = "redisContainerProperties")
  public DynamicPropertyRegistrar redisContainerProperties(
      GenericContainer<?> redisContainer, RedisTestProperties props) {
    return registry -> {
      if (!redisContainer.isRunning()) {
        redisContainer.start();
      }
      registry.add("spring.data.redis.host", redisContainer::getHost);
      registry.add("spring.data.redis.port", () -> redisContainer.getMappedPort(REDIS_PORT));
      if (props.disableMemorystoreSecurity()) {
        registry.add("gsswain.redis.tls.enabled", () -> "false");
        registry.add("gsswain.redis.auth.mode", () -> "NONE");
      }
    };
  }

  /**
   * Registers {@link RedisTestHelper} when a {@link RedisConnectionFactory} is present.
   *
   * @param connectionFactory Redis connection factory
   * @return test helper
   */
  @Bean
  @ConditionalOnMissingBean
  public RedisTestHelper redisTestHelper(RedisConnectionFactory connectionFactory) {
    return new RedisTestHelper(connectionFactory);
  }
}
