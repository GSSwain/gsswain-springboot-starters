package io.github.gsswain.starters.spanner.health;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Statement;
import java.time.Duration;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.LongSupplier;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.HealthIndicator;

/**
 * Spring Boot 4 Actuator {@link HealthIndicator} executing a bounded lightweight validation query
 * (default {@code SELECT 1}) against Google Cloud Spanner.
 */
public final class SpannerHealthIndicator implements HealthIndicator {

  private final LongSupplier probe;
  private final String validationQuery;
  private final Duration timeout;

  public SpannerHealthIndicator(
      DatabaseClient databaseClient, String validationQuery, Duration timeout) {
    Objects.requireNonNull(databaseClient, "databaseClient must not be null");
    this.validationQuery =
        Objects.requireNonNull(validationQuery, "validationQuery must not be null");
    this.timeout = Objects.requireNonNull(timeout, "timeout must not be null");
    this.probe = () -> executeProbe(databaseClient, validationQuery);
  }

  SpannerHealthIndicator(LongSupplier probe, String validationQuery, Duration timeout) {
    this.probe = Objects.requireNonNull(probe, "probe must not be null");
    this.validationQuery =
        Objects.requireNonNull(validationQuery, "validationQuery must not be null");
    this.timeout = Objects.requireNonNull(timeout, "timeout must not be null");
  }

  @Override
  public Health health() {
    try {
      long result =
          CompletableFuture.supplyAsync(probe::getAsLong)
              .orTimeout(timeout.toMillis(), TimeUnit.MILLISECONDS)
              .join();
      return Health.up()
          .withDetail("validationQuery", validationQuery)
          .withDetail("result", result)
          .build();
    } catch (Exception ex) {
      Throwable root = ex.getCause() != null ? ex.getCause() : ex;
      return Health.down(root).withDetail("validationQuery", validationQuery).build();
    }
  }

  private static long executeProbe(DatabaseClient databaseClient, String query) {
    try (ResultSet rs = databaseClient.singleUse().executeQuery(Statement.of(query))) {
      return rs.next() ? rs.getLong(0) : 0L;
    }
  }
}
