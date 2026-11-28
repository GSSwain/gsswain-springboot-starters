package io.github.gsswain.starters.postgres.test;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.test.context.TestPropertySource;

/**
 * Enables Testcontainers 2.0 PostgreSQL {@code @ServiceConnection} auto-configuration for both
 * sliced JDBC/JPA tests and full {@code @SpringBootTest} classes while keeping Cloud SQL disabled.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@ImportAutoConfiguration(PostgresTestcontainersAutoConfiguration.class)
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@TestPropertySource(
    properties = {"gsswain.postgres.test.enabled=true", "spring.cloud.gcp.sql.enabled=false"})
public @interface EnablePostgresTest {

  /**
   * Optional database name override (defaults to {@code gsswain.postgres.test.database-name}).
   *
   * @return optional database name
   */
  String databaseName() default "";
}
