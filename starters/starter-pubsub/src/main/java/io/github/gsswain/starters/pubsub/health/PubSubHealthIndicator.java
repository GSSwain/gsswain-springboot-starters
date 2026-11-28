package io.github.gsswain.starters.pubsub.health;

import com.google.cloud.spring.pubsub.PubSubAdmin;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Supplier;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

/**
 * Spring Boot 4 Actuator {@link HealthIndicator} verifying Google Cloud Pub/Sub connectivity within
 * a bounded timeout.
 */
public final class PubSubHealthIndicator implements HealthIndicator {

  private final Supplier<String> probe;
  private final Duration timeout;
  private final String probeTarget;

  public PubSubHealthIndicator(PubSubAdmin pubSubAdmin, Duration timeout, String probeTopic) {
    Objects.requireNonNull(pubSubAdmin, "pubSubAdmin must not be null");
    this.timeout = Objects.requireNonNull(timeout, "timeout must not be null");
    String normalizedTopic = probeTopic == null ? "" : probeTopic.trim();
    if (!normalizedTopic.isEmpty()) {
      this.probeTarget = "topic:" + normalizedTopic;
      this.probe =
          () -> {
            var topic = pubSubAdmin.getTopic(normalizedTopic);
            if (topic == null) {
              throw new IllegalStateException("Pub/Sub probe topic not found: " + normalizedTopic);
            }
            return topic.getName();
          };
    } else {
      this.probeTarget = "listTopics";
      this.probe = () -> "topics:" + pubSubAdmin.listTopics().size();
    }
  }

  PubSubHealthIndicator(Supplier<String> probe, Duration timeout, String probeTarget) {
    this.probe = Objects.requireNonNull(probe, "probe must not be null");
    this.timeout = Objects.requireNonNull(timeout, "timeout must not be null");
    this.probeTarget = Objects.requireNonNull(probeTarget, "probeTarget must not be null");
  }

  @Override
  public Health health() {
    try {
      String probeResult =
          CompletableFuture.supplyAsync(probe)
              .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
              .join();
      return Health.up().withDetail("probe", probeTarget).withDetail("result", probeResult).build();
    } catch (Exception ex) {
      Throwable root = ex.getCause() != null ? ex.getCause() : ex;
      return Health.down(root).withDetail("probe", probeTarget).build();
    }
  }
}
