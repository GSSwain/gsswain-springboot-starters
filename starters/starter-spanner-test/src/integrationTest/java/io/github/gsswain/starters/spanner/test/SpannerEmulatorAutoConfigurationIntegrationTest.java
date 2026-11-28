package io.github.gsswain.starters.spanner.test;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.ResultSet;
import com.google.cloud.spanner.Statement;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.testcontainers.gcloud.SpannerEmulatorContainer;

@SpringBootTest(
    classes = SpannerEmulatorAutoConfigurationIntegrationTest.TestApp.class,
    properties = {"gsswain.core.logging.format=CONSOLE"})
@EnableSpannerEmulatorTest
class SpannerEmulatorAutoConfigurationIntegrationTest {

  @Configuration
  @EnableAutoConfiguration
  static class TestApp {}

  @Autowired private SpannerEmulatorContainer container;
  @Autowired private DatabaseClient databaseClient;
  @Autowired private SpannerEmulatorBootstrapper bootstrapper;

  @Test
  void autoStartsEmulatorAppliesDdlAndSupportsIdempotentRebootstrap() {
    assertThat(container.isRunning()).isTrue();

    try (ResultSet rs =
        databaseClient
            .singleUse()
            .executeQuery(
                Statement.of(
                    "SELECT table_name FROM information_schema.tables "
                        + "WHERE table_name = 'bootstrap_check'"))) {
      assertThat(rs.next()).isTrue();
      assertThat(rs.getString(0)).isEqualTo("bootstrap_check");
    }

    // Re-running bootstrapper is idempotent
    bootstrapper.bootstrap(List.of("classpath*:db/spanner/*.sql"));
  }
}
