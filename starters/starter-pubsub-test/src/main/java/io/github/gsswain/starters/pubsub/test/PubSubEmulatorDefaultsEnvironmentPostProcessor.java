package io.github.gsswain.starters.pubsub.test;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Registers a lowest-precedence placeholder {@code spring.cloud.gcp.pubsub.emulator-host} property
 * before {@code @ConditionalOnProperty} evaluation so Spring Cloud GCP's emulator
 * auto-configuration activates; {@link PubSubTestcontainersAutoConfiguration}'s {@code
 * DynamicPropertyRegistrar} then overrides it at highest precedence with the live Testcontainers
 * endpoint.
 */
public class PubSubEmulatorDefaultsEnvironmentPostProcessor
    implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-pubsub-test-emulator-defaults";
  static final String PLACEHOLDER_HOST = "localhost:8085";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    boolean enabled = environment.getProperty("gsswain.pubsub.test.enabled", Boolean.class, true);
    if (!enabled) {
      return;
    }
    environment
        .getPropertySources()
        .addLast(
            new MapPropertySource(
                PROPERTY_SOURCE_NAME,
                Map.of("spring.cloud.gcp.pubsub.emulator-host", PLACEHOLDER_HOST)));
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
