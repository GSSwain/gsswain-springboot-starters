package io.github.gsswain.starters.redis;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Injects lowest-precedence Lettuce timeout defaults so explicit {@code spring.data.redis.*}
 * properties in {@code application.yml} always take precedence.
 */
public class RedisDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-redis-defaults";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    boolean enabled = environment.getProperty("gsswain.redis.enabled", Boolean.class, true);
    if (!enabled) {
      return;
    }

    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put(
        "spring.data.redis.timeout",
        environment.getProperty("gsswain.redis.timeouts.command", "2s"));
    defaults.put(
        "spring.data.redis.connect-timeout",
        environment.getProperty("gsswain.redis.timeouts.connect", "2s"));
    defaults.put(
        "spring.data.redis.lettuce.shutdown-timeout",
        environment.getProperty("gsswain.redis.timeouts.shutdown", "100ms"));

    environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
