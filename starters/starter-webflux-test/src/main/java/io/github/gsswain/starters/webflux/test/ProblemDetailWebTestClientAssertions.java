package io.github.gsswain.starters.webflux.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.WebTestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** {@link WebTestClient} assertions for RFC 7807 {@code application/problem+json} responses. */
public final class ProblemDetailWebTestClientAssertions {

  private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

  private ProblemDetailWebTestClientAssertions() {}

  /**
   * Asserts HTTP status, {@code application/problem+json} content type, and required RFC 7807
   * fields ({@code status}, {@code title}, {@code detail}, {@code timestamp}).
   *
   * @param responseSpec WebTestClient response spec
   * @param expectedStatus expected HTTP status
   * @return parsed Jackson 3 JSON root node for additional assertions
   */
  public static JsonNode expectProblemDetail(
      WebTestClient.ResponseSpec responseSpec, HttpStatus expectedStatus) {
    Objects.requireNonNull(responseSpec, "responseSpec must not be null");
    Objects.requireNonNull(expectedStatus, "expectedStatus must not be null");
    byte[] body =
        responseSpec
            .expectStatus()
            .isEqualTo(expectedStatus)
            .expectHeader()
            .contentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .expectBody()
            .returnResult()
            .getResponseBody();
    assertThat(body).as("ProblemDetail response body must not be empty").isNotNull();
    JsonNode root = JSON_MAPPER.readTree(body);
    assertThat(root.path("status").asInt()).isEqualTo(expectedStatus.value());
    assertThat(root.path("title").asString("")).isNotBlank();
    assertThat(root.path("detail").asString("")).isNotBlank();
    assertThat(root.path("timestamp").asString("")).isNotBlank();
    return root;
  }

  /**
   * Asserts that a previously parsed ProblemDetail JSON root contains a non-blank {@code traceId}.
   *
   * @param problemJson parsed ProblemDetail JSON node
   */
  public static void assertHasTraceId(JsonNode problemJson) {
    Objects.requireNonNull(problemJson, "problemJson must not be null");
    assertThat(problemJson.path("traceId").asString(""))
        .as("ProblemDetail must contain a non-blank traceId")
        .isNotBlank();
  }
}
