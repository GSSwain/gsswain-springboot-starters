package io.github.gsswain.samples.webflux.domain;

import java.time.Instant;
import java.util.Objects;

/** Immutable domain entity representing a persisted ledger event. */
public record LedgerEvent(
    String id, String eventType, String enrichmentTag, String payload, Instant createdAt) {

  public LedgerEvent {
    if (id == null || id.isBlank()) {
      throw new IllegalArgumentException("id must not be blank");
    }
    if (eventType == null || eventType.isBlank()) {
      throw new IllegalArgumentException("eventType must not be blank");
    }
    if (enrichmentTag == null || enrichmentTag.isBlank()) {
      throw new IllegalArgumentException("enrichmentTag must not be blank");
    }
    if (payload == null || payload.isBlank()) {
      throw new IllegalArgumentException("payload must not be blank");
    }
    Objects.requireNonNull(createdAt, "createdAt must not be null");
  }
}
