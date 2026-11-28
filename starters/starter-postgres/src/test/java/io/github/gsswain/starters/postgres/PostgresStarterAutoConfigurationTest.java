package io.github.gsswain.starters.postgres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.zaxxer.hikari.HikariDataSource;
import com.zaxxer.hikari.metrics.micrometer.MicrometerMetricsTrackerFactory;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.config.BeanPostProcessor;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;

class PostgresStarterAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  PostgresStarterAutoConfiguration.class,
                  PostgresObservabilityAutoConfiguration.class));

  @Test
  void registersPropertiesHikariPostProcessorAndMetricsPostProcessor() {
    contextRunner
        .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
        .run(context -> {
          assertThat(context).hasSingleBean(PostgresStarterProperties.class);
          assertThat(context).hasSingleBean(HikariDefaultsBeanPostProcessor.class);
          assertThat(context).hasBean("hikariMetricsBeanPostProcessor");

          PostgresStarterProperties props = context.getBean(PostgresStarterProperties.class);
          assertThat(props.pool().maximumPoolSize()).isEqualTo(10);
          assertThat(props.pool().minimumIdle()).isEqualTo(2);
          assertThat(props.timeouts().statementTimeout()).isEqualTo(Duration.ofSeconds(15));
          assertThat(props.timeouts().lockTimeout()).isEqualTo(Duration.ofSeconds(5));
          assertThat(props.flyway().validateOnMigrate()).isTrue();
          assertThat(props.flyway().baselineOnMigrate()).isFalse();
          assertThat(props.observability().includeParameterValues()).isFalse();

          HikariDataSource ds = new HikariDataSource();
          ds.setPoolName("orders-pool");
          context
              .getBean(HikariDefaultsBeanPostProcessor.class)
              .postProcessBeforeInitialization(ds, "dataSource");
          assertThat(ds.getDataSourceProperties().getProperty("options"))
              .isEqualTo("-c statement_timeout=15000 -c lock_timeout=5000");
          assertThat(ds.getDataSourceProperties().getProperty("reWriteBatchedInserts"))
              .isEqualTo("true");
          assertThat(ds.getDataSourceProperties().getProperty("ApplicationName"))
              .isEqualTo("orders-pool");

          BeanPostProcessor metricsBpp =
              context.getBean("hikariMetricsBeanPostProcessor", BeanPostProcessor.class);
          metricsBpp.postProcessBeforeInitialization(ds, "dataSource");
          assertThat(ds.getMetricsTrackerFactory())
              .isInstanceOf(MicrometerMetricsTrackerFactory.class);
        });
  }

  @Test
  void backsOffWhenDisabled() {
    contextRunner
        .withPropertyValues("gsswain.postgres.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(HikariDefaultsBeanPostProcessor.class);
          assertThat(context).doesNotHaveBean("hikariMetricsBeanPostProcessor");
        });
  }

  @Test
  void environmentPostProcessorAppliesLowestPrecedenceDefaults() {
    PostgresDefaultsEnvironmentPostProcessor processor =
        new PostgresDefaultsEnvironmentPostProcessor();
    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources()
        .addFirst(
            new MapPropertySource(
                "user", Map.of("spring.datasource.hikari.maximum-pool-size", "25")));

    processor.postProcessEnvironment(env, new SpringApplication());

    assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);
    assertThat(env.getProperty("spring.datasource.hikari.maximum-pool-size")).isEqualTo("25");
    assertThat(env.getProperty("spring.datasource.hikari.minimum-idle")).isEqualTo("2");
    assertThat(env.getProperty("spring.flyway.validate-on-migrate")).isEqualTo("true");
    assertThat(env.getProperty("spring.flyway.baseline-on-migrate")).isEqualTo("false");
    assertThat(env.getProperty("jdbc.datasource-proxy.query.enable-logging")).isEqualTo("false");

    StandardEnvironment disabled = new StandardEnvironment();
    disabled
        .getPropertySources()
        .addFirst(new MapPropertySource("user", Map.of("gsswain.postgres.enabled", "false")));
    processor.postProcessEnvironment(disabled, new SpringApplication());
    assertThat(
            disabled
                .getPropertySources()
                .contains(PostgresDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
  }

  @Test
  void validatesPoolAndTimeoutBounds() {
    PostgresStarterProperties defaults =
        new PostgresStarterProperties(true, null, null, null, null);
    assertThat(defaults.pool().maximumPoolSize()).isEqualTo(10);
    assertThat(defaults.timeouts().statementTimeout()).isEqualTo(Duration.ofSeconds(15));

    assertThatThrownBy(() -> new PostgresStarterProperties.Pool(0, 0, null, null, null, null, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new PostgresStarterProperties.Pool(5, 6, null, null, null, null, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new PostgresStarterProperties.Pool(
                5, 2, null, Duration.ofMinutes(20), Duration.ofMinutes(10), null, null))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(
            () -> new PostgresStarterProperties.Timeouts(Duration.ZERO, Duration.ofSeconds(5)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new PostgresStarterProperties.Timeouts(Duration.ofSeconds(5), Duration.ofSeconds(-1)))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
