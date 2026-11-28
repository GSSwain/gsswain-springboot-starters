package io.github.gsswain.starters.core.test.tracing;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.opentelemetry.api.trace.Span;
import io.opentelemetry.sdk.trace.SdkTracerProvider;
import io.opentelemetry.sdk.trace.export.SimpleSpanProcessor;
import org.junit.jupiter.api.Test;

class TracingTestSupportTest {

  private static final String VALID = "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01";

  @Test
  void collectsAndResetsInMemorySpans() {
    TracingTestSupport support = TracingTestSupport.create();
    try (SdkTracerProvider provider =
        SdkTracerProvider.builder()
            .addSpanProcessor(SimpleSpanProcessor.create(support.spanExporter()))
            .build()) {
      Span span = provider.get("test").spanBuilder("demo-op").startSpan();
      span.end();

      assertThat(support.finishedSpans()).hasSize(1);
      assertThat(support.finishedSpans().getFirst().getName()).isEqualTo("demo-op");

      support.reset();
      assertThat(support.finishedSpans()).isEmpty();
    }
  }

  @Test
  void validatesAndParsesW3cTraceparentHeaders() {
    assertThat(TracingTestSupport.isValidTraceparent(VALID)).isTrue();
    assertThat(TracingTestSupport.extractTraceId(VALID))
        .isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
    assertThat(TracingTestSupport.extractSpanId(VALID)).isEqualTo("00f067aa0ba902b7");

    assertThat(TracingTestSupport.isValidTraceparent(null)).isFalse();
    assertThat(TracingTestSupport.isValidTraceparent("invalid")).isFalse();
    assertThat(
            TracingTestSupport.isValidTraceparent(
                "ff-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01"))
        .isFalse();
    assertThat(
            TracingTestSupport.isValidTraceparent(
                "00-00000000000000000000000000000000-00f067aa0ba902b7-01"))
        .isFalse();
    assertThat(
            TracingTestSupport.isValidTraceparent(
                "00-4bf92f3577b34da6a3ce929d0e0e4736-0000000000000000-01"))
        .isFalse();

    assertThatThrownBy(() -> TracingTestSupport.extractTraceId("bad"))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> TracingTestSupport.extractSpanId("bad"))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
