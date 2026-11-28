package io.github.gsswain.starters.postgres.test;

import java.util.Map;
import org.springframework.boot.EnvironmentPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.core.Ordered;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.MapPropertySource;

/**
 * Automatically disables Google Cloud SQL Socket Factory during tests so Testcontainers {@code
 * PostgreSQLContainer} binds cleanly even when {@code application.yml} sets {@code
 * spring.cloud.gcp.sql.instance-connection-name}.
 */
public class DisableCloudSqlEnvironmentPostProcessor implements EnvironmentPostProcessor, Ordered {

  public static final String PROPERTY_SOURCE_NAME = "gsswain-postgres-test-disable-cloud-sql";

  @Override
  public void postProcessEnvironment(
      ConfigurableEnvironment environment, SpringApplication application) {
    boolean testEnabled =
        environment.getProperty("gsswain.postgres.test.enabled", Boolean.class, true);
    boolean disableCloudSql =
        environment.getProperty("gsswain.postgres.test.disable-cloud-sql", Boolean.class, true);
    if (!testEnabled || !disableCloudSql) {
      return;
    }

    environment
        .getPropertySources()
        .addFirst(
            new MapPropertySource(
                PROPERTY_SOURCE_NAME, Map.of("spring.cloud.gcp.sql.enabled", "false")));
  }

  @Override
  public int getOrder() {
    return Ordered.HIGHEST_PRECEDENCE + 10;
  }
}
