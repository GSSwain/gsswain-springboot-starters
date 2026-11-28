package io.github.gsswain.starters.pubsub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

class PubSubDefaultsAndPropertiesTest {

  @Test
  void defaultsEnvironmentPostProcessorAppliesLowestPrecedenceDefaults() {
    var processor = new PubSubDefaultsEnvironmentPostProcessor();
    assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);

    var env = new MockEnvironment();
    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(
            env.getPropertySources()
                .contains(PubSubDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isTrue();
    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.publisher.batching.element-count-threshold", Long.class))
        .isEqualTo(100L);
    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.publisher.batching.delay-threshold-seconds", Long.class))
        .isEqualTo(1L);
    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.publisher.retry.total-timeout-seconds", Long.class))
        .isEqualTo(30L);
    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.subscriber.parallel-pull-count", Integer.class))
        .isEqualTo(2);
    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.subscriber.max-ack-extension-period", Long.class))
        .isEqualTo(300L);
    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.subscriber.flow-control.max-outstanding-element-count",
                Long.class))
        .isEqualTo(1000L);
  }

  @Test
  void explicitConsumerPropertiesOverrideDefaults() {
    var processor = new PubSubDefaultsEnvironmentPostProcessor();
    var env = new MockEnvironment();
    env.getPropertySources()
        .addFirst(
            new MapPropertySource(
                "user",
                java.util.Map.of(
                    "spring.cloud.gcp.pubsub.subscriber.parallel-pull-count",
                    "8",
                    "gsswain.pubsub.publisher.batch-delay-threshold",
                    "5s")));

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.subscriber.parallel-pull-count", Integer.class))
        .isEqualTo(8);
    assertThat(
            env.getProperty(
                "spring.cloud.gcp.pubsub.publisher.batching.delay-threshold-seconds", Long.class))
        .isEqualTo(5L);
  }

  @Test
  void disabledPropertySkipsDefaults() {
    var processor = new PubSubDefaultsEnvironmentPostProcessor();
    var env = new MockEnvironment().withProperty("gsswain.pubsub.enabled", "false");

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(
            env.getPropertySources()
                .contains(PubSubDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
  }

  @Test
  void propertiesNormalizeNullsAndValidateBounds() {
    var defaulted = new PubSubStarterProperties(true, null, null, null, null, null);
    assertThat(defaulted.serializer()).isEqualTo(PubSubStarterProperties.SerializerType.JSON);
    assertThat(defaulted.tracing().enabled()).isTrue();
    assertThat(defaulted.tracing().propagateBaggage()).isFalse();
    assertThat(defaulted.publisher().batchElementCount()).isEqualTo(100L);
    assertThat(defaulted.subscriber().parallelPullCount()).isEqualTo(2);
    assertThat(defaulted.health().probeTopic()).isEmpty();

    var healthWithNullTopic = new PubSubStarterProperties.Health(true, Duration.ofSeconds(1), null);
    assertThat(healthWithNullTopic.probeTopic()).isEmpty();

    assertThatThrownBy(() ->
            new PubSubStarterProperties.Publisher(0, Duration.ofMillis(10), Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new PubSubStarterProperties.Publisher(1, Duration.ZERO, Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new PubSubStarterProperties.Publisher(1, Duration.ofMillis(10), Duration.ofSeconds(-1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PubSubStarterProperties.Subscriber(0, Duration.ofMinutes(1), 10))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PubSubStarterProperties.Subscriber(1, Duration.ZERO, 10))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PubSubStarterProperties.Subscriber(1, Duration.ofMinutes(1), 0))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PubSubStarterProperties.Health(true, Duration.ZERO, ""))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
