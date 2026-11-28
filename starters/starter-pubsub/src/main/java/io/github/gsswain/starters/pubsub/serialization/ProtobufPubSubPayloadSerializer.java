package io.github.gsswain.starters.pubsub.serialization;

import com.google.protobuf.ByteString;
import com.google.protobuf.InvalidProtocolBufferException;
import com.google.protobuf.Message;
import com.google.protobuf.Parser;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentMap;

/** Protobuf binary serializer for Google Cloud Pub/Sub message payloads. */
public final class ProtobufPubSubPayloadSerializer implements PubSubPayloadSerializer {

  public static final String APPLICATION_X_PROTOBUF = "application/x-protobuf";

  private final ConcurrentMap<Class<?>, Parser<?>> parserCache = new ConcurrentHashMap<>();

  @Override
  public String contentType() {
    return APPLICATION_X_PROTOBUF;
  }

  @Override
  public ByteString serialize(Object payload) {
    Objects.requireNonNull(payload, "payload must not be null");
    if (!(payload instanceof Message message)) {
      throw new PubSubSerializationException(
          "ProtobufPubSubPayloadSerializer requires a com.google.protobuf.Message, got: "
              + payload.getClass().getName());
    }
    return message.toByteString();
  }

  @Override
  public Map<String, String> attributesFor(Object payload) {
    Objects.requireNonNull(payload, "payload must not be null");
    if (!(payload instanceof Message message)) {
      throw new PubSubSerializationException(
          "ProtobufPubSubPayloadSerializer requires a com.google.protobuf.Message, got: "
              + payload.getClass().getName());
    }
    return Map.of(
        CONTENT_TYPE_ATTRIBUTE,
        APPLICATION_X_PROTOBUF,
        PROTOBUF_TYPE_ATTRIBUTE,
        message.getDescriptorForType().getFullName());
  }

  @Override
  @SuppressWarnings("unchecked")
  public <T> T deserialize(ByteString data, Class<T> targetType) {
    Objects.requireNonNull(data, "data must not be null");
    Objects.requireNonNull(targetType, "targetType must not be null");
    if (!Message.class.isAssignableFrom(targetType)) {
      throw new PubSubSerializationException(
          "Target type must implement com.google.protobuf.Message: " + targetType.getName());
    }
    Parser<?> parser = parserCache.computeIfAbsent(targetType, this::resolveParser);
    try {
      return (T) parser.parseFrom(data);
    } catch (InvalidProtocolBufferException ex) {
      throw new PubSubSerializationException(
          "Failed to deserialize Protobuf Pub/Sub payload into " + targetType.getName(), ex);
    }
  }

  private Parser<?> resolveParser(Class<?> targetType) {
    try {
      Method parserMethod = targetType.getMethod("parser");
      Object result = parserMethod.invoke(null);
      if (result instanceof Parser<?> parser) {
        return parser;
      }
      throw new PubSubSerializationException(
          "Method parser() on " + targetType.getName() + " did not return a Protobuf Parser");
    } catch (PubSubSerializationException ex) {
      throw ex;
    } catch (Exception ex) {
      throw new PubSubSerializationException(
          "Failed to resolve Protobuf parser() for " + targetType.getName(), ex);
    }
  }
}
