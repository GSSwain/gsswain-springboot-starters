package io.github.gsswain.starters.spanner;

import com.google.cloud.spanner.SessionPoolOptions;
import com.google.cloud.spring.autoconfigure.spanner.GcpSpannerAutoConfiguration;
import com.google.cloud.spring.data.spanner.core.SpannerTemplate;
import com.google.gson.Gson;
import io.github.gsswain.starters.spanner.observability.SpannerOpenTelemetryCustomizer;
import io.opentelemetry.api.OpenTelemetry;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/**
 * Early Spring Boot 4 auto-configuration for {@code springboot-starter-spanner} that registers
 * tuned {@link SessionPoolOptions} and {@link SpannerOptionsConfiguration} before {@link
 * GcpSpannerAutoConfiguration} initializes the Spanner client.
 */
@AutoConfiguration(before = GcpSpannerAutoConfiguration.class)
@ConditionalOnClass(SpannerTemplate.class)
@ConditionalOnProperty(
    prefix = "gsswain.spanner",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(SpannerStarterProperties.class)
public class SpannerOptionsAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public SpannerOpenTelemetryCustomizer spannerOpenTelemetryCustomizer(
      SpannerStarterProperties properties, ObjectProvider<OpenTelemetry> openTelemetryProvider) {
    return new SpannerOpenTelemetryCustomizer(
        properties.observability(), openTelemetryProvider.getIfAvailable());
  }

  @Bean
  @ConditionalOnMissingBean
  public SpannerOptionsConfiguration spannerOptionsConfiguration(
      SpannerStarterProperties properties,
      ObjectProvider<SpannerOpenTelemetryCustomizer> otelCustomizerProvider) {
    return new SpannerOptionsConfiguration(properties, otelCustomizerProvider.getIfAvailable());
  }

  @Bean
  @ConditionalOnMissingBean
  public SessionPoolOptions spannerSessionPoolOptions(
      SpannerOptionsConfiguration optionsConfiguration) {
    return optionsConfiguration.buildSessionPoolOptions();
  }

  /**
   * Spring Boot 4 modularized {@code GsonAutoConfiguration} out of {@code
   * spring-boot-autoconfigure}, while Spring Cloud GCP's {@code spannerMappingContext} requires a
   * {@link Gson} bean.
   */
  @Bean
  @ConditionalOnClass(Gson.class)
  @ConditionalOnMissingBean
  public Gson spannerGson() {
    return new Gson();
  }
}
