package io.github.gsswain.starters.postgres;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.MeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.jdbc.core.simple.JdbcClient;

@SpringBootTest(
    classes = PostgresStarterIntegrationTest.TestApp.class,
    properties = {
      "spring.cloud.gcp.sql.instance-connection-name=demo-proj:us-central1:demo-inst",
      "gsswain.core.logging.format=CONSOLE"
    })
class PostgresStarterIntegrationTest {

  @SpringBootApplication
  static class TestApp {}

  @Autowired JdbcClient jdbcClient;
  @Autowired Environment environment;
  @Autowired MeterRegistry meterRegistry;

  @Test
  void runsFlywayAppliesServerTimeoutsDisablesCloudSqlAndRegistersHikariMetrics() {
    assertThat(environment.getProperty("spring.cloud.gcp.sql.enabled")).isEqualTo("false");

    jdbcClient
        .sql("INSERT INTO starter_postgres_items(name) VALUES (:name)")
        .param("name", "widget")
        .update();
    String found =
        jdbcClient
            .sql("SELECT name FROM starter_postgres_items WHERE name = :name")
            .param("name", "widget")
            .query(String.class)
            .single();
    assertThat(found).isEqualTo("widget");

    String stmtTimeout = jdbcClient.sql("SHOW statement_timeout").query(String.class).single();
    String lockTimeout = jdbcClient.sql("SHOW lock_timeout").query(String.class).single();
    assertThat(stmtTimeout).isEqualTo("15s");
    assertThat(lockTimeout).isEqualTo("5s");

    assertThat(meterRegistry.find("hikaricp.connections.active").gauge()).isNotNull();
  }
}
