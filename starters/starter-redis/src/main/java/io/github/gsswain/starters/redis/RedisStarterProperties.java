package io.github.gsswain.starters.redis;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Configuration properties for {@code springboot-starter-redis} under {@code gsswain.redis.*}. */
@ConfigurationProperties(prefix = "gsswain.redis")
public record RedisStarterProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue Timeouts timeouts,
    @DefaultValue Tls tls,
    @DefaultValue Auth auth,
    @DefaultValue Serializer serializer,
    @DefaultValue Cache cache,
    @DefaultValue Observability observability) {

  public RedisStarterProperties {
    if (timeouts == null) {
      timeouts = new Timeouts(Duration.ofSeconds(2), Duration.ofSeconds(2), Duration.ofMillis(100));
    }
    if (tls == null) {
      tls = new Tls(false, null, true);
    }
    if (auth == null) {
      auth = new Auth(AuthMode.NONE, "default");
    }
    if (serializer == null) {
      serializer = new Serializer(SerializerFormat.JSON);
    }
    if (cache == null) {
      cache = new Cache(Duration.ofMinutes(10), null, false);
    }
    if (observability == null) {
      observability = new Observability(true, true);
    }
  }

  /** Memorystore authentication mode. */
  public enum AuthMode {
    NONE,
    PASSWORD,
    GCP_IAM
  }

  /** Value serializer preset. */
  public enum SerializerFormat {
    JSON,
    PROTOBUF,
    STRING
  }

  /** Lettuce timeout settings. */
  public record Timeouts(
      @DefaultValue("2s") Duration connect,
      @DefaultValue("2s") Duration command,
      @DefaultValue("100ms") Duration shutdown) {
    public Timeouts {
      if (connect == null) {
        connect = Duration.ofSeconds(2);
      }
      if (command == null) {
        command = Duration.ofSeconds(2);
      }
      if (shutdown == null) {
        shutdown = Duration.ofMillis(100);
      }
      if (connect.isNegative() || connect.isZero()) {
        throw new IllegalArgumentException("connect timeout must be positive");
      }
      if (command.isNegative() || command.isZero()) {
        throw new IllegalArgumentException("command timeout must be positive");
      }
      if (shutdown.isNegative()) {
        throw new IllegalArgumentException("shutdown timeout must not be negative");
      }
    }
  }

  /** Memorystore TLS configuration. */
  public record Tls(
      @DefaultValue("false") boolean enabled,
      String caCertificate,
      @DefaultValue("true") boolean verifyPeer) {}

  /** Memorystore authentication configuration. */
  public record Auth(
      @DefaultValue("NONE") AuthMode mode, @DefaultValue("default") String iamUsername) {
    public Auth {
      if (mode == null) {
        mode = AuthMode.NONE;
      }
      if (iamUsername == null || iamUsername.isBlank()) {
        iamUsername = "default";
      }
    }
  }

  /** Serializer format configuration. */
  public record Serializer(@DefaultValue("JSON") SerializerFormat format) {
    public Serializer {
      if (format == null) {
        format = SerializerFormat.JSON;
      }
    }
  }

  /** Spring Cache defaults backed by Redis. */
  public record Cache(
      @DefaultValue("10m") Duration defaultTtl,
      String keyPrefix,
      @DefaultValue("false") boolean cacheNullValues) {
    public Cache {
      if (defaultTtl == null) {
        defaultTtl = Duration.ofMinutes(10);
      }
      if (defaultTtl.isNegative()) {
        throw new IllegalArgumentException("defaultTtl must not be negative");
      }
    }
  }

  /** Lettuce Micrometer metrics and OpenTelemetry tracing toggles. */
  public record Observability(
      @DefaultValue("true") boolean metricsEnabled, @DefaultValue("true") boolean tracingEnabled) {}
}
