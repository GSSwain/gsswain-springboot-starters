package io.github.gsswain.starters.web;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Registers lowest-precedence Spring MVC defaults for HTTP/2 ({@code server.http2.enabled=true})
 * and RFC 7807 ProblemDetail ({@code spring.mvc.problemdetails.enabled=true}). Any explicit
 * consumer configuration in {@code application.yml} or environment variables takes precedence.
 */
public class WebDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-web-defaults";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    Map<String, Object> defaults = new LinkedHashMap<>();

    boolean http2Enabled =
        environment.getProperty("gsswain.web.http2.enabled", Boolean.class, true);
    if (http2Enabled) {
      defaults.put("server.http2.enabled", "true");
    }

    boolean problemDetailsEnabled =
        environment.getProperty("gsswain.web.problem-details.enabled", Boolean.class, true);
    if (problemDetailsEnabled) {
      defaults.put("spring.mvc.problemdetails.enabled", "true");
    }

    if (!defaults.isEmpty()) {
      environment
          .getPropertySources()
          .addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
    }
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
