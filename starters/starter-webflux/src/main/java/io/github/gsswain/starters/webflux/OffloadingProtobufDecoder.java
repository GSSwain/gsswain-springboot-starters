package io.github.gsswain.starters.webflux;

import com.google.protobuf.Message;
import java.util.List;
import java.util.Map;
import org.reactivestreams.Publisher;
import org.springframework.core.ResolvableType;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.core.io.buffer.DataBufferLimitException;
import org.springframework.core.io.buffer.DataBufferUtils;
import org.springframework.core.io.buffer.DefaultDataBufferFactory;
import org.springframework.http.MediaType;
import org.springframework.http.codec.protobuf.ProtobufDecoder;
import org.springframework.util.MimeType;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Scheduler;
import reactor.core.scheduler.Schedulers;

/**
 * Reactive {@link ProtobufDecoder} that supports both {@code application/x-protobuf} and {@code
 * application/protobuf}, enforces {@code maxMessageSize}, releases pooled Netty {@link DataBuffer}s
 * immediately upon reading bytes (preventing direct-memory leaks on cancel or errors), and offloads
 * parsing of payloads larger than {@code offloadThresholdBytes} onto a non-event-loop scheduler
 * ({@link Schedulers#boundedElastic()}).
 */
public class OffloadingProtobufDecoder extends ProtobufDecoder {

  static final MimeType APPLICATION_X_PROTOBUF = MediaType.parseMediaType("application/x-protobuf");
  static final MimeType APPLICATION_PROTOBUF = MediaType.parseMediaType("application/protobuf");
  private static final List<MimeType> SUPPORTED_MIME_TYPES =
      List.of(APPLICATION_X_PROTOBUF, APPLICATION_PROTOBUF, MediaType.APPLICATION_OCTET_STREAM);

  private final int offloadThresholdBytes;
  private final Scheduler offloadScheduler;

  public OffloadingProtobufDecoder(int maxMessageSize, int offloadThresholdBytes) {
    this(maxMessageSize, offloadThresholdBytes, Schedulers.boundedElastic());
  }

  OffloadingProtobufDecoder(
      int maxMessageSize, int offloadThresholdBytes, Scheduler offloadScheduler) {
    setMaxMessageSize(maxMessageSize);
    this.offloadThresholdBytes = Math.max(0, offloadThresholdBytes);
    this.offloadScheduler = offloadScheduler;
  }

  public int getOffloadThresholdBytes() {
    return offloadThresholdBytes;
  }

  @Override
  public List<MimeType> getDecodableMimeTypes() {
    return SUPPORTED_MIME_TYPES;
  }

  @Override
  public boolean canDecode(ResolvableType elementType, MimeType mimeType) {
    if (Message.class.isAssignableFrom(elementType.toClass())
        && mimeType != null
        && APPLICATION_PROTOBUF.isCompatibleWith(mimeType)) {
      return true;
    }
    return super.canDecode(elementType, mimeType);
  }

  @Override
  public Mono<Message> decodeToMono(
      Publisher<DataBuffer> inputStream,
      ResolvableType elementType,
      MimeType mimeType,
      Map<String, Object> hints) {
    return DataBufferUtils.join(inputStream, getMaxMessageSize())
        .doOnDiscard(DataBuffer.class, DataBufferUtils::release)
        .flatMap(buffer -> {
          if (getMaxMessageSize() > 0 && buffer.readableByteCount() > getMaxMessageSize()) {
            DataBufferUtils.release(buffer);
            return Mono.error(
                new DataBufferLimitException(
                    "Exceeded limit on max bytes to buffer : " + getMaxMessageSize()));
          }
          byte[] bytes = copyAndRelease(buffer);
          if (bytes.length > offloadThresholdBytes) {
            return Mono.fromCallable(() -> decodeBytes(bytes, elementType, mimeType, hints))
                .subscribeOn(offloadScheduler);
          }
          return Mono.fromCallable(() -> decodeBytes(bytes, elementType, mimeType, hints));
        });
  }

  @Override
  public Flux<Message> decode(
      Publisher<DataBuffer> inputStream,
      ResolvableType elementType,
      MimeType mimeType,
      Map<String, Object> hints) {
    return super.decode(inputStream, elementType, mimeType, hints)
        .doOnDiscard(DataBuffer.class, DataBufferUtils::release);
  }

  private Message decodeBytes(
      byte[] bytes, ResolvableType elementType, MimeType mimeType, Map<String, Object> hints) {
    DataBuffer heapBuffer = DefaultDataBufferFactory.sharedInstance.wrap(bytes);
    return super.decode(heapBuffer, elementType, mimeType, hints);
  }

  private static byte[] copyAndRelease(DataBuffer buffer) {
    try {
      byte[] bytes = new byte[buffer.readableByteCount()];
      buffer.read(bytes);
      return bytes;
    } finally {
      DataBufferUtils.release(buffer);
    }
  }
}
