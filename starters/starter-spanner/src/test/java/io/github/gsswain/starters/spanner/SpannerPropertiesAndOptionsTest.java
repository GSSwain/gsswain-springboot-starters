package io.github.gsswain.starters.spanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.google.cloud.spanner.SessionPoolOptions;
import com.google.cloud.spanner.SpannerOptions;
import io.github.gsswain.starters.spanner.observability.SpannerOpenTelemetryCustomizer;
import io.opentelemetry.api.OpenTelemetry;
import java.time.Duration;
import org.junit.jupiter.api.Test;

class SpannerPropertiesAndOptionsTest {

  @Test
  void propertiesNormalizeNullsAndValidateBounds() {
    var defaulted = new SpannerStarterProperties(true, null, null, null, null);
    assertThat(defaulted.sessionPool().minSessions()).isEqualTo(10);
    assertThat(defaulted.sessionPool().maxSessions()).isEqualTo(100);
    assertThat(defaulted.sessionPool().maxIdleSessions()).isEqualTo(10);
    assertThat(defaulted.sessionPool().keepAliveInterval()).isEqualTo(Duration.ofMinutes(30));
    assertThat(defaulted.sessionPool().acquireSessionTimeout()).isEqualTo(Duration.ofSeconds(10));
    assertThat(defaulted.sessionPool().failIfPoolExhausted()).isFalse();
    assertThat(defaulted.timeouts().executeSqlTimeout()).isEqualTo(Duration.ofSeconds(10));
    assertThat(defaulted.timeouts().commitTimeout()).isEqualTo(Duration.ofSeconds(15));
    assertThat(defaulted.timeouts().readTimeout()).isEqualTo(Duration.ofSeconds(10));
    assertThat(defaulted.observability().tracingEnabled()).isTrue();
    assertThat(defaulted.observability().metricsEnabled()).isTrue();
    assertThat(defaulted.observability().recordStatement()).isFalse();
    assertThat(defaulted.health().query()).isEqualTo("SELECT 1");

    assertThatThrownBy(() ->
            new SpannerStarterProperties.SessionPool(
                -1, 10, 0, Duration.ofMinutes(1), Duration.ofSeconds(1), false))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new SpannerStarterProperties.SessionPool(
                0, 0, 0, Duration.ofMinutes(1), Duration.ofSeconds(1), false))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new SpannerStarterProperties.SessionPool(
                20, 10, 0, Duration.ofMinutes(1), Duration.ofSeconds(1), false))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new SpannerStarterProperties.SessionPool(
                1, 10, -1, Duration.ofMinutes(1), Duration.ofSeconds(1), false))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new SpannerStarterProperties.SessionPool(
                1, 10, 1, Duration.ZERO, Duration.ofSeconds(1), false))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new SpannerStarterProperties.SessionPool(
                1, 10, 1, Duration.ofMinutes(1), Duration.ZERO, false))
        .isInstanceOf(IllegalArgumentException.class);

    assertThatThrownBy(() ->
            new SpannerStarterProperties.Timeouts(
                Duration.ZERO, Duration.ofSeconds(1), Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new SpannerStarterProperties.Timeouts(
                Duration.ofSeconds(1), Duration.ofSeconds(-1), Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new SpannerStarterProperties.Timeouts(
                Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ZERO))
        .isInstanceOf(IllegalArgumentException.class);

    assertThatThrownBy(() -> new SpannerStarterProperties.Health(true, Duration.ZERO, "SELECT 1"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new SpannerStarterProperties.Health(true, Duration.ofSeconds(1), "   "))
        .isInstanceOf(IllegalArgumentException.class);
  }

  @Test
  void optionsConfigurationBuildsSessionPoolAndCustomizesSpannerOptionsBuilder() {
    var pool =
        new SpannerStarterProperties.SessionPool(
            5, 50, 8, Duration.ofMinutes(20), Duration.ofSeconds(4), true);
    SessionPoolOptions failFastPool = SpannerOptionsConfiguration.buildSessionPoolOptions(pool);
    assertThat(failFastPool.getMinSessions()).isEqualTo(5);
    assertThat(failFastPool.getMaxSessions()).isEqualTo(50);
    assertThat(failFastPool.getMaxIdleSessions()).isEqualTo(8);
    assertThat(failFastPool.getKeepAliveIntervalMinutes()).isEqualTo(20);
    assertThat(failFastPool.isFailIfPoolExhausted()).isTrue();

    var blockingProps =
        new SpannerStarterProperties(
            true,
            new SpannerStarterProperties.SessionPool(
                2, 20, 4, Duration.ofSeconds(30), Duration.ofSeconds(3), false),
            new SpannerStarterProperties.Timeouts(
                Duration.ofSeconds(7), Duration.ofSeconds(12), Duration.ofSeconds(8)),
            new SpannerStarterProperties.Observability(true, true, false),
            new SpannerStarterProperties.Health(true, Duration.ofSeconds(2), "SELECT 1"));

    var otelCustomizer =
        new SpannerOpenTelemetryCustomizer(blockingProps.observability(), OpenTelemetry.noop());
    var config = new SpannerOptionsConfiguration(blockingProps, otelCustomizer);

    SpannerOptions.Builder builder = SpannerOptions.newBuilder().setProjectId("test-proj");
    config.customize(builder);

    SpannerOptions options = builder.build();
    assertThat(options.getSessionPoolOptions().getMinSessions()).isEqualTo(2);
    assertThat(options.getSessionPoolOptions().getMaxSessions()).isEqualTo(20);
    assertThat(options.getSessionPoolOptions().getKeepAliveIntervalMinutes()).isEqualTo(1);
    assertThat(options.getSessionPoolOptions().isFailIfPoolExhausted()).isFalse();
    assertThat(
            builder
                .getSpannerStubSettingsBuilder()
                .executeSqlSettings()
                .getRetrySettings()
                .getTotalTimeoutDuration())
        .isEqualTo(Duration.ofSeconds(7));
    assertThat(
            builder
                .getSpannerStubSettingsBuilder()
                .commitSettings()
                .getRetrySettings()
                .getTotalTimeoutDuration())
        .isEqualTo(Duration.ofSeconds(12));
    assertThat(
            builder
                .getSpannerStubSettingsBuilder()
                .readSettings()
                .getRetrySettings()
                .getTotalTimeoutDuration())
        .isEqualTo(Duration.ofSeconds(8));
  }
}
