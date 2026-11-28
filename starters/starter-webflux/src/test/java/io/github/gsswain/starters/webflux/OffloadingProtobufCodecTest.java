package io.github.gsswain.starters.webflux;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.webflux.proto.SampleReactiveMessage;
import io.netty.buffer.ByteBufAllocator;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.NettyDataBufferFactory;
import org.springframework.http.MediaType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

class OffloadingProtobufCodecTest {

  private static final MediaType X_PROTOBUF = MediaType.parseMediaType("application/x-protobuf");
  private static final ResolvableType MSG_TYPE =
      ResolvableType.forClass(SampleReactiveMessage.class);

  @Test
  void decodesSmallPayloadInlineAndOffloadsLargePayloadToBoundedElastic() {
    var decoder = new OffloadingProtobufDecoder(2 * 1024 * 1024, 128);
    assertThat(decoder.getOffloadThresholdBytes()).isEqualTo(128);
    assertThat(decoder.getDecodableMimeTypes())
        .contains(
            MediaType.parseMediaType("application/x-protobuf"),
            MediaType.parseMediaType("application/protobuf"));
    assertThat(decoder.canDecode(MSG_TYPE, MediaType.parseMediaType("application/protobuf")))
        .isTrue();
    assertThat(decoder.canDecode(MSG_TYPE, MediaType.APPLICATION_JSON)).isFalse();
    assertThat(
            decoder.canDecode(
                ResolvableType.forClass(String.class),
                MediaType.parseMediaType("application/protobuf")))
        .isFalse();

    NettyDataBufferFactory factory = new NettyDataBufferFactory(ByteBufAllocator.DEFAULT);

    SampleReactiveMessage small =
        SampleReactiveMessage.newBuilder().setId("s1").setPayload("tiny").build();
    DataBuffer smallBuf = factory.wrap(small.toByteArray());
    StepVerifier.create(decoder.decodeToMono(Mono.just(smallBuf), MSG_TYPE, X_PROTOBUF, Map.of()))
        .assertNext(msg -> assertThat(msg).isEqualTo(small))
        .verifyComplete();

    SampleReactiveMessage large =
        SampleReactiveMessage.newBuilder().setId("l1").setPayload("x".repeat(512)).build();
    DataBuffer largeBuf = factory.wrap(large.toByteArray());
    AtomicReference<String> decodeThread = new AtomicReference<>();

    StepVerifier.create(
            decoder
                .decodeToMono(Mono.just(largeBuf), MSG_TYPE, X_PROTOBUF, Map.of())
                .doOnNext(m -> decodeThread.set(Thread.currentThread().getName())))
        .assertNext(msg -> assertThat(msg).isEqualTo(large))
        .verifyComplete();

    assertThat(decodeThread.get()).startsWith("boundedElastic-");
  }

  @Test
  void enforcesMaxMessageSizeAndSupportsFluxDecode() {
    var decoder = new OffloadingProtobufDecoder(64, 16);
    NettyDataBufferFactory factory = new NettyDataBufferFactory(ByteBufAllocator.DEFAULT);

    SampleReactiveMessage oversized =
        SampleReactiveMessage.newBuilder().setId("big").setPayload("z".repeat(256)).build();
    DataBuffer oversizedBuf = factory.wrap(oversized.toByteArray());

    StepVerifier.create(
            decoder.decodeToMono(Mono.just(oversizedBuf), MSG_TYPE, X_PROTOBUF, Map.of()))
        .expectError(DataBufferLimitException.class)
        .verify();

    var streamDecoder = new OffloadingProtobufDecoder(1024, 16);
    SampleReactiveMessage item =
        SampleReactiveMessage.newBuilder().setId("f1").setPayload("stream").build();
    byte[] delimited;
    try (var baos = new java.io.ByteArrayOutputStream()) {
      item.writeDelimitedTo(baos);
      delimited = baos.toByteArray();
    } catch (Exception ex) {
      throw new RuntimeException(ex);
    }

    StepVerifier.create(
            streamDecoder.decode(
                Flux.just(factory.wrap(delimited)), MSG_TYPE, X_PROTOBUF, Map.of()))
        .assertNext(msg -> assertThat(msg).isEqualTo(item))
        .verifyComplete();
  }

  @Test
  void encodesSmallInlineOffloadsLargeAndSupportsFluxEncode() {
    var encoder = new OffloadingProtobufEncoder(128, Schedulers.boundedElastic());
    assertThat(encoder.getOffloadThresholdBytes()).isEqualTo(128);
    assertThat(encoder.getEncodableMimeTypes())
        .contains(
            MediaType.parseMediaType("application/x-protobuf"),
            MediaType.parseMediaType("application/protobuf"));
    assertThat(encoder.canEncode(MSG_TYPE, MediaType.parseMediaType("application/protobuf")))
        .isTrue();
    assertThat(encoder.canEncode(MSG_TYPE, MediaType.APPLICATION_JSON)).isFalse();
    assertThat(
            encoder.canEncode(
                ResolvableType.forClass(String.class),
                MediaType.parseMediaType("application/protobuf")))
        .isFalse();
    NettyDataBufferFactory factory = new NettyDataBufferFactory(ByteBufAllocator.DEFAULT);

    SampleReactiveMessage small =
        SampleReactiveMessage.newBuilder().setId("e1").setPayload("ok").build();
    StepVerifier.create(encoder.encode(Mono.just(small), factory, MSG_TYPE, X_PROTOBUF, Map.of()))
        .assertNext(buf -> {
          try {
            byte[] bytes = new byte[buf.readableByteCount()];
            buf.read(bytes);
            assertThat(SampleReactiveMessage.parseFrom(bytes)).isEqualTo(small);
          } catch (Exception ex) {
            throw new RuntimeException(ex);
          } finally {
            DataBufferUtils.release(buf);
          }
        })
        .verifyComplete();

    SampleReactiveMessage large =
        SampleReactiveMessage.newBuilder().setId("e2").setPayload("y".repeat(512)).build();
    AtomicReference<String> encodeThread = new AtomicReference<>();
    StepVerifier.create(
            encoder
                .encode(Mono.just(large), factory, MSG_TYPE, X_PROTOBUF, Map.of())
                .doOnNext(b -> encodeThread.set(Thread.currentThread().getName())))
        .assertNext(buf -> {
          try {
            byte[] bytes = new byte[buf.readableByteCount()];
            buf.read(bytes);
            assertThat(SampleReactiveMessage.parseFrom(bytes)).isEqualTo(large);
          } catch (Exception ex) {
            throw new RuntimeException(ex);
          } finally {
            DataBufferUtils.release(buf);
          }
        })
        .verifyComplete();
    assertThat(encodeThread.get()).startsWith("boundedElastic-");

    StepVerifier.create(
            encoder.encode(Flux.just(small, small), factory, MSG_TYPE, X_PROTOBUF, Map.of()))
        .thenConsumeWhile(buf -> {
          DataBufferUtils.release(buf);
          return true;
        })
        .verifyComplete();
  }
}
