package io.github.gsswain.samples.webflux.api;

import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.samples.webflux.proto.EventProto;
import io.github.gsswain.samples.webflux.service.EventLedgerService;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.Map;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Reactive HTTP/2 controller exposing dual Jackson 3 JSON and binary Protobuf endpoints. */
@RestController
@RequestMapping("/api/v1/events")
public class EventController {

  public static final String APPLICATION_X_PROTOBUF = "application/x-protobuf";
  public static final String APPLICATION_PROTOBUF = "application/protobuf";

  private final EventLedgerService service;

  public EventController(EventLedgerService service) {
    this.service = service;
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public Mono<ResponseEntity<EventResponse>> createJson(
      @Valid @RequestBody Mono<CreateEventRequest> request) {
    return request
        .flatMap(req -> service.recordEvent(req.eventType(), req.payload()))
        .map(created ->
            ResponseEntity.created(URI.create("/api/v1/events/" + created.id()))
                .body(EventResponse.from(created)));
  }

  @PostMapping(
      consumes = {APPLICATION_X_PROTOBUF, APPLICATION_PROTOBUF},
      produces = {APPLICATION_X_PROTOBUF, APPLICATION_PROTOBUF})
  public Mono<ResponseEntity<EventProto.LedgerEventResponse>> createProtobuf(
      @RequestBody Mono<EventProto.LedgerEventRequest> request) {
    return request
        .flatMap(req -> service.recordEvent(req.getEventType(), req.getPayload()))
        .map(created ->
            ResponseEntity.created(URI.create("/api/v1/events/" + created.id()))
                .body(toProto(created)));
  }

  @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public Mono<EventResponse> getJson(@PathVariable String id) {
    return service.getEvent(id).map(EventResponse::from);
  }

  @GetMapping(
      value = "/{id}",
      produces = {APPLICATION_X_PROTOBUF, APPLICATION_PROTOBUF})
  public Mono<EventProto.LedgerEventResponse> getProtobuf(@PathVariable String id) {
    return service.getEvent(id).map(EventController::toProto);
  }

  @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
  public Flux<EventResponse> listJson() {
    return service.listEvents().map(EventResponse::from);
  }

  @GetMapping(value = "/trace-check", produces = MediaType.APPLICATION_JSON_VALUE)
  public Mono<Map<String, String>> traceCheck() {
    return service.captureTraceOnBoundedElastic();
  }

  private static EventProto.LedgerEventResponse toProto(LedgerEvent event) {
    return EventProto.LedgerEventResponse.newBuilder()
        .setId(event.id())
        .setEventType(event.eventType())
        .setEnrichmentTag(event.enrichmentTag())
        .setPayload(event.payload())
        .setCreatedAt(event.createdAt().toString())
        .build();
  }
}
