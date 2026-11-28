package io.github.gsswain.starters.core.test.logging;

import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.AppenderBase;
import io.github.gsswain.starters.core.logging.GcpCloudLoggingJsonProvider;
import java.io.StringWriter;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.extension.AfterEachCallback;
import org.junit.jupiter.api.extension.BeforeEachCallback;
import org.junit.jupiter.api.extension.ExtensionContext;
import org.junit.jupiter.api.extension.ParameterContext;
import org.junit.jupiter.api.extension.ParameterResolver;
import org.slf4j.LoggerFactory;
import tools.jackson.core.JsonGenerator;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * JUnit 6 extension that captures Logback events rendered through {@link
 * GcpCloudLoggingJsonProvider} and injects a {@link LogCapture} view into test methods.
 */
public class LogCaptureExtension
    implements BeforeEachCallback, AfterEachCallback, ParameterResolver {

  private static final ExtensionContext.Namespace NAMESPACE =
      ExtensionContext.Namespace.create(LogCaptureExtension.class);
  private static final String CAPTURE_KEY = "logCapture";

  @Override
  public void beforeEach(ExtensionContext context) {
    LogCapture capture = new LogCapture();
    capture.start();
    context.getStore(NAMESPACE).put(CAPTURE_KEY, capture);
  }

  @Override
  public void afterEach(ExtensionContext context) {
    LogCapture capture = context.getStore(NAMESPACE).remove(CAPTURE_KEY, LogCapture.class);
    if (capture != null) {
      capture.stop();
    }
  }

  @Override
  public boolean supportsParameter(
      ParameterContext parameterContext, ExtensionContext extensionContext) {
    return parameterContext.getParameter().getType().equals(LogCapture.class);
  }

  @Override
  public Object resolveParameter(
      ParameterContext parameterContext, ExtensionContext extensionContext) {
    return extensionContext.getStore(NAMESPACE).get(CAPTURE_KEY, LogCapture.class);
  }

  /** Mutable handle injected into tests to inspect captured GCP structured log records. */
  public static final class LogCapture {

    private static final JsonMapper MAPPER = JsonMapper.builder().build();
    private final List<CapturedLogRecord> records = new CopyOnWriteArrayList<>();
    private final GcpCloudLoggingJsonProvider provider = new GcpCloudLoggingJsonProvider();
    private AppenderBase<ILoggingEvent> appender;

    /**
     * Configures an optional GCP project ID for {@code logging.googleapis.com/trace} formatting.
     *
     * @param projectId GCP project ID
     */
    public void setGcpProjectId(String projectId) {
      provider.setGcpProjectId(projectId);
    }

    /**
     * Returns an unmodifiable snapshot of all captured log records.
     *
     * @return captured log records
     */
    public List<CapturedLogRecord> records() {
      return Collections.unmodifiableList(records);
    }

    /** Clears all captured records so far. */
    public void clear() {
      records.clear();
    }

    void start() {
      Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
      appender =
          new AppenderBase<>() {
            @Override
            protected void append(ILoggingEvent event) {
              records.add(toRecord(event));
            }
          };
      appender.setContext(root.getLoggerContext());
      appender.start();
      root.addAppender(appender);
    }

    void stop() {
      Logger root = (Logger) LoggerFactory.getLogger(org.slf4j.Logger.ROOT_LOGGER_NAME);
      if (appender != null) {
        root.detachAppender(appender);
        appender.stop();
      }
    }

    private CapturedLogRecord toRecord(ILoggingEvent event) {
      StringWriter writer = new StringWriter();
      try (JsonGenerator gen = MAPPER.createGenerator(writer)) {
        gen.writeStartObject();
        provider.writeTo(gen, event);
        gen.writeStringProperty("message", event.getFormattedMessage());
        gen.writeStringProperty("logger", event.getLoggerName());
        gen.writeEndObject();
      }
      Map<String, Object> raw =
          MAPPER.readValue(writer.toString(), new TypeReference<Map<String, Object>>() {});
      return new CapturedLogRecord(
          asString(raw.get("severity")),
          asString(raw.get("message")),
          asString(raw.get("logger")),
          asString(raw.get("logging.googleapis.com/trace")),
          asString(raw.get("logging.googleapis.com/spanId")),
          Boolean.TRUE.equals(raw.get("logging.googleapis.com/trace_sampled")),
          Collections.unmodifiableMap(raw));
    }

    private static String asString(Object value) {
      return value == null ? null : value.toString();
    }
  }
}
