package io.github.gsswain.starters.spanner;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.DatabaseId;
import com.google.cloud.spanner.Spanner;
import com.google.cloud.spring.autoconfigure.spanner.GcpSpannerAutoConfiguration;
import com.google.cloud.spring.data.spanner.core.SpannerTemplate;
import com.google.cloud.spring.data.spanner.core.admin.DatabaseIdProvider;
import io.github.gsswain.starters.spanner.health.SpannerHealthIndicator;
import io.github.gsswain.starters.spanner.observability.SpannerObservationHelper;
import io.micrometer.observation.ObservationRegistry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;

/**
 * Spring Boot 4 auto-configuration for {@code springboot-starter-spanner} registering
 * observability, {@link DatabaseClient}, and Actuator health beans after {@link
 * GcpSpannerAutoConfiguration}.
 */
@AutoConfiguration(after = GcpSpannerAutoConfiguration.class)
@ConditionalOnClass(SpannerTemplate.class)
@ConditionalOnProperty(
    prefix = "gsswain.spanner",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(SpannerStarterProperties.class)
public class SpannerStarterAutoConfiguration {

  @Bean
  @ConditionalOnBean({Spanner.class, DatabaseId.class})
  @ConditionalOnMissingBean
  public DatabaseClient spannerDatabaseClientFromId(Spanner spanner, DatabaseId databaseId) {
    return spanner.getDatabaseClient(databaseId);
  }

  @Bean
  @ConditionalOnBean({Spanner.class, DatabaseIdProvider.class})
  @ConditionalOnMissingBean
  public DatabaseClient spannerDatabaseClient(
      Spanner spanner, DatabaseIdProvider databaseIdProvider) {
    return spanner.getDatabaseClient(databaseIdProvider.get());
  }

  @Bean
  @ConditionalOnMissingBean
  public SpannerObservationHelper spannerObservationHelper(
      SpannerStarterProperties properties,
      ObjectProvider<ObservationRegistry> observationRegistryProvider) {
    return new SpannerObservationHelper(
        observationRegistryProvider.getIfAvailable(), properties.observability().recordStatement());
  }

  @Bean
  @ConditionalOnClass(HealthIndicator.class)
  @ConditionalOnBean(DatabaseClient.class)
  @ConditionalOnProperty(
      prefix = "gsswain.spanner.health",
      name = "enabled",
      havingValue = "true",
      matchIfMissing = true)
  @ConditionalOnMissingBean(name = "gsswainSpannerHealthIndicator")
  public SpannerHealthIndicator gsswainSpannerHealthIndicator(
      DatabaseClient databaseClient, SpannerStarterProperties properties) {
    var health = properties.health();
    return new SpannerHealthIndicator(databaseClient, health.query(), health.timeout());
  }
}
