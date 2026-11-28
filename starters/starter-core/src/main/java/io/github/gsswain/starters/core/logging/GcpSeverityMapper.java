package io.github.gsswain.starters.core.logging;

import ch.qos.logback.classic.Level;

/** Maps Logback log levels to Google Cloud Logging {@code LogSeverity} strings. */
public final class GcpSeverityMapper {

  private GcpSeverityMapper() {}

  /**
   * Converts a Logback {@link Level} to the corresponding Google Cloud Logging severity.
   *
   * @param level the Logback level (may be {@code null})
   * @return GCP Cloud Logging severity string
   */
  public static String toGcpSeverity(Level level) {
    if (level == null) {
      return "DEFAULT";
    }
    return switch (level.toInt()) {
      case Level.ERROR_INT -> "ERROR";
      case Level.WARN_INT -> "WARNING";
      case Level.INFO_INT -> "INFO";
      case Level.DEBUG_INT, Level.TRACE_INT -> "DEBUG";
      default -> "DEFAULT";
    };
  }
}
