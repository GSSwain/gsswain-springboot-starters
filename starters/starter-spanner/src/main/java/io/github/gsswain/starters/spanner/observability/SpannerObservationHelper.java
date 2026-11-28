package io.github.gsswain.starters.spanner.observability;

import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationRegistry;
import java.util.Objects;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;

/**
 * Micrometer {@link Observation} helper recording Spanner query and transaction spans and latency
 * timers with PII-safe tag defaults ({@code db.statement} omitted unless explicitly opted in).
 */
public final class SpannerObservationHelper {

  public static final String QUERY_OBSERVATION_NAME = "spanner.query";
  public static final String TRANSACTION_OBSERVATION_NAME = "spanner.transaction";

  private final ObservationRegistry observationRegistry;
  private final boolean recordStatement;

  public SpannerObservationHelper(
      @Nullable ObservationRegistry observationRegistry, boolean recordStatement) {
    this.observationRegistry =
        observationRegistry != null ? observationRegistry : ObservationRegistry.NOOP;
    this.recordStatement = recordStatement;
  }

  /**
   * Observes a Spanner query or DML operation.
   *
   * @param operation logical operation name (e.g. {@code SELECT}, {@code INSERT}, {@code UPDATE})
   * @param statement optional SQL statement (recorded only if {@code recordStatement} is {@code
   *     true})
   * @param action database action to execute
   * @param <T> result type
   * @return action result
   */
  public <T> T observeQuery(String operation, @Nullable String statement, Supplier<T> action) {
    Objects.requireNonNull(operation, "operation must not be null");
    Objects.requireNonNull(action, "action must not be null");

    Observation observation =
        Observation.createNotStarted(QUERY_OBSERVATION_NAME, observationRegistry)
            .lowCardinalityKeyValue("db.system", "spanner")
            .lowCardinalityKeyValue("db.operation", operation);

    if (recordStatement && statement != null && !statement.isBlank()) {
      observation.highCardinalityKeyValue("db.statement", statement);
    }

    return observation.observe(action);
  }

  /**
   * Observes a Spanner read-write or read-only transaction block.
   *
   * @param operation transaction name
   * @param action transaction callback
   * @param <T> result type
   * @return transaction result
   */
  public <T> T observeTransaction(String operation, Supplier<T> action) {
    Objects.requireNonNull(operation, "operation must not be null");
    Objects.requireNonNull(action, "action must not be null");

    return Observation.createNotStarted(TRANSACTION_OBSERVATION_NAME, observationRegistry)
        .lowCardinalityKeyValue("db.system", "spanner")
        .lowCardinalityKeyValue("db.operation", operation)
        .observe(action);
  }

  public boolean isRecordStatement() {
    return recordStatement;
  }
}
