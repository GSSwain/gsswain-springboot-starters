package io.github.gsswain.starters.pubsub;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for {@code springboot-starter-pubsub}.
 *
 * @param enabled master switch enabling or disabling starter auto-configuration
 * @param serializer default payload serializer format ({@code JSON} or {@code PROTOBUF})
 * @param tracing W3C trace context propagation settings
 * @param publisher default publisher batching and timeout settings
 * @param subscriber default subscriber pull and flow-control settings
 * @param health Actuator health indicator settings
 */
@ConfigurationProperties(prefix = "gsswain.pubsub")
public record PubSubStarterProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("JSON") SerializerType serializer,
    @DefaultValue Tracing tracing,
    @DefaultValue Publisher publisher,
    @DefaultValue Subscriber subscriber,
    @DefaultValue Health health) {

  public PubSubStarterProperties {
    if (serializer == null) {
      serializer = SerializerType.JSON;
    }
    if (tracing == null) {
      tracing = new Tracing(true, false);
    }
    if (publisher == null) {
      publisher = new Publisher(100L, Duration.ofMillis(10), Duration.ofSeconds(30));
    }
    if (subscriber == null) {
      subscriber = new Subscriber(2, Duration.ofMinutes(5), 1000L);
    }
    if (health == null) {
      health = new Health(true, Duration.ofSeconds(3), "");
    }
  }

  public enum SerializerType {
    JSON,
    PROTOBUF
  }

  public record Tracing(
      @DefaultValue("true") boolean enabled, @DefaultValue("false") boolean propagateBaggage) {}

  public record Publisher(
      @DefaultValue("100") long batchElementCount,
      @DefaultValue("10ms") Duration batchDelayThreshold,
      @DefaultValue("30s") Duration totalTimeout) {

    public Publisher {
      if (batchElementCount <= 0) {
        throw new IllegalArgumentException(
            "gsswain.pubsub.publisher.batch-element-count must be positive");
      }
      if (batchDelayThreshold == null
          || batchDelayThreshold.isZero()
          || batchDelayThreshold.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.pubsub.publisher.batch-delay-threshold must be positive");
      }
      if (totalTimeout == null || totalTimeout.isZero() || totalTimeout.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.pubsub.publisher.total-timeout must be positive");
      }
    }
  }

  public record Subscriber(
      @DefaultValue("2") int parallelPullCount,
      @DefaultValue("5m") Duration maxAckExtensionPeriod,
      @DefaultValue("1000") long maxOutstandingElementCount) {

    public Subscriber {
      if (parallelPullCount <= 0) {
        throw new IllegalArgumentException(
            "gsswain.pubsub.subscriber.parallel-pull-count must be positive");
      }
      if (maxAckExtensionPeriod == null
          || maxAckExtensionPeriod.isZero()
          || maxAckExtensionPeriod.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.pubsub.subscriber.max-ack-extension-period must be positive");
      }
      if (maxOutstandingElementCount <= 0) {
        throw new IllegalArgumentException(
            "gsswain.pubsub.subscriber.max-outstanding-element-count must be positive");
      }
    }
  }

  public record Health(
      @DefaultValue("true") boolean enabled,
      @DefaultValue("3s") Duration timeout,
      @DefaultValue("") String probeTopic) {

    public Health {
      if (timeout == null || timeout.isZero() || timeout.isNegative()) {
        throw new IllegalArgumentException("gsswain.pubsub.health.timeout must be positive");
      }
      if (probeTopic == null) {
        probeTopic = "";
      }
    }
  }
}
