package io.github.gsswain.starters.web.test;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultMatcher;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** MockMvc result matchers for RFC 7807 / RFC 9457 {@code application/problem+json} responses. */
public final class ProblemDetailResultMatchers {

  private static final JsonMapper JSON_MAPPER = JsonMapper.builder().build();

  private ProblemDetailResultMatchers() {}

  /**
   * Asserts that the response has {@code expectedStatus}, {@code application/problem+json} media
   * type, and standard RFC 7807 fields ({@code status}, {@code title}, {@code detail}, {@code
   * timestamp}).
   *
   * @param expectedStatus expected HTTP status
   * @return MockMvc result matcher
   */
  public static ResultMatcher isProblemDetail(HttpStatus expectedStatus) {
    Objects.requireNonNull(expectedStatus, "expectedStatus must not be null");
    return result -> {
      assertThat(result.getResponse().getStatus()).isEqualTo(expectedStatus.value());
      String contentType = result.getResponse().getContentType();
      assertThat(contentType)
          .as("Content-Type must be application/problem+json")
          .isNotNull()
          .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
      JsonNode root = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
      assertThat(root.path("status").asInt()).isEqualTo(expectedStatus.value());
      assertThat(root.path("title").asString("")).isNotBlank();
      assertThat(root.path("detail").asString("")).isNotBlank();
      assertThat(root.path("timestamp").asString("")).isNotBlank();
    };
  }

  /**
   * Asserts that the ProblemDetail JSON payload includes a non-blank {@code traceId} property.
   *
   * @return MockMvc result matcher
   */
  public static ResultMatcher hasTraceId() {
    return result -> {
      JsonNode root = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
      assertThat(root.path("traceId").asString(""))
          .as("ProblemDetail must contain a non-blank traceId")
          .isNotBlank();
    };
  }

  /**
   * Asserts that the ProblemDetail JSON {@code errors} array contains an entry for {@code
   * fieldName}.
   *
   * @param fieldName expected invalid field name
   * @return MockMvc result matcher
   */
  public static ResultMatcher hasFieldError(String fieldName) {
    Objects.requireNonNull(fieldName, "fieldName must not be null");
    return result -> {
      JsonNode root = JSON_MAPPER.readTree(result.getResponse().getContentAsString());
      JsonNode errors = root.path("errors");
      assertThat(errors.isArray()).as("ProblemDetail must contain an errors array").isTrue();
      boolean matched = false;
      for (JsonNode item : errors) {
        if (fieldName.equals(item.path("field").asString(""))) {
          matched = true;
          break;
        }
      }
      assertThat(matched)
          .as("Expected ProblemDetail errors to contain field '%s'", fieldName)
          .isTrue();
    };
  }
}
