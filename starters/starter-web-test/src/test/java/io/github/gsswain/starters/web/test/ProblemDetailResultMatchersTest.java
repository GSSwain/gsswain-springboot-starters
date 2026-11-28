package io.github.gsswain.starters.web.test;

import static io.github.gsswain.starters.web.test.ProblemDetailResultMatchers.hasFieldError;
import static io.github.gsswain.starters.web.test.ProblemDetailResultMatchers.hasTraceId;
import static io.github.gsswain.starters.web.test.ProblemDetailResultMatchers.isProblemDetail;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

class ProblemDetailResultMatchersTest {

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(new ProblemController()).build();
  }

  @Test
  void matchesValidProblemDetailWithTraceIdAndFieldError() throws Exception {
    mockMvc
        .perform(get("/problem/valid"))
        .andExpect(isProblemDetail(HttpStatus.BAD_REQUEST))
        .andExpect(hasTraceId())
        .andExpect(hasFieldError("email"));
  }

  @Test
  void rejectsMissingFieldErrorOrMissingTraceIdOrWrongStatus() {
    assertThatThrownBy(
            () -> mockMvc.perform(get("/problem/valid")).andExpect(hasFieldError("missingField")))
        .isInstanceOf(AssertionError.class);

    assertThatThrownBy(() ->
            mockMvc.perform(get("/problem/valid")).andExpect(isProblemDetail(HttpStatus.NOT_FOUND)))
        .isInstanceOf(AssertionError.class);

    assertThatThrownBy(() -> mockMvc.perform(get("/problem/no-trace")).andExpect(hasTraceId()))
        .isInstanceOf(AssertionError.class);
  }

  @RestController
  static class ProblemController {

    @GetMapping("/problem/valid")
    ResponseEntity<String> validProblem() {
      String body =
          """
          {
            "status": 400,
            "title": "Validation Error",
            "detail": "Validation failed",
            "timestamp": "2026-11-26T10:00:00Z",
            "traceId": "0123456789abcdef0123456789abcdef",
            "errors": [{"field": "email", "message": "must be valid"}]
          }
          """;
      return ResponseEntity.status(HttpStatus.BAD_REQUEST)
          .contentType(MediaType.APPLICATION_PROBLEM_JSON)
          .body(body);
    }

    @GetMapping("/problem/no-trace")
    ResponseEntity<String> noTrace() {
      String body =
          """
          {
            "status": 500,
            "title": "Internal Server Error",
            "detail": "Unexpected",
            "timestamp": "2026-11-26T10:00:00Z"
          }
          """;
      return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
          .contentType(MediaType.APPLICATION_PROBLEM_JSON)
          .body(body);
    }
  }
}
