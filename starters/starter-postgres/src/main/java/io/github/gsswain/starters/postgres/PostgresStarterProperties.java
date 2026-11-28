package io.github.gsswain.starters.postgres;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for {@code springboot-starter-postgres} under {@code
 * gsswain.postgres.*}.
 */
@ConfigurationProperties(prefix = "gsswain.postgres")
public record PostgresStarterProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue Pool pool,
    @DefaultValue Timeouts timeouts,
    @DefaultValue Flyway flyway,
    @DefaultValue Observability observability) {

  public PostgresStarterProperties {
    if (pool == null) {
      pool =
          new Pool(
              10,
              2,
              Duration.ofSeconds(5),
              Duration.ofMinutes(10),
              Duration.ofMinutes(25),
              Duration.ofMinutes(2),
              Duration.ofSeconds(30));
    }
    if (timeouts == null) {
      timeouts = new Timeouts(Duration.ofSeconds(15), Duration.ofSeconds(5));
    }
    if (flyway == null) {
      flyway = new Flyway(true, true, false);
    }
    if (observability == null) {
      observability = new Observability(true, true, false);
    }
  }

  /** HikariCP connection pool defaults tuned for Google Cloud SQL PostgreSQL. */
  public record Pool(
      @DefaultValue("10") int maximumPoolSize,
      @DefaultValue("2") int minimumIdle,
      @DefaultValue("5s") Duration connectionTimeout,
      @DefaultValue("10m") Duration idleTimeout,
      @DefaultValue("25m") Duration maxLifetime,
      @DefaultValue("2m") Duration keepaliveTime,
      @DefaultValue("30s") Duration leakDetectionThreshold) {
    public Pool {
      if (maximumPoolSize <= 0) {
        throw new IllegalArgumentException("maximumPoolSize must be positive");
      }
      if (minimumIdle < 0 || minimumIdle > maximumPoolSize) {
        throw new IllegalArgumentException("minimumIdle must be between 0 and maximumPoolSize");
      }
      if (connectionTimeout == null) {
        connectionTimeout = Duration.ofSeconds(5);
      }
      if (idleTimeout == null) {
        idleTimeout = Duration.ofMinutes(10);
      }
      if (maxLifetime == null) {
        maxLifetime = Duration.ofMinutes(25);
      }
      if (maxLifetime.compareTo(idleTimeout) <= 0) {
        throw new IllegalArgumentException("maxLifetime must be greater than idleTimeout");
      }
      if (keepaliveTime == null) {
        keepaliveTime = Duration.ofMinutes(2);
      }
      if (leakDetectionThreshold == null) {
        leakDetectionThreshold = Duration.ofSeconds(30);
      }
    }
  }

  /** PostgreSQL server-side statement and lock timeouts. */
  public record Timeouts(
      @DefaultValue("15s") Duration statementTimeout, @DefaultValue("5s") Duration lockTimeout) {
    public Timeouts {
      if (statementTimeout == null) {
        statementTimeout = Duration.ofSeconds(15);
      }
      if (lockTimeout == null) {
        lockTimeout = Duration.ofSeconds(5);
      }
      if (statementTimeout.isNegative() || statementTimeout.isZero()) {
        throw new IllegalArgumentException("statementTimeout must be positive");
      }
      if (lockTimeout.isNegative() || lockTimeout.isZero()) {
        throw new IllegalArgumentException("lockTimeout must be positive");
      }
    }
  }

  /** Flyway schema migration defaults. */
  public record Flyway(
      @DefaultValue("true") boolean enabled,
      @DefaultValue("true") boolean validateOnMigrate,
      @DefaultValue("false") boolean baselineOnMigrate) {}

  /** JDBC observability and PII-safe tracing toggles. */
  public record Observability(
      @DefaultValue("true") boolean metricsEnabled,
      @DefaultValue("true") boolean tracingEnabled,
      @DefaultValue("false") boolean includeParameterValues) {}
}
