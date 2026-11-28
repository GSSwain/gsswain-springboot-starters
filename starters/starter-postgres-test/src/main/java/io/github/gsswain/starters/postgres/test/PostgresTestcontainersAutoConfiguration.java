package io.github.gsswain.starters.postgres.test;

import io.github.gsswain.starters.core.test.containers.TestcontainersDefaults;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.jdbc.autoconfigure.JdbcConnectionDetails;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * Auto-configures a Testcontainers 2.0 {@link PostgreSQLContainer} wired via Spring Boot 4 {@link
 * ServiceConnection} while keeping Google Cloud SQL Socket Factory disabled.
 */
@AutoConfiguration(
    beforeName = {
      "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration",
      "org.springframework.boot.flyway.autoconfigure.FlywayAutoConfiguration"
    })
@ConditionalOnClass(PostgreSQLContainer.class)
@ConditionalOnProperty(
    prefix = "gsswain.postgres.test",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(PostgresTestProperties.class)
public class PostgresTestcontainersAutoConfiguration {

  /**
   * Creates the Testcontainers {@link PostgreSQLContainer} bound via {@link ServiceConnection}.
   *
   * @param props postgres test properties
   * @return PostgreSQL container
   */
  @Bean
  @ServiceConnection
  @ConditionalOnMissingBean
  public PostgreSQLContainer postgresContainer(PostgresTestProperties props) {
    return new PostgreSQLContainer(DockerImageName.parse(props.image()))
        .withDatabaseName(props.databaseName())
        .withStartupTimeout(TestcontainersDefaults.DEFAULT_STARTUP_TIMEOUT)
        .withReuse(props.reuse());
  }

  /**
   * Provides {@link JdbcConnectionDetails} backed by the Testcontainers {@link PostgreSQLContainer}
   * if Spring Boot's {@code @ServiceConnection} processor has not already registered one.
   *
   * @param container managed PostgreSQL container
   * @return JDBC connection details
   */
  @Bean
  @ConditionalOnClass(JdbcConnectionDetails.class)
  @ConditionalOnMissingBean(JdbcConnectionDetails.class)
  public JdbcConnectionDetails postgresContainerJdbcConnectionDetails(
      PostgreSQLContainer container) {
    if (!container.isRunning()) {
      container.start();
    }
    return new JdbcConnectionDetails() {
      @Override
      public String getUsername() {
        return container.getUsername();
      }

      @Override
      public String getPassword() {
        return container.getPassword();
      }

      @Override
      public String getJdbcUrl() {
        return container.getJdbcUrl();
      }

      @Override
      public String getDriverClassName() {
        return container.getDriverClassName();
      }
    };
  }

  /**
   * Registers a {@link DynamicPropertyRegistrar} ensuring {@code
   * spring.cloud.gcp.sql.enabled=false}.
   *
   * @return dynamic property registrar
   */
  @Bean
  @ConditionalOnProperty(
      prefix = "gsswain.postgres.test",
      name = "disable-cloud-sql",
      havingValue = "true",
      matchIfMissing = true)
  public DynamicPropertyRegistrar disableCloudSqlInTests() {
    return registry -> registry.add("spring.cloud.gcp.sql.enabled", () -> "false");
  }
}
