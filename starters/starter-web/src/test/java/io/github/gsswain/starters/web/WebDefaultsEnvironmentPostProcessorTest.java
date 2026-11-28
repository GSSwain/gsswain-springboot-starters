package io.github.gsswain.starters.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.mock.env.MockEnvironment;

class WebDefaultsEnvironmentPostProcessorTest {

  private final WebDefaultsEnvironmentPostProcessor processor =
      new WebDefaultsEnvironmentPostProcessor();

  @Test
  void registersHttp2AndProblemDetailsDefaultsWithLowestPrecedence() {
    MockEnvironment env = new MockEnvironment();

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(env.getProperty("server.http2.enabled")).isEqualTo("true");
    assertThat(env.getProperty("spring.mvc.problemdetails.enabled")).isEqualTo("true");
    assertThat(
            env.getPropertySources()
                .contains(WebDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isTrue();
    assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
  }

  @Test
  void explicitConsumerPropertiesTakePrecedenceOverStarterDefaults() {
    MockEnvironment env = new MockEnvironment();
    env.getPropertySources()
        .addFirst(
            new MapPropertySource(
                "consumer",
                Map.of(
                    "server.http2.enabled", "false",
                    "spring.mvc.problemdetails.enabled", "false")));

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(env.getProperty("server.http2.enabled")).isEqualTo("false");
    assertThat(env.getProperty("spring.mvc.problemdetails.enabled")).isEqualTo("false");
  }

  @Test
  void respectsOptOutFlagsForHttp2AndProblemDetails() {
    MockEnvironment env = new MockEnvironment();
    env.setProperty("gsswain.web.http2.enabled", "false");
    env.setProperty("gsswain.web.problem-details.enabled", "false");

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(env.getProperty("server.http2.enabled")).isNull();
    assertThat(env.getProperty("spring.mvc.problemdetails.enabled")).isNull();
    assertThat(
            env.getPropertySources()
                .contains(WebDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
  }
}
