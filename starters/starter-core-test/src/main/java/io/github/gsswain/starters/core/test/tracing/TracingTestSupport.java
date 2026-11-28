package io.github.gsswain.starters.core.test.tracing;

import io.opentelemetry.sdk.testing.exporter.InMemorySpanExporter;
import io.opentelemetry.sdk.trace.data.SpanData;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * OpenTelemetry tracing test utilities providing an in-memory {@link InMemorySpanExporter} wrapper
 * and W3C {@code traceparent} validation and parsing helpers.
 */
public final class TracingTestSupport {

  private static final Pattern W3C_TRACEPARENT =
      Pattern.compile("^([0-9a-f]{2})-([0-9a-f]{32})-([0-9a-f]{16})-([0-9a-f]{2})$");
  private static final String ZERO_TRACE_ID = "00000000000000000000000000000000";
  private static final String ZERO_SPAN_ID = "0000000000000000";

  private final InMemorySpanExporter spanExporter;

  private TracingTestSupport(InMemorySpanExporter spanExporter) {
    this.spanExporter = spanExporter;
  }

  /**
   * Creates a new {@link TracingTestSupport} backed by a fresh {@link InMemorySpanExporter}.
   *
   * @return new tracing test helper
   */
  public static TracingTestSupport create() {
    return new TracingTestSupport(InMemorySpanExporter.create());
  }

  /**
   * Returns the underlying OpenTelemetry {@link InMemorySpanExporter}.
   *
   * @return in-memory span exporter
   */
  public InMemorySpanExporter spanExporter() {
    return spanExporter;
  }

  /**
   * Returns all finished spans collected so far.
   *
   * @return finished spans
   */
  public List<SpanData> finishedSpans() {
    return spanExporter.getFinishedSpanItems();
  }

  /** Clears all collected spans. */
  public void reset() {
    spanExporter.reset();
  }

  /**
   * Validates whether a header value conforms to the W3C Trace Context {@code traceparent} format
   * ({@code version-traceId-spanId-flags}) with non-zero trace/span IDs.
   *
   * @param header header value to validate
   * @return {@code true} if valid W3C {@code traceparent}
   */
  public static boolean isValidTraceparent(String header) {
    if (header == null) {
      return false;
    }
    Matcher matcher = W3C_TRACEPARENT.matcher(header.trim());
    if (!matcher.matches()) {
      return false;
    }
    String version = matcher.group(1);
    String traceId = matcher.group(2);
    String spanId = matcher.group(3);
    return !"ff".equals(version) && !ZERO_TRACE_ID.equals(traceId) && !ZERO_SPAN_ID.equals(spanId);
  }

  /**
   * Extracts the 32-hex-character trace ID from a valid W3C {@code traceparent} header.
   *
   * @param header W3C {@code traceparent} header
   * @return 32-character trace ID
   */
  public static String extractTraceId(String header) {
    Matcher matcher = requireValidTraceparent(header);
    return matcher.group(2);
  }

  /**
   * Extracts the 16-hex-character parent span ID from a valid W3C {@code traceparent} header.
   *
   * @param header W3C {@code traceparent} header
   * @return 16-character span ID
   */
  public static String extractSpanId(String header) {
    Matcher matcher = requireValidTraceparent(header);
    return matcher.group(3);
  }

  private static Matcher requireValidTraceparent(String header) {
    if (!isValidTraceparent(header)) {
      throw new IllegalArgumentException("Invalid W3C traceparent header: " + header);
    }
    Matcher matcher = W3C_TRACEPARENT.matcher(header.trim());
    matcher.matches();
    return matcher;
  }
}
