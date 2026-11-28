package io.github.gsswain.starters.pubsub.serialization;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.protobuf.ByteString;
import com.google.protobuf.StringValue;
import com.google.protobuf.Timestamp;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class PubSubPayloadSerializerTest {

  record OrderEvent(String orderId, int quantity) {}

  @Test
  void jackson3SerializerRoundTripsAndExposesAttributes() {
    var serializer = new Jackson3PubSubPayloadSerializer(JsonMapper.builder().build());
    var original = new OrderEvent("ord-42", 3);

    assertThat(serializer.contentType()).isEqualTo("application/json");
    assertThat(serializer.attributesFor(original))
        .containsEntry(PubSubPayloadSerializer.CONTENT_TYPE_ATTRIBUTE, "application/json");

    ByteString encoded = serializer.serialize(original);
    OrderEvent decoded = serializer.deserialize(encoded, OrderEvent.class);

    assertThat(decoded).isEqualTo(original);
  }

  @Test
  void jackson3SerializerRejectsEmptyAndMalformedPayloads() {
    var serializer = new Jackson3PubSubPayloadSerializer(JsonMapper.builder().build());

    assertThatThrownBy(() -> serializer.deserialize(ByteString.EMPTY, OrderEvent.class))
        .isInstanceOf(PubSubSerializationException.class)
        .hasMessageContaining("empty");

    assertThatThrownBy(
            () -> serializer.deserialize(ByteString.copyFromUtf8("{not-json"), OrderEvent.class))
        .isInstanceOf(PubSubSerializationException.class)
        .hasMessageContaining("Failed to deserialize");

    java.util.Map<String, Object> cyclic = new java.util.HashMap<>();
    cyclic.put("self", cyclic);
    assertThatThrownBy(() -> serializer.serialize(cyclic))
        .isInstanceOf(PubSubSerializationException.class);
  }

  @Test
  void protobufSerializerRoundTripsAndSetsDescriptorAttribute() {
    var serializer = new ProtobufPubSubPayloadSerializer();
    Timestamp original = Timestamp.newBuilder().setSeconds(1_700_000_000L).setNanos(123).build();

    assertThat(serializer.contentType()).isEqualTo("application/x-protobuf");
    assertThat(serializer.attributesFor(original))
        .containsEntry(PubSubPayloadSerializer.CONTENT_TYPE_ATTRIBUTE, "application/x-protobuf")
        .containsEntry(
            PubSubPayloadSerializer.PROTOBUF_TYPE_ATTRIBUTE, "google.protobuf.Timestamp");

    ByteString encoded = serializer.serialize(original);
    Timestamp decoded = serializer.deserialize(encoded, Timestamp.class);

    assertThat(decoded).isEqualTo(original);

    StringValue str = StringValue.of("hello");
    assertThat(serializer.deserialize(serializer.serialize(str), StringValue.class)).isEqualTo(str);
  }

  @Test
  void protobufSerializerRejectsNonMessageAndCorruptBytes() {
    var serializer = new ProtobufPubSubPayloadSerializer();

    assertThatThrownBy(() -> serializer.serialize("plain-string"))
        .isInstanceOf(PubSubSerializationException.class);
    assertThatThrownBy(() -> serializer.attributesFor("plain-string"))
        .isInstanceOf(PubSubSerializationException.class);
    assertThatThrownBy(() -> serializer.deserialize(ByteString.EMPTY, String.class))
        .isInstanceOf(PubSubSerializationException.class);
    assertThatThrownBy(() ->
            serializer.deserialize(
                ByteString.copyFrom(new byte[] {(byte) 0xFF, (byte) 0xFF, (byte) 0xFF}),
                Timestamp.class))
        .isInstanceOf(PubSubSerializationException.class);
  }
}
