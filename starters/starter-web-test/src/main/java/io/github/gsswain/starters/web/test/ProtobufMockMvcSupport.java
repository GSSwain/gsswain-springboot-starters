package io.github.gsswain.starters.web.test;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.protobuf.Message;
import java.lang.reflect.Method;
import java.util.Objects;
import java.util.function.Consumer;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultMatcher;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

/**
 * MockMvc request post-processors and result matchers for binary Protocol Buffers ({@code
 * application/x-protobuf} and {@code application/protobuf}).
 */
public final class ProtobufMockMvcSupport {

  public static final MediaType APPLICATION_X_PROTOBUF =
      MediaType.parseMediaType("application/x-protobuf");
  public static final MediaType APPLICATION_PROTOBUF =
      MediaType.parseMediaType("application/protobuf");

  private ProtobufMockMvcSupport() {}

  /**
   * Serializes {@code message} into the MockMvc request body and sets both {@code Content-Type} and
   * {@code Accept} headers to {@code application/x-protobuf}.
   *
   * @param message protobuf message to send
   * @return MockMvc request post-processor
   */
  public static RequestPostProcessor protobufBody(Message message) {
    Objects.requireNonNull(message, "message must not be null");
    return request -> {
      request.setContentType(APPLICATION_X_PROTOBUF.toString());
      request.addHeader(HttpHeaders.ACCEPT, APPLICATION_X_PROTOBUF.toString());
      request.setContent(message.toByteArray());
      return request;
    };
  }

  /**
   * Adds an {@code Accept: application/x-protobuf} header to the MockMvc request.
   *
   * @return MockMvc request post-processor
   */
  public static RequestPostProcessor acceptProtobuf() {
    return request -> {
      request.addHeader(HttpHeaders.ACCEPT, APPLICATION_X_PROTOBUF.toString());
      return request;
    };
  }

  /**
   * Verifies the response carries a Protobuf content type, parses the binary payload into {@code
   * messageType}, and invokes {@code assertions}.
   *
   * @param messageType expected Protobuf message class
   * @param assertions assertion callback invoked with the parsed message
   * @param <T> protobuf message type
   * @return MockMvc result matcher
   */
  public static <T extends Message> ResultMatcher protobufContent(
      Class<T> messageType, Consumer<T> assertions) {
    Objects.requireNonNull(messageType, "messageType must not be null");
    Objects.requireNonNull(assertions, "assertions must not be null");
    return result -> {
      String contentType = result.getResponse().getContentType();
      assertThat(contentType)
          .as("Response Content-Type must be a Protobuf media type")
          .isNotNull()
          .contains("protobuf");
      T parsed = parse(messageType, result.getResponse().getContentAsByteArray());
      assertions.accept(parsed);
    };
  }

  /**
   * Verifies the response payload parses to a message equal to {@code expected}.
   *
   * @param expected expected Protobuf message
   * @param <T> protobuf message type
   * @return MockMvc result matcher
   */
  @SuppressWarnings("unchecked")
  public static <T extends Message> ResultMatcher protobufEquals(T expected) {
    Objects.requireNonNull(expected, "expected must not be null");
    return protobufContent(
        (Class<T>) expected.getClass(), actual -> assertThat(actual).isEqualTo(expected));
  }

  @SuppressWarnings("unchecked")
  static <T extends Message> T parse(Class<T> messageType, byte[] bytes) {
    try {
      Method parseFrom = messageType.getMethod("parseFrom", byte[].class);
      return (T) parseFrom.invoke(null, (Object) bytes);
    } catch (ReflectiveOperationException ex) {
      throw new IllegalStateException(
          "Failed to parse Protobuf message of type " + messageType.getName(), ex);
    }
  }
}
