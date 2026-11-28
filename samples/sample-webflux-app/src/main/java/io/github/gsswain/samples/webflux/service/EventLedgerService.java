package io.github.gsswain.samples.webflux.service;

import io.github.gsswain.samples.webflux.client.EnrichmentClient;
import io.github.gsswain.samples.webflux.domain.EventNotFoundException;
import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.samples.webflux.messaging.EventPubSubPublisher;
import io.github.gsswain.samples.webflux.repository.SpannerEventRepository;
import io.micrometer.tracing.Tracer;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/**
 * Reactive orchestration service coordinating downstream WebClient enrichment, Cloud Spanner
 * persistence (offloaded onto {@code boundedElastic}), and Pub/Sub event emission while preserving
 * OpenTelemetry trace and MDC context.
 */
@Service
public class EventLedgerService {

  private static final Logger log = LoggerFactory.getLogger(EventLedgerService.class);

  private final SpannerEventRepository repository;
  private final EnrichmentClient enrichmentClient;
  private final EventPubSubPublisher publisher;
  private final Tracer tracer;

  public EventLedgerService(
      SpannerEventRepository repository,
      EnrichmentClient enrichmentClient,
      EventPubSubPublisher publisher,
      Tracer tracer) {
    this.repository = repository;
    this.enrichmentClient = enrichmentClient;
    this.publisher = publisher;
    this.tracer = tracer;
  }

  public Mono<LedgerEvent> recordEvent(String eventType, String payload) {
    if (eventType == null || eventType.isBlank()) {
      return Mono.error(new IllegalArgumentException("eventType must not be blank"));
    }
    if (payload == null || payload.isBlank()) {
      return Mono.error(new IllegalArgumentException("payload must not be blank"));
    }
    return enrichmentClient
        .enrich(eventType)
        .flatMap(enrichmentTag ->
            Mono.fromCallable(
                    () -> {
                      String traceId = currentTraceId();
                      log.info("Persisting ledger event type={} traceId={}", eventType, traceId);
                      LedgerEvent event =
                          new LedgerEvent(
                              UUID.randomUUID().toString(),
                              eventType,
                              enrichmentTag,
                              payload,
                              Instant.now());
                      return repository.save(event);
                    })
                .subscribeOn(Schedulers.boundedElastic()))
        .flatMap(saved -> publisher.publish(saved).thenReturn(saved));
  }

  public Mono<LedgerEvent> getEvent(String id) {
    return Mono.fromCallable(() -> repository.findById(id))
        .subscribeOn(Schedulers.boundedElastic())
        .flatMap(
            opt -> opt.map(Mono::just).orElseGet(() -> Mono.error(new EventNotFoundException(id))));
  }

  public Flux<LedgerEvent> listEvents() {
    return Mono.fromCallable(repository::findAll)
        .subscribeOn(Schedulers.boundedElastic())
        .flatMapMany(Flux::fromIterable);
  }

  public Mono<Map<String, String>> captureTraceOnBoundedElastic() {
    return Mono.fromCallable(
            () -> {
              String tracerId =
                  tracer.currentSpan() != null ? tracer.currentSpan().context().traceId() : "";
              String mdcId = MDC.get("traceId") != null ? MDC.get("traceId") : "";
              log.info(
                  "Captured reactive trace context on thread={} tracerTraceId={} mdcTraceId={}",
                  Thread.currentThread().getName(),
                  tracerId,
                  mdcId);
              return Map.of(
                  "tracerTraceId",
                  tracerId,
                  "mdcTraceId",
                  mdcId,
                  "thread",
                  Thread.currentThread().getName());
            })
        .subscribeOn(Schedulers.boundedElastic());
  }

  private String currentTraceId() {
    if (tracer.currentSpan() != null) {
      return tracer.currentSpan().context().traceId();
    }
    String mdc = MDC.get("traceId");
    return mdc != null ? mdc : "";
  }
}
