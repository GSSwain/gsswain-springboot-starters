package io.github.gsswain.starters.core.properties;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/** Configuration properties for {@code springboot-starter-core} under {@code gsswain.core.*}. */
@ConfigurationProperties(prefix = "gsswain.core")
public record GsswainCoreProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("local") String environment,
    @DefaultValue Logging logging,
    @DefaultValue Tracing tracing) {

  public GsswainCoreProperties {
    if (environment == null || environment.isBlank()) {
      environment = "local";
    }
    if (logging == null) {
      logging = new Logging(LogFormat.JSON, null);
    }
    if (tracing == null) {
      tracing = new Tracing(true, 1.0);
    }
  }

  /** Supported console output formats. */
  public enum LogFormat {
    JSON,
    CONSOLE
  }

  /** Structured logging configuration. */
  public record Logging(@DefaultValue("JSON") LogFormat format, String gcpProjectId) {
    public Logging {
      if (format == null) {
        format = LogFormat.JSON;
      }
    }
  }

  /** OpenTelemetry / Micrometer tracing configuration. */
  public record Tracing(
      @DefaultValue("true") boolean enabled, @DefaultValue("1.0") double samplingProbability) {
    public Tracing {
      if (samplingProbability < 0.0 || samplingProbability > 1.0) {
        throw new IllegalArgumentException(
            "gsswain.core.tracing.sampling-probability must be between 0.0 and 1.0");
      }
    }
  }
}
