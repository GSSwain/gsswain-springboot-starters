package io.github.gsswain.starters.postgres.test;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for {@code springboot-starter-postgres-test} under {@code
 * gsswain.postgres.test.*}.
 */
@ConfigurationProperties(prefix = "gsswain.postgres.test")
public record PostgresTestProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("postgres:17-alpine") String image,
    @DefaultValue("testdb") String databaseName,
    @DefaultValue("false") boolean reuse,
    @DefaultValue("true") boolean disableCloudSql) {

  public PostgresTestProperties {
    if (image == null || image.isBlank()) {
      image = "postgres:17-alpine";
    }
    if (databaseName == null || databaseName.isBlank()) {
      databaseName = "testdb";
    }
  }
}
