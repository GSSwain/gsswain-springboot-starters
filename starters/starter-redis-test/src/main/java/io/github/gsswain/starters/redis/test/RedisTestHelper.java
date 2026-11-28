package io.github.gsswain.starters.redis.test;

import java.nio.charset.StandardCharsets;
import java.util.Objects;
import org.springframework.data.redis.connection.RedisConnection;
import org.springframework.data.redis.connection.RedisConnectionFactory;

/** Test helper providing deterministic Redis state reset and key inspection. */
public final class RedisTestHelper {

  private final RedisConnectionFactory connectionFactory;

  /**
   * Creates a helper backed by the active {@link RedisConnectionFactory}.
   *
   * @param connectionFactory Redis connection factory
   */
  public RedisTestHelper(RedisConnectionFactory connectionFactory) {
    this.connectionFactory =
        Objects.requireNonNull(connectionFactory, "connectionFactory must not be null");
  }

  /** Flushes all keys from the test Redis container. */
  public void flushAll() {
    try (RedisConnection connection = connectionFactory.getConnection()) {
      connection.serverCommands().flushAll();
    }
  }

  /**
   * Checks whether a UTF-8 key currently exists in Redis.
   *
   * @param key Redis key
   * @return {@code true} if the key exists
   */
  public boolean hasKey(String key) {
    Objects.requireNonNull(key, "key must not be null");
    try (RedisConnection connection = connectionFactory.getConnection()) {
      return Boolean.TRUE.equals(
          connection.keyCommands().exists(key.getBytes(StandardCharsets.UTF_8)));
    }
  }
}
