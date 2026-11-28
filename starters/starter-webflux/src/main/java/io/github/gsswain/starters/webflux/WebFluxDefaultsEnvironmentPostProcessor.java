package io.github.gsswain.starters.webflux;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Registers lowest-precedence WebFlux defaults for HTTP/2 ({@code server.http2.enabled=true}),
 * Reactor automatic context propagation ({@code spring.reactor.context-propagation=auto}), and RFC
 * 7807 ProblemDetail ({@code spring.webflux.problemdetails.enabled=true}).
 */
public class WebFluxDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-webflux-defaults";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    Map<String, Object> defaults = new LinkedHashMap<>();

    if (environment.getProperty("gsswain.webflux.http2.enabled", Boolean.class, true)) {
      defaults.put("server.http2.enabled", "true");
    }
    if (environment.getProperty("gsswain.webflux.problem-details.enabled", Boolean.class, true)) {
      defaults.put("spring.webflux.problemdetails.enabled", "true");
    }
    if (environment.getProperty(
        "gsswain.webflux.context-propagation.enabled", Boolean.class, true)) {
      defaults.put("spring.reactor.context-propagation", "auto");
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
