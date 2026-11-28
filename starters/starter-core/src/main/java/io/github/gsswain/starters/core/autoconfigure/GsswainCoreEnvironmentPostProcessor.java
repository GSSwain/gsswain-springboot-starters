package io.github.gsswain.starters.core.autoconfigure;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Registers lowest-precedence defaults for Virtual Threads, Actuator health probes/Prometheus, W3C
 * tracing propagation, and GCP Cloud Logging JSON format. Any explicit consumer property in {@code
 * application.yml} or environment variables takes precedence.
 */
public class GsswainCoreEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-core-defaults";
  static final String GCP_JSON_LOGBACK_CONFIG =
      "classpath:io/github/gsswain/starters/core/logging/logback-gcp-json.xml";
  static final String CONSOLE_LOGBACK_CONFIG =
      "classpath:io/github/gsswain/starters/core/logging/logback-console.xml";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    boolean enabled = environment.getProperty("gsswain.core.enabled", Boolean.class, true);
    if (!enabled) {
      return;
    }

    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put("spring.threads.virtual.enabled", "true");
    defaults.put("management.endpoints.web.exposure.include", "health,info,prometheus");
    defaults.put("management.endpoint.health.probes.enabled", "true");
    defaults.put("management.endpoint.health.show-details", "when-authorized");
    defaults.put("management.tracing.propagation.type", "w3c");

    String sampling = environment.getProperty("gsswain.core.tracing.sampling-probability", "1.0");
    defaults.put("management.tracing.sampling.probability", sampling);

    if (!environment.containsProperty("logging.config")) {
      String format = environment.getProperty("gsswain.core.logging.format", "JSON");
      String config =
          "CONSOLE".equalsIgnoreCase(format) ? CONSOLE_LOGBACK_CONFIG : GCP_JSON_LOGBACK_CONFIG;
      defaults.put("logging.config", config);
    }

    environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
