package io.github.gsswain.starters.spanner;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.Mutation;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Statement;
import io.github.gsswain.starters.spanner.health.SpannerHealthIndicator;
import io.github.gsswain.starters.spanner.observability.SpannerObservationHelper;
import io.github.gsswain.starters.spanner.test.EnableSpannerEmulatorTest;
import io.github.gsswain.starters.spanner.test.SpannerEmulatorBootstrapper;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.health.contributor.Status;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;

@SpringBootTest(
    classes = SpannerStarterIntegrationTest.TestApp.class,
    properties = {"gsswain.core.logging.format=CONSOLE"})
@EnableSpannerEmulatorTest
class SpannerStarterIntegrationTest {

  @Configuration
  @EnableAutoConfiguration
  static class TestApp {}

  @Autowired private DatabaseClient databaseClient;
  @Autowired private SpannerObservationHelper observationHelper;
  @Autowired private SpannerHealthIndicator healthIndicator;

  @Test
  void bootstrapsSchemaExecutesCrudEmitsObservationAndReportsHealthUp() {
    assertThat(healthIndicator.health().getStatus()).isEqualTo(Status.UP);

    observationHelper.observeTransaction(
        "insert-ledger-entry",
        () -> {
          databaseClient.write(
              List.of(
                  Mutation.newInsertOrUpdateBuilder("ledger_entries")
                      .set("entry_id")
                      .to("e-100")
                      .set("description")
                      .to("Initial deposit")
                      .set("amount_cents")
                      .to(2500L)
                      .build()));
          return null;
        });

    long amount =
        observationHelper.observeQuery(
            "SELECT",
            "SELECT amount_cents FROM ledger_entries WHERE entry_id = 'e-100'",
            () -> {
              try (ResultSet rs =
                  databaseClient
                      .singleUse()
                      .executeQuery(
                          Statement.newBuilder(
                                  "SELECT amount_cents FROM ledger_entries WHERE entry_id = @id")
                              .bind("id")
                              .to("e-100")
                              .build())) {
                assertThat(rs.next()).isTrue();
                return rs.getLong(0);
              }
            });

    assertThat(amount).isEqualTo(2500L);
    assertThat(SpannerEmulatorBootstrapper.truncateAllTables(databaseClient))
        .isGreaterThanOrEqualTo(1);
  }
}
