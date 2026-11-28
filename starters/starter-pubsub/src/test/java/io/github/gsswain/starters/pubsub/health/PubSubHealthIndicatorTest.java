package io.github.gsswain.starters.pubsub.health;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.google.cloud.spring.pubsub.PubSubAdmin;
import com.google.pubsub.v1.Topic;
import java.time.Duration;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.health.contributor.Health;
import org.springframework.boot.health.contributor.Status;

class PubSubHealthIndicatorTest {

  @Test
  void healthReportsUpWhenListingTopicsSucceeds() {
    var admin = mock(PubSubAdmin.class);
    when(admin.listTopics())
        .thenReturn(List.of(Topic.newBuilder().setName("projects/p/topics/t1").build()));

    var indicator = new PubSubHealthIndicator(admin, Duration.ofSeconds(2), "");
    Health health = indicator.health();

    assertThat(health.getStatus()).isEqualTo(Status.UP);
    assertThat(health.getDetails())
        .containsEntry("probe", "listTopics")
        .containsEntry("result", "topics:1");
  }

  @Test
  void healthReportsUpWhenProbeTopicExistsAndDownWhenMissing() {
    var admin = mock(PubSubAdmin.class);
    when(admin.getTopic("orders"))
        .thenReturn(Topic.newBuilder().setName("projects/p/topics/orders").build());
    when(admin.getTopic("missing")).thenReturn(null);

    var upIndicator = new PubSubHealthIndicator(admin, Duration.ofSeconds(2), "orders");
    Health up = upIndicator.health();
    assertThat(up.getStatus()).isEqualTo(Status.UP);
    assertThat(up.getDetails())
        .containsEntry("probe", "topic:orders")
        .containsEntry("result", "projects/p/topics/orders");

    var downIndicator = new PubSubHealthIndicator(admin, Duration.ofSeconds(2), "missing");
    Health down = downIndicator.health();
    assertThat(down.getStatus()).isEqualTo(Status.DOWN);
    assertThat(down.getDetails()).containsEntry("probe", "topic:missing");
  }

  @Test
  void healthReportsDownOnTimeoutOrException() {
    var slowIndicator =
        new PubSubHealthIndicator(
            () -> {
              try {
                Thread.sleep(500);
              } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
              }
              return "late";
            },
            Duration.ofMillis(30),
            "slow");
    assertThat(slowIndicator.health().getStatus()).isEqualTo(Status.DOWN);

    var failingIndicator =
        new PubSubHealthIndicator(
            () -> {
              throw new IllegalStateException("unavailable");
            },
            Duration.ofSeconds(1),
            "err");
    Health down = failingIndicator.health();
    assertThat(down.getStatus()).isEqualTo(Status.DOWN);
    assertThat(down.getDetails().get("error").toString()).contains("unavailable");
  }
}
