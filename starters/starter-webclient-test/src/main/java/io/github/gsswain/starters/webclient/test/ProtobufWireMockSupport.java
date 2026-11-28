package io.github.gsswain.starters.webclient.test;

import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.client.ResponseDefinitionBuilder;
import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.matching.BinaryEqualToPattern;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import com.google.protobuf.Message;
import io.github.gsswain.starters.core.test.tracing.TracingTestSupport;
import java.util.List;
import java.util.Objects;

/**
 * WireMock stubbing and verification helpers for binary Protocol Buffers ({@code
 * application/x-protobuf}) and W3C {@code traceparent} propagation assertions.
 */
public final class ProtobufWireMockSupport {

  public static final String CONTENT_TYPE_X_PROTOBUF = "application/x-protobuf";

  private ProtobufWireMockSupport() {}

  /**
   * Builds a 200 OK WireMock response carrying the binary serialized {@code message} with {@code
   * Content-Type: application/x-protobuf}.
   *
   * @param message Protobuf response payload
   * @return WireMock response definition builder
   */
  public static ResponseDefinitionBuilder protobufResponse(Message message) {
    return protobufResponse(200, message);
  }

  /**
   * Builds a WireMock response with {@code status} carrying the binary serialized {@code message}.
   *
   * @param status HTTP status code
   * @param message Protobuf response payload
   * @return WireMock response definition builder
   */
  public static ResponseDefinitionBuilder protobufResponse(int status, Message message) {
    Objects.requireNonNull(message, "message must not be null");
    return WireMock.aResponse()
        .withStatus(status)
        .withHeader("Content-Type", CONTENT_TYPE_X_PROTOBUF)
        .withBody(message.toByteArray());
  }

  /**
   * Creates a binary equality matcher for a serialized Protobuf request body.
   *
   * @param expected expected Protobuf message
   * @return binary content matcher
   */
  public static BinaryEqualToPattern matchingProtobufBody(Message expected) {
    Objects.requireNonNull(expected, "expected must not be null");
    return WireMock.binaryEqualTo(expected.toByteArray());
  }

  /**
   * Verifies that at least one request to {@code urlPath} was recorded and that every recorded
   * request carries a valid W3C {@code traceparent} header, returning the first traceparent header.
   *
   * @param wireMock WireMock admin client
   * @param urlPath exact URL path to check
   * @return validated W3C {@code traceparent} header value
   */
  public static String verifyW3cTraceparentHeader(WireMock wireMock, String urlPath) {
    Objects.requireNonNull(wireMock, "wireMock must not be null");
    Objects.requireNonNull(urlPath, "urlPath must not be null");
    List<LoggedRequest> requests =
        wireMock.find(RequestPatternBuilder.newRequestPattern().withUrl(urlPath));
    assertThat(requests)
        .as("Expected at least one WireMock request matching '%s'", urlPath)
        .isNotEmpty();
    String first = null;
    for (LoggedRequest request : requests) {
      String header = request.getHeader("traceparent");
      assertThat(TracingTestSupport.isValidTraceparent(header))
          .as("Expected valid W3C traceparent header on '%s', got '%s'", urlPath, header)
          .isTrue();
      if (first == null) {
        first = header;
      }
    }
    return first;
  }
}
