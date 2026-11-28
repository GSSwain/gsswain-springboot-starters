package io.github.gsswain.starters.core.observability;

import io.micrometer.core.instrument.MeterRegistry;
import java.util.Objects;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;

/** Applies standard {@code application} and {@code environment} tags to all Micrometer meters. */
public class CommonMetricsTagsCustomizer implements MeterRegistryCustomizer<MeterRegistry> {

  private final String applicationName;
  private final String environment;

  /**
   * Creates a new customizer applying common tags to a {@link MeterRegistry}.
   *
   * @param applicationName logical service name
   * @param environment deployment environment label
   */
  public CommonMetricsTagsCustomizer(String applicationName, String environment) {
    this.applicationName = Objects.requireNonNull(applicationName, "applicationName");
    this.environment = Objects.requireNonNull(environment, "environment");
  }

  @Override
  public void customize(MeterRegistry registry) {
    registry.config().commonTags("application", applicationName, "environment", environment);
  }
}
