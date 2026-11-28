package io.github.gsswain.starters.core.test.logging;

import java.util.Map;

/**
 * Structured representation of a captured log event formatted via GCP Cloud Logging conventions.
 *
 * @param severity GCP Cloud Logging severity ({@code INFO}, {@code WARNING}, {@code ERROR}, etc.)
 * @param message formatted log message
 * @param loggerName SLF4J logger name
 * @param trace value of {@code logging.googleapis.com/trace}, or {@code null}
 * @param spanId value of {@code logging.googleapis.com/spanId}, or {@code null}
 * @param traceSampled value of {@code logging.googleapis.com/trace_sampled}
 * @param rawJson parsed JSON fields
 */
public record CapturedLogRecord(
    String severity,
    String message,
    String loggerName,
    String trace,
    String spanId,
    boolean traceSampled,
    Map<String, Object> rawJson) {

  /**
   * Returns {@code true} when a non-blank GCP trace field was recorded.
   *
   * @return whether trace correlation is present
   */
  public boolean hasTrace() {
    return trace != null && !trace.isBlank();
  }
}
