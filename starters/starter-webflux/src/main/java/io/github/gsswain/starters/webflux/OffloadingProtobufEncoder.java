package io.github.gsswain.starters.webflux;

import com.google.protobuf.Message;
import java.util.List;
import java.util.Map;
import org.reactivestreams.Publisher;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferFactory;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.http.MediaType;
import org.springframework.http.codec.protobuf.ProtobufEncoder;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * Reactive {@link ProtobufEncoder} that supports both {@code application/x-protobuf} and {@code
 * application/protobuf}, offloads serialization of single messages larger than {@code
 * offloadThresholdBytes} onto {@link Schedulers#boundedElastic()}, and ensures discarded {@link
 * DataBuffer} instances are always released.
 */
public class OffloadingProtobufEncoder extends ProtobufEncoder {

  private static final List<MimeType> SUPPORTED_MIME_TYPES =
      List.of(
          OffloadingProtobufDecoder.APPLICATION_X_PROTOBUF,
          OffloadingProtobufDecoder.APPLICATION_PROTOBUF,
          MediaType.APPLICATION_OCTET_STREAM);

  private final int offloadThresholdBytes;
  private final Scheduler offloadScheduler;

  public OffloadingProtobufEncoder(int offloadThresholdBytes) {
    this(offloadThresholdBytes, Schedulers.boundedElastic());
  }

  OffloadingProtobufEncoder(int offloadThresholdBytes, Scheduler offloadScheduler) {
    this.offloadThresholdBytes = Math.max(0, offloadThresholdBytes);
    this.offloadScheduler = offloadScheduler;
  }

  public int getOffloadThresholdBytes() {
    return offloadThresholdBytes;
  }

  @Override
  public List<MimeType> getEncodableMimeTypes() {
    return SUPPORTED_MIME_TYPES;
  }

  @Override
  public boolean canEncode(ResolvableType elementType, MimeType mimeType) {
    if (Message.class.isAssignableFrom(elementType.toClass())
        && mimeType != null
        && OffloadingProtobufDecoder.APPLICATION_PROTOBUF.isCompatibleWith(mimeType)) {
      return true;
    }
    return super.canEncode(elementType, mimeType);
  }

  @Override
  public Flux<DataBuffer> encode(
      Publisher<? extends Message> inputStream,
      DataBufferFactory bufferFactory,
      ResolvableType elementType,
      MimeType mimeType,
      Map<String, Object> hints) {
    if (inputStream instanceof Mono<? extends Message> mono) {
      return mono.flatMap(
              message -> {
                if (message.getSerializedSize() > offloadThresholdBytes) {
                  return Mono.fromCallable(
                          () -> encodeValue(message, bufferFactory, elementType, mimeType, hints))
                      .subscribeOn(offloadScheduler);
                }
                return Mono.fromCallable(
                    () -> encodeValue(message, bufferFactory, elementType, mimeType, hints));
              })
          .flux()
          .doOnDiscard(DataBuffer.class, DataBufferUtils::release);
    }
    return super.encode(inputStream, bufferFactory, elementType, mimeType, hints)
        .doOnDiscard(DataBuffer.class, DataBufferUtils::release);
  }
}
