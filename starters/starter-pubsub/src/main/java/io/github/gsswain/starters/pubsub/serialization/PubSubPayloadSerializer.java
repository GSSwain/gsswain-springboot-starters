package io.github.gsswain.starters.pubsub.serialization;

import com.google.protobuf.ByteString;
import java.util.Map;

/** Strategy interface for serializing and deserializing Google Cloud Pub/Sub message payloads. */
public interface PubSubPayloadSerializer {

  String CONTENT_TYPE_ATTRIBUTE = "content-type";
  String PROTOBUF_TYPE_ATTRIBUTE = "protobuf-type";

  /**
   * Returns the MIME content type produced by this serializer.
   *
   * @return MIME type string (e.g. {@code application/json} or {@code application/x-protobuf})
   */
  String contentType();

  /**
   * Serializes a payload object into a {@link ByteString}.
   *
   * @param payload non-null payload object
   * @return encoded bytes
   */
  ByteString serialize(Object payload);

  /**
   * Returns metadata attributes describing the serialized payload (always includes {@code
   * content-type}).
   *
   * @param payload payload object being serialized
   * @return immutable attribute map
   */
  default Map<String, String> attributesFor(Object payload) {
    return Map.of(CONTENT_TYPE_ATTRIBUTE, contentType());
  }

  /**
   * Deserializes a {@link ByteString} into the requested target type.
   *
   * @param data encoded payload bytes
   * @param targetType target Java class
   * @param <T> target type
   * @return deserialized object
   */
  <T> T deserialize(ByteString data, Class<T> targetType);
}
