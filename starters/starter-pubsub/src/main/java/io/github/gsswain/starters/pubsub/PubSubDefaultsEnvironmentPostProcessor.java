package io.github.gsswain.starters.pubsub;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.convert.DurationStyle;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Registers lowest-precedence Spring Cloud GCP Pub/Sub publisher and subscriber defaults so
 * explicit consumer {@code application.yml} settings always take precedence.
 */
public class PubSubDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-pubsub-defaults";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    boolean enabled = environment.getProperty("gsswain.pubsub.enabled", Boolean.class, true);
    if (!enabled) {
      return;
    }

    long batchCount =
        environment.getProperty("gsswain.pubsub.publisher.batch-element-count", Long.class, 100L);
    Duration batchDelay =
        getDurationProperty(
            environment, "gsswain.pubsub.publisher.batch-delay-threshold", Duration.ofMillis(10));
    Duration totalTimeout =
        getDurationProperty(
            environment, "gsswain.pubsub.publisher.total-timeout", Duration.ofSeconds(30));

    int parallelPullCount =
        environment.getProperty("gsswain.pubsub.subscriber.parallel-pull-count", Integer.class, 2);
    Duration maxAckExt =
        getDurationProperty(
            environment,
            "gsswain.pubsub.subscriber.max-ack-extension-period",
            Duration.ofMinutes(5));
    long maxOutstanding =
        environment.getProperty(
            "gsswain.pubsub.subscriber.max-outstanding-element-count", Long.class, 1000L);

    long totalTimeoutSeconds = Math.max(1L, totalTimeout.toSeconds());
    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put("spring.cloud.gcp.pubsub.publisher.batching.element-count-threshold", batchCount);
    defaults.put(
        "spring.cloud.gcp.pubsub.publisher.batching.delay-threshold-seconds",
        Math.max(1L, batchDelay.toSeconds()));
    defaults.put(
        "spring.cloud.gcp.pubsub.publisher.retry.total-timeout-seconds", totalTimeoutSeconds);
    defaults.put("spring.cloud.gcp.pubsub.publisher.retry.initial-retry-delay-seconds", 1L);
    defaults.put("spring.cloud.gcp.pubsub.publisher.retry.retry-delay-multiplier", 1.3d);
    defaults.put(
        "spring.cloud.gcp.pubsub.publisher.retry.max-retry-delay-seconds",
        Math.min(10L, totalTimeoutSeconds));
    defaults.put(
        "spring.cloud.gcp.pubsub.publisher.retry.initial-rpc-timeout-seconds",
        Math.min(5L, totalTimeoutSeconds));
    defaults.put("spring.cloud.gcp.pubsub.publisher.retry.rpc-timeout-multiplier", 1.0d);
    defaults.put(
        "spring.cloud.gcp.pubsub.publisher.retry.max-rpc-timeout-seconds",
        Math.max(5L, totalTimeoutSeconds));
    defaults.put("spring.cloud.gcp.pubsub.publisher.retry.max-attempts", 3);
    defaults.put("spring.cloud.gcp.pubsub.subscriber.parallel-pull-count", parallelPullCount);
    defaults.put(
        "spring.cloud.gcp.pubsub.subscriber.max-ack-extension-period",
        Math.max(1L, maxAckExt.toSeconds()));
    defaults.put(
        "spring.cloud.gcp.pubsub.subscriber.flow-control.max-outstanding-element-count",
        maxOutstanding);

    environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
  }

  private static Duration getDurationProperty(
      ConfigurableEnvironment environment, String key, Duration defaultValue) {
    String raw = environment.getProperty(key);
    if (raw == null || raw.isBlank()) {
      return defaultValue;
    }
    return DurationStyle.detectAndParse(raw.trim());
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
