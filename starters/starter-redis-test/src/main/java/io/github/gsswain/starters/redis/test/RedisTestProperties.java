package io.github.gsswain.starters.redis.test;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for {@code springboot-starter-redis-test} under {@code
 * gsswain.redis.test.*}.
 */
@ConfigurationProperties(prefix = "gsswain.redis.test")
public record RedisTestProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("redis:7-alpine") String image,
    @DefaultValue("false") boolean reuse,
    @DefaultValue("true") boolean disableMemorystoreSecurity) {

  public RedisTestProperties {
    if (image == null || image.isBlank()) {
      image = "redis:7-alpine";
    }
  }
}
