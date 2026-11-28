package io.github.gsswain.samples.webflux.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import io.github.gsswain.samples.webflux.domain.EventNotFoundException;
import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.samples.webflux.proto.EventProto;
import io.github.gsswain.samples.webflux.service.EventLedgerService;
import io.github.gsswain.starters.webflux.WebFluxProblemDetailAutoConfiguration;
import io.github.gsswain.starters.webflux.WebFluxProtobufAutoConfiguration;
import io.github.gsswain.starters.webflux.test.ProblemDetailWebTestClientAssertions;
import io.github.gsswain.starters.webflux.test.ProtobufWebTestClientSupport;
import java.time.Instant;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.boot.webflux.test.autoconfigure.WebFluxTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import tools.jackson.databind.JsonNode;

@WebFluxTest(controllers = EventController.class)
@ImportAutoConfiguration({
  WebFluxProtobufAutoConfiguration.class,
  WebFluxProblemDetailAutoConfiguration.class
})
class EventControllerWebFluxTest {

  @Autowired WebTestClient webTestClient;
  @MockitoBean EventLedgerService service;

  @Test
  void handlesJsonProtobufValidationAndNotFoundProblemDetails() {
    Instant createdAt = Instant.parse("2026-11-26T10:15:00Z");
    LedgerEvent event = new LedgerEvent("evt-42", "PAYMENT", "priority", "hello", createdAt);

    when(service.recordEvent("PAYMENT", "hello")).thenReturn(Mono.just(event));
    when(service.getEvent("evt-42")).thenReturn(Mono.just(event));
    when(service.getEvent("unknown")).thenReturn(Mono.error(new EventNotFoundException("unknown")));
    when(service.listEvents()).thenReturn(Flux.just(event));
    when(service.captureTraceOnBoundedElastic())
        .thenReturn(Mono.just(Map.of("tracerTraceId", "abc", "mdcTraceId", "abc")));

    // 1. JSON POST + GET + LIST + trace-check
    webTestClient
        .post()
        .uri("/api/v1/events")
        .contentType(MediaType.APPLICATION_JSON)
        .bodyValue(new CreateEventRequest("PAYMENT", "hello"))
        .exchange()
        .expectStatus()
        .isCreated()
        .expectHeader()
        .valueEquals("Location", "/api/v1/events/evt-42")
        .expectBody(EventResponse.class)
        .value(resp -> assertThat(resp.enrichmentTag()).isEqualTo("priority"));

    webTestClient
        .get()
        .uri("/api/v1/events/evt-42")
        .accept(MediaType.APPLICATION_JSON)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody(EventResponse.class)
        .value(resp -> assertThat(resp.id()).isEqualTo("evt-42"));

    webTestClient
        .get()
        .uri("/api/v1/events")
        .accept(MediaType.APPLICATION_JSON)
        .exchange()
        .expectStatus()
        .isOk()
        .expectBodyList(EventResponse.class)
        .hasSize(1);

    webTestClient
        .get()
        .uri("/api/v1/events/trace-check")
        .exchange()
        .expectStatus()
        .isOk()
        .expectBody()
        .jsonPath("$.tracerTraceId")
        .isEqualTo("abc");

    // 2. Protobuf POST + GET via starter-webflux-test helper
    WebTestClient protoClient = ProtobufWebTestClientSupport.withProtobufCodecs(webTestClient);
    EventProto.LedgerEventRequest protoReq =
        EventProto.LedgerEventRequest.newBuilder()
            .setEventType("PAYMENT")
            .setPayload("hello")
            .build();
    EventProto.LedgerEventResponse expectedProto =
        EventProto.LedgerEventResponse.newBuilder()
            .setId("evt-42")
            .setEventType("PAYMENT")
            .setEnrichmentTag("priority")
            .setPayload("hello")
            .setCreatedAt(createdAt.toString())
            .build();

    ProtobufWebTestClientSupport.expectProtobufEquals(
        ProtobufWebTestClientSupport.postProtobuf(protoClient, "/api/v1/events", protoReq)
            .expectStatus()
            .isCreated(),
        expectedProto);

    ProtobufWebTestClientSupport.expectProtobufEquals(
        protoClient
            .get()
            .uri("/api/v1/events/evt-42")
            .accept(ProtobufWebTestClientSupport.APPLICATION_X_PROTOBUF)
            .exchange()
            .expectStatus()
            .isOk(),
        expectedProto);

    // 3. RFC 7807 ProblemDetail for 400 validation and 404 not found
    JsonNode badReq =
        ProblemDetailWebTestClientAssertions.expectProblemDetail(
            webTestClient
                .post()
                .uri("/api/v1/events")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(new CreateEventRequest("", ""))
                .exchange(),
            HttpStatus.BAD_REQUEST);
    assertThat(badReq.path("title").asString("")).isEqualTo("Validation Error");

    ProblemDetailWebTestClientAssertions.expectProblemDetail(
        webTestClient
            .get()
            .uri("/api/v1/events/unknown")
            .accept(MediaType.APPLICATION_JSON)
            .exchange(),
        HttpStatus.NOT_FOUND);
  }
}
