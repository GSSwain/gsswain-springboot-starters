package io.github.gsswain.starters.spanner;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.google.cloud.spanner.DatabaseClient;
import com.google.cloud.spanner.DatabaseId;
import com.google.cloud.spanner.SessionPoolOptions;
import com.google.cloud.spanner.Spanner;
import com.google.gson.Gson;
import io.github.gsswain.starters.spanner.health.SpannerHealthIndicator;
import io.github.gsswain.starters.spanner.observability.SpannerObservationHelper;
import io.github.gsswain.starters.spanner.observability.SpannerOpenTelemetryCustomizer;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class SpannerStarterAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  SpannerOptionsAutoConfiguration.class, SpannerStarterAutoConfiguration.class))
          .withBean(DatabaseClient.class, () -> mock(DatabaseClient.class));

  @Test
  void registersDefaultSpannerBeans() {
    contextRunner.run(context -> {
      assertThat(context).hasSingleBean(SpannerOpenTelemetryCustomizer.class);
      assertThat(context).hasSingleBean(SpannerOptionsConfiguration.class);
      assertThat(context).hasSingleBean(SessionPoolOptions.class);
      assertThat(context).hasSingleBean(Gson.class);
      assertThat(context).hasSingleBean(SpannerObservationHelper.class);
      assertThat(context).hasSingleBean(SpannerHealthIndicator.class);
      assertThat(context.getBean(SessionPoolOptions.class).getMinSessions()).isEqualTo(10);
      assertThat(context.getBean(SessionPoolOptions.class).getMaxSessions()).isEqualTo(100);
    });
  }

  @Test
  void createsDatabaseClientFromSpannerAndDatabaseIdWhenMissing() {
    Spanner spanner = mock(Spanner.class);
    DatabaseId dbId = DatabaseId.of("p", "i", "d");
    DatabaseClient dbClient = mock(DatabaseClient.class);
    when(spanner.getDatabaseClient(dbId)).thenReturn(dbClient);

    new ApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(
                SpannerOptionsAutoConfiguration.class, SpannerStarterAutoConfiguration.class))
        .withBean(Spanner.class, () -> spanner)
        .withBean(DatabaseId.class, () -> dbId)
        .run(context -> {
          assertThat(context.getBean(DatabaseClient.class)).isSameAs(dbClient);
          assertThat(context).hasSingleBean(SpannerHealthIndicator.class);
        });

    new ApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(
                SpannerOptionsAutoConfiguration.class, SpannerStarterAutoConfiguration.class))
        .withBean(Spanner.class, () -> spanner)
        .withBean(
            com.google.cloud.spring.data.spanner.core.admin.DatabaseIdProvider.class,
            () -> () -> dbId)
        .run(context -> {
          assertThat(context.getBean(DatabaseClient.class)).isSameAs(dbClient);
          assertThat(context).hasSingleBean(SpannerHealthIndicator.class);
        });
  }

  @Test
  void backsOffWhenDisabled() {
    contextRunner
        .withPropertyValues("gsswain.spanner.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(SessionPoolOptions.class);
          assertThat(context).doesNotHaveBean(SpannerObservationHelper.class);
          assertThat(context).doesNotHaveBean(SpannerHealthIndicator.class);
        });
  }

  @Test
  void disablesHealthIndicatorWhenPropertyFalse() {
    contextRunner
        .withPropertyValues(
            "gsswain.spanner.health.enabled=false",
            "gsswain.spanner.observability.record-statement=true")
        .run(context -> {
          assertThat(context).doesNotHaveBean(SpannerHealthIndicator.class);
          assertThat(context.getBean(SpannerObservationHelper.class).isRecordStatement()).isTrue();
        });
  }
}
