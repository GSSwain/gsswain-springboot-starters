package io.github.gsswain.starters.redis.serialization;

import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Typed Jackson 3 ({@code tools.jackson.*}) {@link RedisSerializer} with zero Jackson 2 or JDK
 * serialization usage.
 *
 * @param <T> serialized value type
 */
public final class Jackson3RedisSerializer<T> implements RedisSerializer<T> {

  private final ObjectMapper objectMapper;
  private final Class<T> targetType;

  /**
   * Creates a typed Jackson 3 Redis serializer.
   *
   * @param objectMapper Jackson 3 object mapper
   * @param targetType target value class
   */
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
