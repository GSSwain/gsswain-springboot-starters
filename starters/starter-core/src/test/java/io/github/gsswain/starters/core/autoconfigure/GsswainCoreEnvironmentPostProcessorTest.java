package io.github.gsswain.starters.core.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class GsswainCoreEnvironmentPostProcessorTest {

  private final GsswainCoreEnvironmentPostProcessor processor =
      new GsswainCoreEnvironmentPostProcessor();

  @Test
  void injectsLowestPrecedenceDefaults() {
    StandardEnvironment env = new StandardEnvironment();
    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    assertThat(env.getProperty("spring.threads.virtual.enabled")).isEqualTo("true");
    assertThat(env.getProperty("management.endpoints.web.exposure.include"))
        .isEqualTo("health,info,prometheus");
    assertThat(env.getProperty("management.endpoint.health.probes.enabled")).isEqualTo("true");
    assertThat(env.getProperty("management.endpoint.health.show-details"))
        .isEqualTo("when-authorized");
    assertThat(env.getProperty("management.tracing.propagation.type")).isEqualTo("w3c");
    assertThat(env.getProperty("management.tracing.sampling.probability")).isEqualTo("1.0");
    assertThat(env.getProperty("logging.config"))
        .isEqualTo(GsswainCoreEnvironmentPostProcessor.GCP_JSON_LOGBACK_CONFIG);
  }

  @Test
  void switchesToConsoleLoggingWhenConfigured() {
    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources()
        .addFirst(
            new MapPropertySource(
                "user",
                Map.of(
                    "gsswain.core.logging.format",
                    "CONSOLE",
                    "gsswain.core.tracing.sampling-probability",
                    "0.25")));

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(env.getProperty("logging.config"))
        .isEqualTo(GsswainCoreEnvironmentPostProcessor.CONSOLE_LOGBACK_CONFIG);
    assertThat(env.getProperty("management.tracing.sampling.probability")).isEqualTo("0.25");
  }

  @Test
  void userPropertiesAlwaysOverrideDefaults() {
    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources()
        .addFirst(
            new MapPropertySource(
                "user",
                Map.of(
                    "spring.threads.virtual.enabled",
                    "false",
                    "logging.config",
                    "classpath:custom-logback.xml")));

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(env.getProperty("spring.threads.virtual.enabled")).isEqualTo("false");
    assertThat(env.getProperty("logging.config")).isEqualTo("classpath:custom-logback.xml");
  }

  @Test
  void skipsWhenCoreDisabled() {
    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources()
        .addFirst(new MapPropertySource("user", Map.of("gsswain.core.enabled", "false")));

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(
            env.getPropertySources()
                .contains(GsswainCoreEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
    assertThat(env.getProperty("spring.threads.virtual.enabled")).isNull();
  }
}
