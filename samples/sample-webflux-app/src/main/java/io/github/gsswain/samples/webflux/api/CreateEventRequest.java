package io.github.gsswain.samples.webflux.api;

import jakarta.validation.constraints.NotBlank;

/** JSON request DTO for creating a new ledger event. */
public record CreateEventRequest(@NotBlank String eventType, @NotBlank String payload) {}
