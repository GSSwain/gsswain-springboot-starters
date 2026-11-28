package io.github.gsswain.starters.postgres.test;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.testcontainers.postgresql.PostgreSQLContainer;

@SpringBootTest(
    classes = PostgresTestcontainersAutoConfigurationIntegrationTest.TestApp.class,
    properties = "gsswain.core.logging.format=CONSOLE")
@EnablePostgresTest
class PostgresTestcontainersAutoConfigurationIntegrationTest {

  @SpringBootApplication
  static class TestApp {}

  @Autowired PostgreSQLContainer postgresContainer;
  @Autowired JdbcClient jdbcClient;

  @Test
  void autoWiresPostgreSqlContainerViaServiceConnection() {
    assertThat(postgresContainer.isRunning()).isTrue();
    Integer one = jdbcClient.sql("SELECT 1").query(Integer.class).single();
    assertThat(one).isEqualTo(1);
  }
}
