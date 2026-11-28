package io.github.gsswain.starters.spanner.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.ReadContext;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Statement;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

class SpannerHealthIndicatorTest {

  @Test
  void healthReportsUpWhenValidationQueryReturnsRow() {
    var dbClient = mock(DatabaseClient.class);
    var readCtx = mock(ReadContext.class);
    var rs = mock(ResultSet.class);
    when(dbClient.singleUse()).thenReturn(readCtx);
    when(readCtx.executeQuery(any(Statement.class))).thenReturn(rs);
    when(rs.next()).thenReturn(true);
    when(rs.getLong(0)).thenReturn(1L);

    var indicator = new SpannerHealthIndicator(dbClient, "SELECT 1", Duration.ofSeconds(2));
    Health health = indicator.health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails())
        .containsEntry("validationQuery", "SELECT 1")
        .containsEntry("result", 1L);
  }

  @Test
  void healthReportsZeroWhenResultSetEmpty() {
    var dbClient = mock(DatabaseClient.class);
    var readCtx = mock(ReadContext.class);
    var rs = mock(ResultSet.class);
    when(dbClient.singleUse()).thenReturn(readCtx);
    when(readCtx.executeQuery(any(Statement.class))).thenReturn(rs);
    when(rs.next()).thenReturn(false);

    var indicator = new SpannerHealthIndicator(dbClient, "SELECT 1", Duration.ofSeconds(2));
    Health health = indicator.health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails()).containsEntry("result", 0L);
  }

  @Test
  void healthReportsDownOnExceptionOrTimeout() {
    var failing =
        new SpannerHealthIndicator(
            () -> {
              throw new IllegalStateException("spanner unreachable");
            },
            "SELECT 1",
            Duration.ofSeconds(1));
    Health down = failing.health();
    assertThat(down.getStatus()).isEqualTo(Status.DOWN);
    assertThat(down.getDetails()).containsEntry("validationQuery", "SELECT 1");
    assertThat(down.getDetails().get("error").toString()).contains("spanner unreachable");

    var slow =
        new SpannerHealthIndicator(
            () -> {
              try {
                Thread.sleep(500);
              } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
              }
              return 1L;
            },
            "SELECT 1",
            Duration.ofMillis(30));
    assertThat(slow.health().getStatus()).isEqualTo(Status.DOWN);
  }
}
