package io.github.gsswain.samples.webflux.domain;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Raised when a requested ledger event ID does not exist. */
public class EventNotFoundException extends ResponseStatusException {

  public EventNotFoundException(String eventId) {
    super(HttpStatus.NOT_FOUND, "Ledger event not found: " + eventId);
  }
}
