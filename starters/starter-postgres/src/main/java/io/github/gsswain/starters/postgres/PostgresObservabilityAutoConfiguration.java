package io.github.gsswain.starters.postgres;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.metrics.micrometer.MicrometerMetricsTrackerFactory;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.beans.BeansException;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;

/** Wires Micrometer {@link MicrometerMetricsTrackerFactory} onto {@link HikariDataSource} beans. */
@AutoConfiguration
@ConditionalOnClass({HikariDataSource.class, MeterRegistry.class})
@ConditionalOnProperty(
    prefix = "gsswain.postgres",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class PostgresObservabilityAutoConfiguration {

  /**
   * Attaches a {@link MicrometerMetricsTrackerFactory} to any {@link HikariDataSource} that does
   * not already have a custom metrics tracker configured.
   *
   * @param registryProvider lazy provider for the active {@link MeterRegistry}
   * @return Hikari Micrometer metrics post-processor
   */
  @Bean
  @ConditionalOnProperty(
      prefix = "gsswain.postgres.observability",
      name = "metrics-enabled",
      havingValue = "true",
      matchIfMissing = true)
  @ConditionalOnMissingBean(name = "hikariMetricsBeanPostProcessor")
  public static BeanPostProcessor hikariMetricsBeanPostProcessor(
      ObjectProvider<MeterRegistry> registryProvider) {
    return new BeanPostProcessor() {
      @Override
      public Object postProcessBeforeInitialization(Object bean, String beanName)
          throws BeansException {
        if (bean instanceof HikariDataSource hikari
            && hikari.getMetricsTrackerFactory() == null
            && hikari.getMetricRegistry() == null) {
          MeterRegistry registry = registryProvider.getIfAvailable();
          if (registry != null) {
            hikari.setMetricsTrackerFactory(new MicrometerMetricsTrackerFactory(registry));
          }
        }
        return bean;
      }
    };
  }
}
