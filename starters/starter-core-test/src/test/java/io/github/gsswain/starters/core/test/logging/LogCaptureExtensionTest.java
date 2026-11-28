package io.github.gsswain.starters.core.test.logging;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;

@ExtendWith(LogCaptureExtension.class)
class LogCaptureExtensionTest {

  private static final Logger LOG = LoggerFactory.getLogger(LogCaptureExtensionTest.class);

  @Test
  void capturesStructuredGcpFieldsAndTraceContext(LogCaptureExtension.LogCapture capture) {
    capture.setGcpProjectId("demo-project");
    MDC.put("traceId", "4bf92f3577b34da6a3ce929d0e0e4736");
    MDC.put("spanId", "00f067aa0ba902b7");
    try {
      LOG.warn("order {} delayed", 42);
    } finally {
      MDC.clear();
    }

    assertThat(capture.records())
        .anySatisfy(record -> {
          assertThat(record.severity()).isEqualTo("WARNING");
          assertThat(record.message()).isEqualTo("order 42 delayed");
          assertThat(record.loggerName()).isEqualTo(LogCaptureExtensionTest.class.getName());
          assertThat(record.hasTrace()).isTrue();
          assertThat(record.trace())
              .isEqualTo("projects/demo-project/traces/4bf92f3577b34da6a3ce929d0e0e4736");
          assertThat(record.spanId()).isEqualTo("00f067aa0ba902b7");
          assertThat(record.traceSampled()).isTrue();
          assertThat(record.rawJson()).containsEntry("severity", "WARNING");
        });

    capture.clear();
    assertThat(capture.records()).isEmpty();
  }

  @Test
  void recordsWithoutTraceReportHasTraceFalse(LogCaptureExtension.LogCapture capture) {
    MDC.clear();
    LOG.info("no trace active");

    assertThat(capture.records())
        .anySatisfy(record -> {
          assertThat(record.severity()).isEqualTo("INFO");
          assertThat(record.message()).isEqualTo("no trace active");
          assertThat(record.hasTrace()).isFalse();
          assertThat(record.traceSampled()).isFalse();
        });
  }
}
