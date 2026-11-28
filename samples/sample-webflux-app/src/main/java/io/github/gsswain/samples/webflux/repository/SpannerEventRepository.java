package io.github.gsswain.samples.webflux.repository;

import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import java.util.List;
import java.util.Optional;

/** Persistence abstraction for Cloud Spanner ledger events. */
public interface SpannerEventRepository {

  LedgerEvent save(LedgerEvent event);

  Optional<LedgerEvent> findById(String id);

  List<LedgerEvent> findAll();
}
