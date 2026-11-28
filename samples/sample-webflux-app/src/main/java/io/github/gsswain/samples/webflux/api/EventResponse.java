package io.github.gsswain.samples.webflux.api;

import io.github.gsswain.samples.webflux.domain.LedgerEvent;

/** JSON response DTO for a ledger event. */
public record EventResponse(
    String id, String eventType, String enrichmentTag, String payload, String createdAt) {

  public static EventResponse from(LedgerEvent event) {
    return new EventResponse(
        event.id(),
        event.eventType(),
        event.enrichmentTag(),
        event.payload(),
        event.createdAt().toString());
  }
}
