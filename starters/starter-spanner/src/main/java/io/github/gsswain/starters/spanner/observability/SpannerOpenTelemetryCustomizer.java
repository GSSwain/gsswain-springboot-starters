package io.github.gsswain.starters.spanner.observability;

import com.google.cloud.spanner.SpannerOptions;
import io.github.gsswain.starters.spanner.SpannerStarterProperties;
import io.opentelemetry.api.OpenTelemetry;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Configures Google Cloud Spanner client OpenTelemetry trace and metric hooks using the {@link
 * OpenTelemetry} instance provided by {@code springboot-starter-core}.
 */
public final class SpannerOpenTelemetryCustomizer {

  private final SpannerStarterProperties.Observability observability;
  private final @Nullable OpenTelemetry openTelemetry;

  public SpannerOpenTelemetryCustomizer(
      SpannerStarterProperties.Observability observability, @Nullable OpenTelemetry openTelemetry) {
    this.observability = Objects.requireNonNull(observability, "observability must not be null");
    this.openTelemetry = openTelemetry;
  }

  /**
   * Enables client-level OpenTelemetry instrumentation and binds the {@link OpenTelemetry} SDK to
   * the provided {@link SpannerOptions.Builder} when enabled.
   *
   * @param builder Spanner options builder to customize
   */
  public void customize(SpannerOptions.Builder builder) {
    Objects.requireNonNull(builder, "builder must not be null");
    if (!observability.tracingEnabled() && !observability.metricsEnabled()) {
      return;
    }
    if (observability.tracingEnabled()) {
      SpannerOptions.enableOpenTelemetryTraces();
    }
    if (observability.metricsEnabled()) {
      SpannerOptions.enableOpenTelemetryMetrics();
    }
    if (openTelemetry != null) {
      builder.setOpenTelemetry(openTelemetry);
    }
  }

  public boolean isTracingEnabled() {
    return observability.tracingEnabled();
  }

  public boolean isMetricsEnabled() {
    return observability.metricsEnabled();
  }
}
