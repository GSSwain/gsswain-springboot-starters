package io.github.gsswain.starters.webclient;

import java.time.Duration;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.unit.DataSize;

/**
 * Configuration properties for {@code springboot-starter-webclient} under the {@code
 * gsswain.webclient} prefix.
 *
 * @param http2 HTTP/2 protocol settings
 * @param timeouts connect, read, write, and response timeout settings
 * @param pool Reactor Netty connection pool settings
 * @param protobuf Protocol Buffers codec settings
 * @param observability Micrometer/OpenTelemetry W3C tracing settings
 * @param clients optional per-named-client overrides
 */
@ConfigurationProperties(prefix = "gsswain.webclient")
public record WebClientStarterProperties(
    Http2 http2,
    Timeouts timeouts,
    Pool pool,
    Protobuf protobuf,
    Observability observability,
    Map<String, ClientOverride> clients) {

  public static final Duration DEFAULT_CONNECT_TIMEOUT = Duration.ofSeconds(3);
  public static final Duration DEFAULT_READ_TIMEOUT = Duration.ofSeconds(10);
  public static final Duration DEFAULT_WRITE_TIMEOUT = Duration.ofSeconds(10);
  public static final Duration DEFAULT_RESPONSE_TIMEOUT = Duration.ofSeconds(15);
  public static final int DEFAULT_MAX_CONNECTIONS = 500;
  public static final Duration DEFAULT_MAX_IDLE_TIME = Duration.ofSeconds(20);
  public static final Duration DEFAULT_MAX_LIFE_TIME = Duration.ofMinutes(5);
  public static final Duration DEFAULT_PENDING_ACQUIRE_TIMEOUT = Duration.ofSeconds(5);
  public static final DataSize DEFAULT_MAX_IN_MEMORY_SIZE = DataSize.ofMegabytes(2);

  public WebClientStarterProperties {
    http2 = http2 != null ? http2 : new Http2(true, false);
    timeouts =
        timeouts != null
            ? timeouts
            : new Timeouts(
                DEFAULT_CONNECT_TIMEOUT,
                DEFAULT_READ_TIMEOUT,
                DEFAULT_WRITE_TIMEOUT,
                DEFAULT_RESPONSE_TIMEOUT);
    pool =
        pool != null
            ? pool
            : new Pool(
                DEFAULT_MAX_CONNECTIONS,
                DEFAULT_MAX_IDLE_TIME,
                DEFAULT_MAX_LIFE_TIME,
                DEFAULT_PENDING_ACQUIRE_TIMEOUT);
    protobuf = protobuf != null ? protobuf : new Protobuf(true, DEFAULT_MAX_IN_MEMORY_SIZE);
    observability = observability != null ? observability : new Observability(true);
    clients = clients != null ? Map.copyOf(clients) : Map.of();
  }

  /**
   * HTTP/2 negotiation configuration.
   *
   * @param enabled whether HTTP/2 is enabled by default
   * @param h2cPriorKnowledge whether cleartext requests should force HTTP/2 prior knowledge
   */
  public record Http2(boolean enabled, boolean h2cPriorKnowledge) {}

  /**
   * Client timeout configuration (every duration must be strictly positive).
   *
   * @param connect TCP connect timeout
   * @param read socket read timeout
   * @param write socket write timeout
   * @param response end-to-end HTTP response timeout (Reactor Netty)
   */
  public record Timeouts(Duration connect, Duration read, Duration write, Duration response) {
    public Timeouts {
      connect = requirePositive(connect, DEFAULT_CONNECT_TIMEOUT, "connect");
      read = requirePositive(read, DEFAULT_READ_TIMEOUT, "read");
      write = requirePositive(write, DEFAULT_WRITE_TIMEOUT, "write");
      response = requirePositive(response, DEFAULT_RESPONSE_TIMEOUT, "response");
    }

    private static Duration requirePositive(Duration value, Duration fallback, String field) {
      Duration resolved = value != null ? value : fallback;
      if (resolved.isZero() || resolved.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.webclient.timeouts." + field + " must be strictly positive");
      }
      return resolved;
    }
  }

  /**
   * Reactor Netty connection pool settings.
   *
   * @param maxConnections max pooled connections
   * @param maxIdleTime max idle connection lifetime
   * @param maxLifeTime max total connection lifetime
   * @param pendingAcquireTimeout max wait time to acquire a pooled connection
   */
  public record Pool(
      int maxConnections,
      Duration maxIdleTime,
      Duration maxLifeTime,
      Duration pendingAcquireTimeout) {
    public Pool {
      if (maxConnections <= 0) {
        maxConnections = DEFAULT_MAX_CONNECTIONS;
      }
      maxIdleTime =
          maxIdleTime != null && !maxIdleTime.isNegative() && !maxIdleTime.isZero()
              ? maxIdleTime
              : DEFAULT_MAX_IDLE_TIME;
      maxLifeTime =
          maxLifeTime != null && !maxLifeTime.isNegative() && !maxLifeTime.isZero()
              ? maxLifeTime
              : DEFAULT_MAX_LIFE_TIME;
      pendingAcquireTimeout =
          pendingAcquireTimeout != null
                  && !pendingAcquireTimeout.isNegative()
                  && !pendingAcquireTimeout.isZero()
              ? pendingAcquireTimeout
              : DEFAULT_PENDING_ACQUIRE_TIMEOUT;
    }
  }

  /**
   * Protobuf codec configuration for outbound HTTP clients.
   *
   * @param enabled whether Protobuf codecs are registered on WebClient and RestClient
   * @param maxInMemorySize max buffered Protobuf response size for WebClient
   */
  public record Protobuf(boolean enabled, DataSize maxInMemorySize) {
    public Protobuf {
      maxInMemorySize =
          maxInMemorySize != null && maxInMemorySize.toBytes() > 0
              ? maxInMemorySize
              : DEFAULT_MAX_IN_MEMORY_SIZE;
    }
  }

  /**
   * Micrometer/OTel client observation configuration.
   *
   * @param enabled whether ObservationRegistry and W3C traceparent propagation are wired
   */
  public record Observability(boolean enabled) {}

  /**
   * Per-named-client override configuration under {@code gsswain.webclient.clients.<name>.*}.
   *
   * @param baseUrl optional base URL
   * @param timeouts optional timeout overrides
   * @param http2 optional HTTP/2 overrides
   */
  public record ClientOverride(String baseUrl, Timeouts timeouts, Http2 http2) {}
}
