package io.github.gsswain.starters.postgres;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Injects lowest-precedence HikariCP, Flyway, and JDBC tracing defaults so explicit consumer
 * properties in {@code application.yml} always win.
 */
public class PostgresDefaultsEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-postgres-defaults";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    boolean enabled = environment.getProperty("gsswain.postgres.enabled", Boolean.class, true);
    if (!enabled) {
      return;
    }

    Map<String, Object> defaults = new LinkedHashMap<>();
    defaults.put(
        "spring.datasource.hikari.maximum-pool-size",
        environment.getProperty("gsswain.postgres.pool.maximum-pool-size", "10"));
    defaults.put(
        "spring.datasource.hikari.minimum-idle",
        environment.getProperty("gsswain.postgres.pool.minimum-idle", "2"));
    defaults.put("spring.datasource.hikari.connection-timeout", "5000");
    defaults.put("spring.datasource.hikari.idle-timeout", "600000");
    defaults.put("spring.datasource.hikari.max-lifetime", "1500000");
    defaults.put("spring.datasource.hikari.keepalive-time", "120000");
    defaults.put("spring.datasource.hikari.leak-detection-threshold", "30000");

    defaults.put(
        "spring.flyway.enabled",
        environment.getProperty("gsswain.postgres.flyway.enabled", "true"));
    defaults.put(
        "spring.flyway.validate-on-migrate",
        environment.getProperty("gsswain.postgres.flyway.validate-on-migrate", "true"));
    defaults.put(
        "spring.flyway.baseline-on-migrate",
        environment.getProperty("gsswain.postgres.flyway.baseline-on-migrate", "false"));

    defaults.put(
        "jdbc.datasource-proxy.query.enable-logging",
        environment.getProperty(
            "gsswain.postgres.observability.include-parameter-values", "false"));
    defaults.put(
        "jdbc.datasource-proxy.enabled",
        environment.getProperty("gsswain.postgres.observability.tracing-enabled", "true"));

    environment.getPropertySources().addLast(new MapPropertySource(PROPERTY_SOURCE_NAME, defaults));
  }

  @Override
  public int getOrder() {
    return Ordered.LOWEST_PRECEDENCE;
  }
}
