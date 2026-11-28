package io.github.gsswain.starters.redis.observability;

import io.github.gsswain.starters.redis.RedisStarterProperties;
import io.lettuce.core.metrics.MicrometerCommandLatencyRecorder;
import io.lettuce.core.metrics.MicrometerOptions;
import io.lettuce.core.resource.ClientResources;
import io.lettuce.core.tracing.MicrometerTracing;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.data.redis.autoconfigure.ClientResourcesBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * Configures Lettuce {@link ClientResources} with Micrometer command latency metrics and
 * OpenTelemetry/Micrometer {@link ObservationRegistry} tracing (with sanitized arguments).
 */
@AutoConfiguration
@ConditionalOnClass({ClientResources.class, ObservationRegistry.class})
@ConditionalOnProperty(
    prefix = "gsswain.redis",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class LettuceObservabilityAutoConfiguration {

  /**
   * Registers a {@link ClientResourcesBuilderCustomizer} attaching Micrometer metrics and tracing.
   *
   * @param properties redis starter properties
   * @param meterRegistryProvider optional Micrometer meter registry
   * @param observationRegistryProvider optional Micrometer observation registry
   * @return Lettuce client resources customizer
   */
  @Bean
  @ConditionalOnMissingBean(name = "gsswainLettuceObservabilityCustomizer")
  public ClientResourcesBuilderCustomizer gsswainLettuceObservabilityCustomizer(
      RedisStarterProperties properties,
      ObjectProvider<MeterRegistry> meterRegistryProvider,
      ObjectProvider<ObservationRegistry> observationRegistryProvider) {
    return builder -> {
      if (properties.observability().metricsEnabled()) {
        MeterRegistry meterRegistry = meterRegistryProvider.getIfAvailable();
        if (meterRegistry != null) {
          builder.commandLatencyRecorder(
              new MicrometerCommandLatencyRecorder(meterRegistry, MicrometerOptions.create()));
        }
      }
      if (properties.observability().tracingEnabled()) {
        ObservationRegistry observationRegistry = observationRegistryProvider.getIfAvailable();
        if (observationRegistry != null) {
          builder.tracing(new MicrometerTracing(observationRegistry, "redis"));
        }
      }
    };
  }
}
