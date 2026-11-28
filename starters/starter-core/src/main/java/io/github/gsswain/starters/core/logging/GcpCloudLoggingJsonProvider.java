package io.github.gsswain.starters.core.logging;

import ch.qos.logback.classic.spi.ILoggingEvent;
import java.util.Map;
import net.logstash.logback.composite.AbstractJsonProvider;
import net.logstash.logback.composite.JsonWritingUtils;
import tools.jackson.core.JsonGenerator;

/**
 * Logstash Logback Encoder 9.0 (Jackson 3) JSON provider emitting Google Cloud Logging fields:
 * {@code severity}, {@code logging.googleapis.com/trace}, {@code logging.googleapis.com/spanId},
 * and {@code logging.googleapis.com/trace_sampled}.
 */
public class GcpCloudLoggingJsonProvider extends AbstractJsonProvider<ILoggingEvent> {

  static final String SEVERITY_FIELD = "severity";
  static final String TRACE_FIELD = "logging.googleapis.com/trace";
  static final String SPAN_ID_FIELD = "logging.googleapis.com/spanId";
  static final String TRACE_SAMPLED_FIELD = "logging.googleapis.com/trace_sampled";

  private String gcpProjectId;

  /**
   * Sets the GCP project ID used to format {@code projects/<project>/traces/<traceId>}.
   *
   * @param gcpProjectId optional GCP project ID
   */
  public void setGcpProjectId(String gcpProjectId) {
    this.gcpProjectId = gcpProjectId;
  }

  /**
   * Returns the configured GCP project ID, if any.
   *
   * @return configured GCP project ID or {@code null}
   */
  public String getGcpProjectId() {
    return gcpProjectId;
  }

  @Override
  public void writeTo(JsonGenerator generator, ILoggingEvent event) {
    JsonWritingUtils.writeStringField(
        generator, SEVERITY_FIELD, GcpSeverityMapper.toGcpSeverity(event.getLevel()));

    Map<String, String> mdc = event.getMDCPropertyMap();
    if (mdc == null || mdc.isEmpty()) {
      return;
    }

    String traceId = mdc.get("traceId");
    String spanId = mdc.get("spanId");

    if (traceId != null && !traceId.isBlank()) {
      String project = resolveProjectId();
      String formattedTrace =
          (project != null && !project.isBlank())
              ? "projects/" + project + "/traces/" + traceId
              : traceId;
      JsonWritingUtils.writeStringField(generator, TRACE_FIELD, formattedTrace);
      generator.writeBooleanProperty(TRACE_SAMPLED_FIELD, true);
    }

    if (spanId != null && !spanId.isBlank()) {
      JsonWritingUtils.writeStringField(generator, SPAN_ID_FIELD, spanId);
    }
  }

  String resolveProjectId() {
    if (gcpProjectId != null && !gcpProjectId.isBlank()) {
      return gcpProjectId.trim();
    }
    String envProject = System.getenv("GOOGLE_CLOUD_PROJECT");
    return (envProject != null && !envProject.isBlank()) ? envProject.trim() : null;
  }
}
