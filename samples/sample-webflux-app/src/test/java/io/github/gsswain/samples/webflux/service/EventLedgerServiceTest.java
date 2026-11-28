package io.github.gsswain.samples.webflux.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.ReadContext;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Statement;
import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.cloud.spring.pubsub.support.BasicAcknowledgeablePubsubMessage;
import io.github.gsswain.samples.webflux.client.EnrichmentClient;
import io.github.gsswain.samples.webflux.client.WebClientEnrichmentClient;
import io.github.gsswain.samples.webflux.domain.EventNotFoundException;
import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.samples.webflux.messaging.EventPubSubPublisher;
import io.github.gsswain.samples.webflux.messaging.EventPubSubSubscriber;
import io.github.gsswain.samples.webflux.messaging.TracedEventPubSubPublisher;
import io.github.gsswain.samples.webflux.repository.SpannerDatabaseClientEventRepository;
import io.github.gsswain.samples.webflux.repository.SpannerEventRepository;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubMessageHandler;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import io.github.gsswain.starters.spanner.observability.SpannerObservationHelper;
import io.micrometer.observation.ObservationRegistry;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.reactive.function.client.ClientResponse;
import org.springframework.web.reactive.function.client.ExchangeFunction;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class EventLedgerServiceTest {

  @Test
  void recordsGetsListsEventsAndValidatesInputs() {
    SpannerEventRepository repository = mock(SpannerEventRepository.class);
    EnrichmentClient enrichmentClient = mock(EnrichmentClient.class);
    EventPubSubPublisher publisher = mock(EventPubSubPublisher.class);
    Tracer tracer = mockTracer("4bf92f3577b34da6a3ce929d0e0e4736");

    when(enrichmentClient.enrich("ORDER_CREATED")).thenReturn(Mono.just("tier-gold"));
    when(repository.save(any(LedgerEvent.class))).thenAnswer(inv -> inv.getArgument(0));
    when(publisher.publish(any(LedgerEvent.class))).thenReturn(Mono.just("msg-1"));

    EventLedgerService service =
        new EventLedgerService(repository, enrichmentClient, publisher, tracer);

    StepVerifier.create(service.recordEvent("ORDER_CREATED", "{\"amount\":50}"))
        .assertNext(saved -> {
          assertThat(saved.id()).isNotBlank();
          assertThat(saved.eventType()).isEqualTo("ORDER_CREATED");
          assertThat(saved.enrichmentTag()).isEqualTo("tier-gold");
          assertThat(saved.payload()).isEqualTo("{\"amount\":50}");
          assertThat(saved.createdAt()).isNotNull();
        })
        .verifyComplete();

    verify(repository).save(any(LedgerEvent.class));
    verify(publisher).publish(any(LedgerEvent.class));

    StepVerifier.create(service.recordEvent(" ", "payload"))
        .expectError(IllegalArgumentException.class)
        .verify();
    StepVerifier.create(service.recordEvent(null, "payload"))
        .expectError(IllegalArgumentException.class)
        .verify();
    StepVerifier.create(service.recordEvent("TYPE", ""))
        .expectError(IllegalArgumentException.class)
        .verify();
    StepVerifier.create(service.recordEvent("TYPE", null))
        .expectError(IllegalArgumentException.class)
        .verify();

    LedgerEvent existing =
        new LedgerEvent(
            "evt-1", "ORDER_CREATED", "tier-gold", "body", Instant.parse("2026-11-26T00:00:00Z"));
    when(repository.findById("evt-1")).thenReturn(Optional.of(existing));
    when(repository.findById("missing")).thenReturn(Optional.empty());
    when(repository.findAll()).thenReturn(List.of(existing));

    StepVerifier.create(service.getEvent("evt-1")).expectNext(existing).verifyComplete();

    StepVerifier.create(service.getEvent("missing"))
        .expectError(EventNotFoundException.class)
        .verify();

    StepVerifier.create(service.listEvents()).expectNext(existing).verifyComplete();

    MDC.put("traceId", "mdc-trace-123");
    try {
      StepVerifier.create(service.captureTraceOnBoundedElastic())
          .assertNext(map -> {
            assertThat(map.get("tracerTraceId")).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");
            assertThat(map.get("thread")).containsIgnoringCase("boundedElastic-");
          })
          .verifyComplete();
    } finally {
      MDC.remove("traceId");
    }

    // Exercise fallback traceId path when no active span
    Tracer emptyTracer = mock(Tracer.class);
    when(emptyTracer.currentSpan()).thenReturn(null);
    EventLedgerService noSpanService =
        new EventLedgerService(repository, enrichmentClient, publisher, emptyTracer);
    StepVerifier.create(noSpanService.recordEvent("ORDER_CREATED", "p"))
        .expectNextCount(1)
        .verifyComplete();
    StepVerifier.create(noSpanService.captureTraceOnBoundedElastic())
        .assertNext(map -> assertThat(map.get("tracerTraceId")).isEmpty())
        .verifyComplete();
  }

  @Test
  void validatesLedgerEventDomainInvariants() {
    Instant now = Instant.now();
    assertThatThrownBy(() -> new LedgerEvent("", "T", "tag", "p", now))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new LedgerEvent("id", " ", "tag", "p", now))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new LedgerEvent("id", "T", "", "p", now))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new LedgerEvent("id", "T", "tag", "", now))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new LedgerEvent("id", "T", "tag", "p", null))
        .isInstanceOf(NullPointerException.class);
  }

  @Test
  void testsRepositoryClientPublisherAndSubscriberUnits() {
    // 1. SpannerDatabaseClientEventRepository
    DatabaseClient dbClient = mock(DatabaseClient.class);
    ReadContext readCtx = mock(ReadContext.class);
    when(dbClient.singleUse()).thenReturn(readCtx);
    SpannerObservationHelper obsHelper =
        new SpannerObservationHelper(ObservationRegistry.NOOP, false);
    var repo = new SpannerDatabaseClientEventRepository(dbClient, obsHelper);

    Instant ts = Instant.parse("2026-11-26T10:00:00Z");
    LedgerEvent evt = new LedgerEvent("id-1", "TYPE", "tag-1", "body", ts);
    assertThat(repo.save(evt)).isEqualTo(evt);
    verify(dbClient).write(any());

    ResultSet foundRs = mock(ResultSet.class);
    when(foundRs.next()).thenReturn(true, false);
    when(foundRs.getString(0)).thenReturn("id-1");
    when(foundRs.getString(1)).thenReturn("TYPE");
    when(foundRs.getString(2)).thenReturn("tag-1");
    when(foundRs.getString(3)).thenReturn("body");
    when(foundRs.getString(4)).thenReturn(ts.toString());
    when(readCtx.executeQuery(any(Statement.class))).thenReturn(foundRs);
    assertThat(repo.findById("id-1")).contains(evt);

    ResultSet emptyRs = mock(ResultSet.class);
    when(emptyRs.next()).thenReturn(false);
    when(readCtx.executeQuery(any(Statement.class))).thenReturn(emptyRs);
    assertThat(repo.findById("missing")).isEmpty();

    ResultSet listRs = mock(ResultSet.class);
    when(listRs.next()).thenReturn(true, false);
    when(listRs.getString(0)).thenReturn("id-1");
    when(listRs.getString(1)).thenReturn("TYPE");
    when(listRs.getString(2)).thenReturn("tag-1");
    when(listRs.getString(3)).thenReturn("body");
    when(listRs.getString(4)).thenReturn(ts.toString());
    when(readCtx.executeQuery(any(Statement.class))).thenReturn(listRs);
    assertThat(repo.findAll()).containsExactly(evt);

    // 2. WebClientEnrichmentClient
    ExchangeFunction okExchange =
        req ->
            Mono.just(
                ClientResponse.create(HttpStatus.OK)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"tag\":\"enriched-v1\"}")
                    .build());
    var enrichClient =
        new WebClientEnrichmentClient(WebClient.builder().exchangeFunction(okExchange).build());
    StepVerifier.create(enrichClient.enrich("PAYMENT")).expectNext("enriched-v1").verifyComplete();

    ExchangeFunction blankExchange =
        req ->
            Mono.just(
                ClientResponse.create(HttpStatus.OK)
                    .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .body("{\"tag\":\"\"}")
                    .build());
    var fallbackClient =
        new WebClientEnrichmentClient(WebClient.builder().exchangeFunction(blankExchange).build());
    StepVerifier.create(fallbackClient.enrich("PAYMENT"))
        .expectNext("default-tag")
        .verifyComplete();

    // 3. TracedEventPubSubPublisher
    TracedPubSubPublisher tracedPub = mock(TracedPubSubPublisher.class);
    when(tracedPub.publish(eq("ledger-events"), eq(evt)))
        .thenReturn(CompletableFuture.completedFuture("pubsub-123"));
    var eventPub = new TracedEventPubSubPublisher(tracedPub, "ledger-events");
    StepVerifier.create(eventPub.publish(evt)).expectNext("pubsub-123").verifyComplete();

    // 4. EventPubSubSubscriber
    PubSubTemplate pubSubTemplate = mock(PubSubTemplate.class);
    TracedPubSubMessageHandler msgHandler = mock(TracedPubSubMessageHandler.class);
    Tracer tracer = mockTracer("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
    var subscriber =
        new EventPubSubSubscriber(pubSubTemplate, msgHandler, tracer, "ledger-events-sub");
    BasicAcknowledgeablePubsubMessage ack = mock(BasicAcknowledgeablePubsubMessage.class);
    AtomicReference<EventPubSubSubscriber.ConsumedEvent> callbackRef = new AtomicReference<>();
    subscriber.handleMessage(evt, ack, callbackRef::set);
    verify(ack).ack();
    assertThat(callbackRef.get().traceId()).isEqualTo("aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa");
    assertThat(subscriber.consumedEvents()).hasSize(1);
    subscriber.clearConsumed();
    assertThat(subscriber.consumedEvents()).isEmpty();
  }

  private static Tracer mockTracer(String traceId) {
    Tracer tracer = mock(Tracer.class);
    Span span = mock(Span.class);
    TraceContext ctx = mock(TraceContext.class);
    when(ctx.traceId()).thenReturn(traceId);
    when(span.context()).thenReturn(ctx);
    when(tracer.currentSpan()).thenReturn(span);
    return tracer;
  }
}
