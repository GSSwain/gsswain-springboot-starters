package io.github.gsswain.starters.spanner;

import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for {@code springboot-starter-spanner}.
 *
 * @param enabled master switch enabling or disabling starter auto-configuration
 * @param sessionPool Cloud Spanner session pool sizing and timeout settings
 * @param timeouts RPC timeout defaults for SQL execution, reads, and commits
 * @param observability OpenTelemetry and Micrometer observability settings
 * @param health Actuator health indicator settings
 */
@ConfigurationProperties(prefix = "gsswain.spanner")
public record SpannerStarterProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue SessionPool sessionPool,
    @DefaultValue Timeouts timeouts,
    @DefaultValue Observability observability,
    @DefaultValue Health health) {

  public SpannerStarterProperties {
    if (sessionPool == null) {
      sessionPool =
          new SessionPool(10, 100, 10, Duration.ofMinutes(30), Duration.ofSeconds(10), false);
    }
    if (timeouts == null) {
      timeouts =
          new Timeouts(Duration.ofSeconds(10), Duration.ofSeconds(15), Duration.ofSeconds(10));
    }
    if (observability == null) {
      observability = new Observability(true, true, false);
    }
    if (health == null) {
      health = new Health(true, Duration.ofSeconds(3), "SELECT 1");
    }
  }

  public record SessionPool(
      @DefaultValue("10") int minSessions,
      @DefaultValue("100") int maxSessions,
      @DefaultValue("10") int maxIdleSessions,
      @DefaultValue("30m") Duration keepAliveInterval,
      @DefaultValue("10s") Duration acquireSessionTimeout,
      @DefaultValue("false") boolean failIfPoolExhausted) {

    public SessionPool {
      if (minSessions < 0) {
        throw new IllegalArgumentException(
            "gsswain.spanner.session-pool.min-sessions must be non-negative");
      }
      if (maxSessions <= 0) {
        throw new IllegalArgumentException(
            "gsswain.spanner.session-pool.max-sessions must be positive");
      }
      if (minSessions > maxSessions) {
        throw new IllegalArgumentException(
            "gsswain.spanner.session-pool.min-sessions ("
                + minSessions
                + ") must not exceed max-sessions ("
                + maxSessions
                + ")");
      }
      if (maxIdleSessions < 0) {
        throw new IllegalArgumentException(
            "gsswain.spanner.session-pool.max-idle-sessions must be non-negative");
      }
      if (keepAliveInterval == null
          || keepAliveInterval.isZero()
          || keepAliveInterval.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.spanner.session-pool.keep-alive-interval must be positive");
      }
      if (acquireSessionTimeout == null
          || acquireSessionTimeout.isZero()
          || acquireSessionTimeout.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.spanner.session-pool.acquire-session-timeout must be positive");
      }
    }
  }

  public record Timeouts(
      @DefaultValue("10s") Duration executeSqlTimeout,
      @DefaultValue("15s") Duration commitTimeout,
      @DefaultValue("10s") Duration readTimeout) {

    public Timeouts {
      if (executeSqlTimeout == null
          || executeSqlTimeout.isZero()
          || executeSqlTimeout.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.spanner.timeouts.execute-sql-timeout must be positive");
      }
      if (commitTimeout == null || commitTimeout.isZero() || commitTimeout.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.spanner.timeouts.commit-timeout must be positive");
      }
      if (readTimeout == null || readTimeout.isZero() || readTimeout.isNegative()) {
        throw new IllegalArgumentException(
            "gsswain.spanner.timeouts.read-timeout must be positive");
      }
    }
  }

  public record Observability(
      @DefaultValue("true") boolean tracingEnabled,
      @DefaultValue("true") boolean metricsEnabled,
      @DefaultValue("false") boolean recordStatement) {}

  public record Health(
      @DefaultValue("true") boolean enabled,
      @DefaultValue("3s") Duration timeout,
      @DefaultValue("SELECT 1") String query) {

    public Health {
      if (timeout == null || timeout.isZero() || timeout.isNegative()) {
        throw new IllegalArgumentException("gsswain.spanner.health.timeout must be positive");
      }
      if (query == null || query.isBlank()) {
        throw new IllegalArgumentException("gsswain.spanner.health.query must not be blank");
      }
    }
  }
}
