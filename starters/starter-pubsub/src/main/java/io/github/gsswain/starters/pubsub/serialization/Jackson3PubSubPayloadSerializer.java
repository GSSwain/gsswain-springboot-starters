package io.github.gsswain.starters.pubsub.serialization;

import com.google.protobuf.ByteString;
import java.util.Objects;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.ObjectMapper;

/**
 * Jackson 3 ({@code tools.jackson.*}) JSON serializer for Google Cloud Pub/Sub message payloads.
 */
public final class Jackson3PubSubPayloadSerializer implements PubSubPayloadSerializer {

  public static final String APPLICATION_JSON = "application/json";

  private final ObjectMapper objectMapper;

  public Jackson3PubSubPayloadSerializer(ObjectMapper objectMapper) {
    this.objectMapper = Objects.requireNonNull(objectMapper, "objectMapper must not be null");
  }

  @Override
  public String contentType() {
    return APPLICATION_JSON;
  }

  @Override
  public ByteString serialize(Object payload) {
    Objects.requireNonNull(payload, "payload must not be null");
    try {
      return ByteString.copyFrom(objectMapper.writeValueAsBytes(payload));
    } catch (JacksonException ex) {
      throw new PubSubSerializationException(
          "Failed to serialize Pub/Sub payload as JSON: " + payload.getClass().getName(), ex);
    }
  }

  @Override
  public <T> T deserialize(ByteString data, Class<T> targetType) {
    Objects.requireNonNull(data, "data must not be null");
    Objects.requireNonNull(targetType, "targetType must not be null");
    if (data.isEmpty()) {
      throw new PubSubSerializationException("Cannot deserialize empty Pub/Sub JSON payload");
    }
    try {
      return objectMapper.readValue(data.toByteArray(), targetType);
    } catch (JacksonException ex) {
      throw new PubSubSerializationException(
          "Failed to deserialize Pub/Sub JSON payload into " + targetType.getName(), ex);
    }
  }
}
