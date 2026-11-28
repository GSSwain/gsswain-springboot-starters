package io.github.gsswain.starters.spanner.observability;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.spanner.SpannerOptions;
import io.github.gsswain.starters.spanner.SpannerStarterProperties;
import io.micrometer.common.KeyValue;
import io.micrometer.observation.Observation;
import io.micrometer.observation.ObservationHandler;
import io.micrometer.observation.ObservationRegistry;
import io.opentelemetry.api.OpenTelemetry;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class SpannerObservabilityTest {

  @Test
  void observationHelperRecordsTagsAndOmitsStatementByDefault() {
    List<Observation.Context> captured = new ArrayList<>();
    ObservationRegistry registry = ObservationRegistry.create();
    registry
        .observationConfig()
        .observationHandler(
            new ObservationHandler<>() {
              @Override
              public boolean supportsContext(Observation.Context context) {
                return true;
              }

              @Override
              public void onStop(Observation.Context context) {
                captured.add(context);
              }
            });

    var safeHelper = new SpannerObservationHelper(registry, false);
    assertThat(safeHelper.isRecordStatement()).isFalse();

    String queryResult =
        safeHelper.observeQuery(
            "SELECT", "SELECT * FROM users WHERE email = 'a@b.com'", () -> "ok");
    assertThat(queryResult).isEqualTo("ok");

    String txResult = safeHelper.observeTransaction("write-order", () -> "committed");
    assertThat(txResult).isEqualTo("committed");

    assertThat(captured).hasSize(2);
    Observation.Context queryCtx = captured.get(0);
    assertThat(queryCtx.getName()).isEqualTo(SpannerObservationHelper.QUERY_OBSERVATION_NAME);
    assertThat(queryCtx.getLowCardinalityKeyValues())
        .contains(KeyValue.of("db.system", "spanner"), KeyValue.of("db.operation", "SELECT"));
    assertThat(queryCtx.getHighCardinalityKeyValues()).isEmpty();

    Observation.Context txCtx = captured.get(1);
    assertThat(txCtx.getName()).isEqualTo(SpannerObservationHelper.TRANSACTION_OBSERVATION_NAME);
    assertThat(txCtx.getLowCardinalityKeyValues())
        .contains(KeyValue.of("db.system", "spanner"), KeyValue.of("db.operation", "write-order"));
  }

  @Test
  void observationHelperRecordsStatementWhenOptedInAndHandlesNullRegistry() {
    List<Observation.Context> captured = new ArrayList<>();
    ObservationRegistry registry = ObservationRegistry.create();
    registry
        .observationConfig()
        .observationHandler(
            new ObservationHandler<>() {
              @Override
              public boolean supportsContext(Observation.Context context) {
                return true;
              }

              @Override
              public void onStop(Observation.Context context) {
                captured.add(context);
              }
            });

    var verboseHelper = new SpannerObservationHelper(registry, true);
    assertThat(verboseHelper.isRecordStatement()).isTrue();
    verboseHelper.observeQuery("SELECT", "SELECT 1", () -> 1);
    verboseHelper.observeQuery("SELECT", "  ", () -> 2);

    assertThat(captured.get(0).getHighCardinalityKeyValues())
        .contains(KeyValue.of("db.statement", "SELECT 1"));
    assertThat(captured.get(1).getHighCardinalityKeyValues()).isEmpty();

    var noopHelper = new SpannerObservationHelper(null, false);
    assertThat(noopHelper.observeQuery("SELECT", "SELECT 1", () -> 42)).isEqualTo(42);
  }

  @Test
  void openTelemetryCustomizerRespectsFlags() {
    var disabled =
        new SpannerOpenTelemetryCustomizer(
            new SpannerStarterProperties.Observability(false, false, false), OpenTelemetry.noop());
    assertThat(disabled.isTracingEnabled()).isFalse();
    assertThat(disabled.isMetricsEnabled()).isFalse();
    disabled.customize(SpannerOptions.newBuilder().setProjectId("p"));

    var enabledNoOtel =
        new SpannerOpenTelemetryCustomizer(
            new SpannerStarterProperties.Observability(true, true, false), null);
    assertThat(enabledNoOtel.isTracingEnabled()).isTrue();
    assertThat(enabledNoOtel.isMetricsEnabled()).isTrue();
    enabledNoOtel.customize(SpannerOptions.newBuilder().setProjectId("p"));
  }
}
