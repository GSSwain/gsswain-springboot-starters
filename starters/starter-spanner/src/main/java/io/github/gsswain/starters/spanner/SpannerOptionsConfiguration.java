package io.github.gsswain.starters.spanner;

import com.google.cloud.spanner.SessionPoolOptions;
import com.google.cloud.spanner.SpannerOptions;
import io.github.gsswain.starters.spanner.observability.SpannerOpenTelemetryCustomizer;
import java.util.Objects;
import org.jspecify.annotations.Nullable;

/**
 * Translates {@link SpannerStarterProperties} into Google Cloud Spanner {@link SessionPoolOptions}
 * and {@link SpannerOptions.Builder} RPC timeout and OpenTelemetry settings.
 */
public final class SpannerOptionsConfiguration {

  private final SpannerStarterProperties properties;
  private final @Nullable SpannerOpenTelemetryCustomizer otelCustomizer;

  public SpannerOptionsConfiguration(
      SpannerStarterProperties properties,
      @Nullable SpannerOpenTelemetryCustomizer otelCustomizer) {
    this.properties = Objects.requireNonNull(properties, "properties must not be null");
    this.otelCustomizer = otelCustomizer;
  }

  /**
   * Builds a {@link SessionPoolOptions} instance from starter session pool properties.
   *
   * @return configured {@link SessionPoolOptions}
   */
  public SessionPoolOptions buildSessionPoolOptions() {
    return buildSessionPoolOptions(properties.sessionPool());
  }

  /**
   * Builds a {@link SessionPoolOptions} instance from the supplied session pool config.
   *
   * @param pool session pool configuration
   * @return configured {@link SessionPoolOptions}
   */
  public static SessionPoolOptions buildSessionPoolOptions(
      SpannerStarterProperties.SessionPool pool) {
    Objects.requireNonNull(pool, "pool must not be null");
    SessionPoolOptions.Builder builder =
        SessionPoolOptions.newBuilder()
            .setMinSessions(pool.minSessions())
            .setMaxSessions(pool.maxSessions())
            .setMaxIdleSessions(pool.maxIdleSessions())
            .setKeepAliveIntervalMinutes((int) Math.max(1L, pool.keepAliveInterval().toMinutes()))
            .setAcquireSessionTimeout(
                org.threeten.bp.Duration.ofMillis(pool.acquireSessionTimeout().toMillis()));
    if (pool.failIfPoolExhausted()) {
      builder.setFailIfPoolExhausted();
    } else {
      builder.setBlockIfPoolExhausted();
    }
    return builder.build();
  }

  /**
   * Applies session pool options, RPC timeouts, and OpenTelemetry configuration to a {@link
   * SpannerOptions.Builder}.
   *
   * @param builder Spanner options builder
   */
  public void customize(SpannerOptions.Builder builder) {
    Objects.requireNonNull(builder, "builder must not be null");
    builder.setSessionPoolOption(buildSessionPoolOptions());

    var timeouts = properties.timeouts();
    builder
        .getSpannerStubSettingsBuilder()
        .executeSqlSettings()
        .setSimpleTimeoutNoRetriesDuration(timeouts.executeSqlTimeout());
    builder
        .getSpannerStubSettingsBuilder()
        .commitSettings()
        .setSimpleTimeoutNoRetriesDuration(timeouts.commitTimeout());
    builder
        .getSpannerStubSettingsBuilder()
        .readSettings()
        .setSimpleTimeoutNoRetriesDuration(timeouts.readTimeout());

    if (otelCustomizer != null) {
      otelCustomizer.customize(builder);
    }
  }
}
