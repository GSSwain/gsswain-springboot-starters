package io.github.gsswain.starters.core.autoconfigure;

import io.github.gsswain.starters.core.observability.CommonMetricsTagsCustomizer;
import io.github.gsswain.starters.core.properties.GsswainCoreProperties;
import io.micrometer.core.instrument.MeterRegistry;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.core.env.Environment;

/** Core auto-configuration for {@code springboot-starter-core}. */
@AutoConfiguration
@EnableConfigurationProperties(GsswainCoreProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.core",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class GsswainCoreAutoConfiguration {

  /**
   * Registers common Micrometer tags ({@code application}, {@code environment}) unless overridden.
   *
   * @param properties core starter properties
   * @param environment active Spring environment
   * @return meter registry customizer
   */
  @Bean
  @ConditionalOnClass(MeterRegistry.class)
  @ConditionalOnMissingBean(name = "gsswainCommonMetricsTagsCustomizer")
  public MeterRegistryCustomizer<MeterRegistry> gsswainCommonMetricsTagsCustomizer(
      GsswainCoreProperties properties, Environment environment) {
    String appName = environment.getProperty("spring.application.name", "unknown");
    return new CommonMetricsTagsCustomizer(appName, properties.environment());
  }
}
