package io.github.gsswain.starters.webflux;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * Configuration properties for {@code springboot-starter-webflux} under the {@code gsswain.webflux}
 * prefix.
 *
 * @param http2 Reactor Netty HTTP/2 defaults
 * @param protobuf reactive Protocol Buffers codec settings
 * @param contextPropagation Reactor automatic context propagation settings
 * @param problemDetails RFC 7807 / RFC 9457 reactive error handling settings
 * @param logging binary payload logging guard settings
 */
@ConfigurationProperties(prefix = "gsswain.webflux")
public record WebFluxStarterProperties(
    Http2 http2,
    Protobuf protobuf,
    ContextPropagation contextPropagation,
    ProblemDetails problemDetails,
    Logging logging) {

  public static final long DEFAULT_MAX_CONCURRENT_STREAMS = 256L;
  public static final DataSize DEFAULT_MAX_IN_MEMORY_SIZE = DataSize.ofMegabytes(2);
  public static final DataSize DEFAULT_OFFLOAD_THRESHOLD = DataSize.ofKilobytes(64);

  public WebFluxStarterProperties {
    http2 = http2 != null ? http2 : new Http2(true, DEFAULT_MAX_CONCURRENT_STREAMS);
    protobuf =
        protobuf != null
            ? protobuf
            : new Protobuf(true, DEFAULT_MAX_IN_MEMORY_SIZE, DEFAULT_OFFLOAD_THRESHOLD);
    contextPropagation =
        contextPropagation != null ? contextPropagation : new ContextPropagation(true);
    problemDetails =
        problemDetails != null ? problemDetails : new ProblemDetails(true, true, false);
    logging = logging != null ? logging : new Logging(true);
  }

  /**
   * Reactor Netty HTTP/2 settings.
   *
   * @param enabled whether {@code server.http2.enabled=true} default is applied
   * @param maxConcurrentStreams maximum concurrent HTTP/2 streams per connection
   */
  public record Http2(boolean enabled, long maxConcurrentStreams) {
    public Http2 {
      if (maxConcurrentStreams <= 0) {
        maxConcurrentStreams = DEFAULT_MAX_CONCURRENT_STREAMS;
      }
    }
  }

  /**
   * Reactive Protocol Buffers codec configuration.
   *
   * @param enabled whether reactive Protobuf encoder/decoder are registered
   * @param maxInMemorySize maximum buffered message size before emitting {@code
   *     DataBufferLimitException}
   * @param offloadThreshold payload size above which serde is offloaded onto {@code boundedElastic}
   */
  public record Protobuf(boolean enabled, DataSize maxInMemorySize, DataSize offloadThreshold) {
    public Protobuf {
      maxInMemorySize =
          maxInMemorySize != null && maxInMemorySize.toBytes() > 0
              ? maxInMemorySize
              : DEFAULT_MAX_IN_MEMORY_SIZE;
      offloadThreshold =
          offloadThreshold != null && offloadThreshold.toBytes() >= 0
              ? offloadThreshold
              : DEFAULT_OFFLOAD_THRESHOLD;
    }
  }

  /**
   * Reactor automatic context propagation configuration.
   *
   * @param enabled whether Reactor automatic context propagation is enabled
   */
  public record ContextPropagation(boolean enabled) {}

  /**
   * RFC 7807 / RFC 9457 reactive ProblemDetail error handling configuration.
   *
   * @param enabled whether reactive ProblemDetail handlers are active
   * @param includeTraceId whether active Micrometer traceId is attached to ProblemDetail responses
   * @param includeStacktrace whether internal exception details may be attached (default false)
   */
  public record ProblemDetails(
      boolean enabled, boolean includeTraceId, boolean includeStacktrace) {}

  /**
   * Binary payload logging protection configuration.
   *
   * @param skipBinaryPayloads whether binary Protobuf / octet-stream payloads must never be
   *     buffered or logged
   */
  public record Logging(boolean skipBinaryPayloads) {}
}
