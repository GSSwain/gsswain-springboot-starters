package io.github.gsswain.samples.webflux.repository;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.Mutation;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Statement;
import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.starters.spanner.observability.SpannerObservationHelper;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import org.springframework.stereotype.Repository;

/** Cloud Spanner {@link DatabaseClient}-backed implementation of {@link SpannerEventRepository}. */
@Repository
public class SpannerDatabaseClientEventRepository implements SpannerEventRepository {

  private static final String TABLE = "ledger_events";

  private final DatabaseClient databaseClient;
  private final SpannerObservationHelper observationHelper;

  public SpannerDatabaseClientEventRepository(
      DatabaseClient databaseClient, SpannerObservationHelper observationHelper) {
    this.databaseClient = databaseClient;
    this.observationHelper = observationHelper;
  }

  @Override
  public LedgerEvent save(LedgerEvent event) {
    return observationHelper.observeTransaction(
        "save-ledger-event",
        () -> {
          databaseClient.write(
              List.of(
                  Mutation.newInsertOrUpdateBuilder(TABLE)
                      .set("event_id")
                      .to(event.id())
                      .set("event_type")
                      .to(event.eventType())
                      .set("enrichment_tag")
                      .to(event.enrichmentTag())
                      .set("payload")
                      .to(event.payload())
                      .set("created_at")
                      .to(event.createdAt().toString())
                      .build()));
          return event;
        });
  }

  @Override
  public Optional<LedgerEvent> findById(String id) {
    return observationHelper.observeQuery(
        "SELECT_BY_ID",
        "SELECT event_id, event_type, enrichment_tag, payload, created_at FROM ledger_events WHERE event_id = @id",
        () -> {
          Statement statement =
              Statement.newBuilder(
                      "SELECT event_id, event_type, enrichment_tag, payload, created_at "
                          + "FROM ledger_events WHERE event_id = @id")
                  .bind("id")
                  .to(id)
                  .build();
          try (ResultSet rs = databaseClient.singleUse().executeQuery(statement)) {
            if (!rs.next()) {
              return Optional.empty();
            }
            return Optional.of(mapRow(rs));
          }
        });
  }

  @Override
  public List<LedgerEvent> findAll() {
    return observationHelper.observeQuery(
        "SELECT_ALL",
        "SELECT event_id, event_type, enrichment_tag, payload, created_at FROM ledger_events ORDER BY created_at DESC",
        () -> {
          List<LedgerEvent> events = new ArrayList<>();
          try (ResultSet rs =
              databaseClient
                  .singleUse()
                  .executeQuery(
                      Statement.of(
                          "SELECT event_id, event_type, enrichment_tag, payload, created_at "
                              + "FROM ledger_events ORDER BY created_at DESC"))) {
            while (rs.next()) {
              events.add(mapRow(rs));
            }
          }
          return List.copyOf(events);
        });
  }

  private static LedgerEvent mapRow(ResultSet rs) {
    return new LedgerEvent(
        rs.getString(0),
        rs.getString(1),
        rs.getString(2),
        rs.getString(3),
        Instant.parse(rs.getString(4)));
  }
}
