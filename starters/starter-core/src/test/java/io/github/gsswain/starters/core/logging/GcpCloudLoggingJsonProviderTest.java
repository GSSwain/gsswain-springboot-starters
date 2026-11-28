package io.github.gsswain.starters.core.logging;

import static org.assertj.core.api.Assertions.assertThat;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.LoggingEvent;
import java.io.StringWriter;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JsonGenerator;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class GcpCloudLoggingJsonProviderTest {

  private final JsonMapper mapper = JsonMapper.builder().build();

  @Test
  void mapsAllLogbackLevelsToGcpSeverity() {
    assertThat(GcpSeverityMapper.toGcpSeverity(Level.ERROR)).isEqualTo("ERROR");
    assertThat(GcpSeverityMapper.toGcpSeverity(Level.WARN)).isEqualTo("WARNING");
    assertThat(GcpSeverityMapper.toGcpSeverity(Level.INFO)).isEqualTo("INFO");
    assertThat(GcpSeverityMapper.toGcpSeverity(Level.DEBUG)).isEqualTo("DEBUG");
    assertThat(GcpSeverityMapper.toGcpSeverity(Level.TRACE)).isEqualTo("DEBUG");
    assertThat(GcpSeverityMapper.toGcpSeverity(Level.OFF)).isEqualTo("DEFAULT");
    assertThat(GcpSeverityMapper.toGcpSeverity(null)).isEqualTo("DEFAULT");
  }

  @Test
  void writesSeverityAndFormattedTraceFieldsWithGcpProjectId() {
    GcpCloudLoggingJsonProvider provider = new GcpCloudLoggingJsonProvider();
    provider.setGcpProjectId("my-gcp-project");
    assertThat(provider.getGcpProjectId()).isEqualTo("my-gcp-project");

    LoggingEvent event = createEvent(Level.WARN, Map.of("traceId", "abc123", "spanId", "def456"));
    JsonNode json = render(provider, event);

    assertThat(json.get("severity").asText()).isEqualTo("WARNING");
    assertThat(json.get("logging.googleapis.com/trace").asText())
        .isEqualTo("projects/my-gcp-project/traces/abc123");
    assertThat(json.get("logging.googleapis.com/spanId").asText()).isEqualTo("def456");
    assertThat(json.get("logging.googleapis.com/trace_sampled").asBoolean()).isTrue();
  }

  @Test
  void writesRawTraceIdWhenNoProjectConfigured() {
    GcpCloudLoggingJsonProvider provider =
        new GcpCloudLoggingJsonProvider() {
          @Override
          String resolveProjectId() {
            return null;
          }
        };

    LoggingEvent event = createEvent(Level.ERROR, Map.of("traceId", "raw-trace-1"));
    JsonNode json = render(provider, event);

    assertThat(json.get("severity").asText()).isEqualTo("ERROR");
    assertThat(json.get("logging.googleapis.com/trace").asText()).isEqualTo("raw-trace-1");
    assertThat(json.has("logging.googleapis.com/spanId")).isFalse();
  }

  @Test
  void omitsTraceFieldsWhenMdcEmptyOrBlank() {
    GcpCloudLoggingJsonProvider provider = new GcpCloudLoggingJsonProvider();

    JsonNode emptyMdc = render(provider, createEvent(Level.INFO, Map.of()));
    assertThat(emptyMdc.get("severity").asText()).isEqualTo("INFO");
    assertThat(emptyMdc.has("logging.googleapis.com/trace")).isFalse();
    assertThat(emptyMdc.has("logging.googleapis.com/spanId")).isFalse();

    JsonNode blankMdc =
        render(provider, createEvent(Level.DEBUG, Map.of("traceId", "  ", "spanId", "")));
    assertThat(blankMdc.get("severity").asText()).isEqualTo("DEBUG");
    assertThat(blankMdc.has("logging.googleapis.com/trace")).isFalse();
    assertThat(blankMdc.has("logging.googleapis.com/spanId")).isFalse();
  }

  private LoggingEvent createEvent(Level level, Map<String, String> mdc) {
    Logger logger = (Logger) LoggerFactory.getLogger("test.logger");
    LoggingEvent event = new LoggingEvent("fqcn", logger, level, "hello", null, null);
    event.setMDCPropertyMap(mdc);
    return event;
  }

  private JsonNode render(GcpCloudLoggingJsonProvider provider, LoggingEvent event) {
    StringWriter writer = new StringWriter();
    try (JsonGenerator gen = mapper.createGenerator(writer)) {
      gen.writeStartObject();
      provider.writeTo(gen, event);
      gen.writeEndObject();
    }
    return mapper.readTree(writer.toString());
  }
}
