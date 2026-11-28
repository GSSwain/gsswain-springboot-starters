package io.github.gsswain.starters.spanner.test;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Registers lowest-precedence Spanner emulator enablement flags before
 * {@code @ConditionalOnProperty} evaluation so Spring Cloud GCP's Spanner emulator
 * auto-configuration activates; {@link SpannerTestcontainersAutoConfiguration}'s {@code
 * DynamicPropertyRegistrar} then supplies the live Testcontainers gRPC endpoint at highest
 * precedence.
 */
public class SpannerEmulatorDefaultsEnvironmentPostProcessor
    implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-spanner-test-emulator-defaults";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    boolean enabled = environment.getProperty("gsswain.spanner.test.enabled", Boolean.class, true);
    if (!enabled) {
      return;
    }
    environment
        .getPropertySources()
        .addLast(
            new MapPropertySource(
                PROPERTY_SOURCE_NAME, Map.of("spring.cloud.gcp.spanner.emulator.enabled", "true")));
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
