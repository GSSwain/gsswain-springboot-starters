package io.github.gsswain.starters.redis.serialization;

import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Message;
import com.google.protobuf.Parser;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.data.redis.serializer.RedisSerializer;
import org.springframework.data.redis.serializer.SerializationException;

/**
 * Binary Protocol Buffers 4.x {@link RedisSerializer} for generated {@link Message} types.
 *
 * @param <T> generated Protobuf message type
 */
public final class ProtobufRedisSerializer<T extends Message> implements RedisSerializer<T> {

  private final Parser<T> parser;

  /**
   * Creates a Protobuf Redis serializer backed by the message's {@link Parser}.
   *
   * @param parser generated Protobuf parser (e.g., {@code MyMessage.parser()})
   */
  public ProtobufRedisSerializer(Parser<T> parser) {
    this.parser = Objects.requireNonNull(parser, "parser must not be null");
  }

  /**
   * Static factory helper for ergonomic instantiation.
   *
   * @param parser generated Protobuf parser
   * @param <T> message type
   * @return Protobuf Redis serializer
   */
  public static <T extends Message> ProtobufRedisSerializer<T> of(Parser<T> parser) {
    return new ProtobufRedisSerializer<>(parser);
  }

  @Override
  public byte[] serialize(@Nullable T value) throws SerializationException {
    if (value == null) {
      return new byte[0];
    }
    return value.toByteArray();
  }

  @Override
  public @Nullable T deserialize(byte @Nullable [] bytes) throws SerializationException {
    if (bytes == null || bytes.length == 0) {
      return null;
    }
    try {
      return parser.parseFrom(bytes);
    } catch (InvalidProtocolBufferException ex) {
      throw new SerializationException("Failed to deserialize Redis Protobuf payload", ex);
    }
  }
}
