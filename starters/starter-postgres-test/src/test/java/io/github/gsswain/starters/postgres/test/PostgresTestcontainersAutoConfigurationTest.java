package io.github.gsswain.starters.postgres.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashMap;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;

class PostgresTestcontainersAutoConfigurationTest {

  @Test
  void appliesPropertyDefaults() {
    PostgresTestProperties props = new PostgresTestProperties(true, " ", null, false, true);
    assertThat(props.image()).isEqualTo("postgres:17-alpine");
    assertThat(props.databaseName()).isEqualTo("testdb");
    assertThat(props.enabled()).isTrue();
    assertThat(props.reuse()).isFalse();
    assertThat(props.disableCloudSql()).isTrue();
  }

  @Test
  void environmentPostProcessorDisablesCloudSqlUnlessOptedOut() {
    DisableCloudSqlEnvironmentPostProcessor processor =
        new DisableCloudSqlEnvironmentPostProcessor();
    assertThat(processor.getOrder()).isEqualTo(Ordered.HIGHEST_PRECEDENCE + 10);

    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources()
        .addFirst(
            new MapPropertySource(
                "app",
                Map.of(
                    "spring.cloud.gcp.sql.enabled",
                    "true",
                    "spring.cloud.gcp.sql.instance-connection-name",
                    "p:r:i")));
    processor.postProcessEnvironment(env, new SpringApplication());
    assertThat(env.getProperty("spring.cloud.gcp.sql.enabled")).isEqualTo("false");

    StandardEnvironment optedOut = new StandardEnvironment();
    optedOut
        .getPropertySources()
        .addFirst(
            new MapPropertySource(
                "app", Map.of("gsswain.postgres.test.disable-cloud-sql", "false")));
    processor.postProcessEnvironment(optedOut, new SpringApplication());
    assertThat(
            optedOut
                .getPropertySources()
                .contains(DisableCloudSqlEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();

    StandardEnvironment disabled = new StandardEnvironment();
    disabled
        .getPropertySources()
        .addFirst(new MapPropertySource("app", Map.of("gsswain.postgres.test.enabled", "false")));
    processor.postProcessEnvironment(disabled, new SpringApplication());
    assertThat(
            disabled
                .getPropertySources()
                .contains(DisableCloudSqlEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
  }

  @Test
  void createsContainerDefinitionAndDynamicPropertyRegistrar() {
    PostgresTestcontainersAutoConfiguration config = new PostgresTestcontainersAutoConfiguration();
    PostgresTestProperties props =
        new PostgresTestProperties(true, "postgres:17-alpine", "mydb", true, true);

    try (PostgreSQLContainer container = config.postgresContainer(props)) {
      assertThat(container.getDatabaseName()).isEqualTo("mydb");
      assertThat(container.isShouldBeReused()).isTrue();
    }

    DynamicPropertyRegistrar registrar = config.disableCloudSqlInTests();
    Map<String, Object> registered = new HashMap<>();
    registrar.accept((name, supplier) -> registered.put(name, supplier.get()));
    assertThat(registered).containsEntry("spring.cloud.gcp.sql.enabled", "false");

    PostgreSQLContainer mockContainer = org.mockito.Mockito.mock(PostgreSQLContainer.class);
    org.mockito.Mockito.when(mockContainer.isRunning()).thenReturn(true);
    org.mockito.Mockito.when(mockContainer.getUsername()).thenReturn("u");
    org.mockito.Mockito.when(mockContainer.getPassword()).thenReturn("p");
    org.mockito.Mockito.when(mockContainer.getJdbcUrl())
        .thenReturn("jdbc:postgresql://localhost:5432/mydb");
    org.mockito.Mockito.when(mockContainer.getDriverClassName())
        .thenReturn("org.postgresql.Driver");
    var details = config.postgresContainerJdbcConnectionDetails(mockContainer);
    assertThat(details.getUsername()).isEqualTo("u");
    assertThat(details.getPassword()).isEqualTo("p");
    assertThat(details.getJdbcUrl()).isEqualTo("jdbc:postgresql://localhost:5432/mydb");
    assertThat(details.getDriverClassName()).isEqualTo("org.postgresql.Driver");

    PostgreSQLContainer stopped = org.mockito.Mockito.mock(PostgreSQLContainer.class);
    org.mockito.Mockito.when(stopped.isRunning()).thenReturn(false);
    config.postgresContainerJdbcConnectionDetails(stopped);
    org.mockito.Mockito.verify(stopped).start();
  }

  @Test
  void backsOffWhenDisabled() {
    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(PostgresTestcontainersAutoConfiguration.class))
        .withPropertyValues("gsswain.postgres.test.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(PostgreSQLContainer.class);
          assertThat(context).doesNotHaveBean(DynamicPropertyRegistrar.class);
        });
  }
}
