package io.github.gsswain.starters.webflux.test;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.gsswain.starters.webflux.test.proto.WebFluxTestFixture;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.codec.protobuf.ProtobufDecoder;
import org.springframework.http.codec.protobuf.ProtobufEncoder;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

class ProtobufWebTestClientSupportTest {

  @Test
  void sendsAndAssertsProtobufAndProblemDetails() {
    WebTestClient baseClient =
        WebTestClient.bindToController(new TestReactiveController())
            .httpMessageCodecs(codecs -> {
              codecs.customCodecs().register(new ProtobufEncoder());
              codecs.customCodecs().register(new ProtobufDecoder());
            })
            .build();
    WebTestClient protoClient = ProtobufWebTestClientSupport.withProtobufCodecs(baseClient);

    WebFluxTestFixture req = WebFluxTestFixture.newBuilder().setId("1").setMessage("ping").build();
    WebFluxTestFixture expected =
        WebFluxTestFixture.newBuilder().setId("1").setMessage("pong:ping").build();

    ProtobufWebTestClientSupport.expectProtobufEquals(
        ProtobufWebTestClientSupport.postProtobuf(protoClient, "/rx/echo", req), expected);

    JsonNode problem =
        ProblemDetailWebTestClientAssertions.expectProblemDetail(
            baseClient.get().uri("/rx/problem").exchange(), HttpStatus.BAD_REQUEST);
    ProblemDetailWebTestClientAssertions.assertHasTraceId(problem);

    JsonNode noTrace =
        ProblemDetailWebTestClientAssertions.expectProblemDetail(
            baseClient.get().uri("/rx/problem-no-trace").exchange(),
            HttpStatus.INTERNAL_SERVER_ERROR);
    assertThatThrownBy(() -> ProblemDetailWebTestClientAssertions.assertHasTraceId(noTrace))
        .isInstanceOf(AssertionError.class);
  }

  @RestController
  static class TestReactiveController {

    @PostMapping(
        value = "/rx/echo",
        consumes = "application/x-protobuf",
        produces = "application/x-protobuf")
    Mono<WebFluxTestFixture> echo(@RequestBody Mono<WebFluxTestFixture> incoming) {
      return incoming.map(f ->
          WebFluxTestFixture.newBuilder()
              .setId(f.getId())
              .setMessage("pong:" + f.getMessage())
              .build());
    }

    @GetMapping("/rx/problem")
    Mono<ResponseEntity<String>> problem() {
      return Mono.just(
          ResponseEntity.status(HttpStatus.BAD_REQUEST)
              .contentType(MediaType.APPLICATION_PROBLEM_JSON)
              .body(
                  """
                  {"status":400,"title":"Bad Request","detail":"Invalid input","timestamp":"2026-11-26T10:00:00Z","traceId":"0123456789abcdef0123456789abcdef"}
                  """));
    }

    @GetMapping("/rx/problem-no-trace")
    Mono<ResponseEntity<String>> problemNoTrace() {
      return Mono.just(
          ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR)
              .contentType(MediaType.APPLICATION_PROBLEM_JSON)
              .body(
                  """
                  {"status":500,"title":"Internal Server Error","detail":"Failure","timestamp":"2026-11-26T10:00:00Z"}
                  """));
    }
  }
}
