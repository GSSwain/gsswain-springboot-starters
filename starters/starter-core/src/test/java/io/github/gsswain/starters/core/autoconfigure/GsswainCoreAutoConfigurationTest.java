package io.github.gsswain.starters.core.autoconfigure;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.github.gsswain.starters.core.properties.GsswainCoreProperties;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.micrometer.metrics.autoconfigure.MeterRegistryCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class GsswainCoreAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(GsswainCoreAutoConfiguration.class));

  @Test
  void registersPropertiesAndCommonMetricsTagsByDefault() {
    contextRunner
        .withPropertyValues("spring.application.name=orders-svc", "gsswain.core.environment=prod")
        .run(context -> {
          assertThat(context).hasSingleBean(GsswainCoreProperties.class);
          assertThat(context).hasBean("gsswainCommonMetricsTagsCustomizer");

          GsswainCoreProperties props = context.getBean(GsswainCoreProperties.class);
          assertThat(props.enabled()).isTrue();
          assertThat(props.environment()).isEqualTo("prod");
          assertThat(props.logging().format()).isEqualTo(GsswainCoreProperties.LogFormat.JSON);
          assertThat(props.tracing().enabled()).isTrue();
          assertThat(props.tracing().samplingProbability()).isEqualTo(1.0);

          @SuppressWarnings("unchecked")
          MeterRegistryCustomizer<MeterRegistry> customizer =
              context.getBean("gsswainCommonMetricsTagsCustomizer", MeterRegistryCustomizer.class);
          SimpleMeterRegistry registry = new SimpleMeterRegistry();
          customizer.customize(registry);
          registry.counter("orders.created").increment();

          var meter = registry.find("orders.created").counter();
          assertThat(meter).isNotNull();
          assertThat(meter.getId().getTag("application")).isEqualTo("orders-svc");
          assertThat(meter.getId().getTag("environment")).isEqualTo("prod");
        });
  }

  @Test
  void backsOffWhenDisabled() {
    contextRunner
        .withPropertyValues("gsswain.core.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(GsswainCoreAutoConfiguration.class);
          assertThat(context).doesNotHaveBean("gsswainCommonMetricsTagsCustomizer");
        });
  }

  @Test
  void respectsUserProvidedCustomizerBean() {
    MeterRegistryCustomizer<MeterRegistry> custom =
        registry -> registry.config().commonTags("custom", "yes");

    contextRunner
        .withBean("gsswainCommonMetricsTagsCustomizer", MeterRegistryCustomizer.class, () -> custom)
        .run(context ->
            assertThat(context.getBean("gsswainCommonMetricsTagsCustomizer")).isSameAs(custom));
  }

  @Test
  void appliesRecordDefaultsAndValidatesSamplingRange() {
    GsswainCoreProperties props = new GsswainCoreProperties(true, " ", null, null);
    assertThat(props.environment()).isEqualTo("local");
    assertThat(props.logging().format()).isEqualTo(GsswainCoreProperties.LogFormat.JSON);
    assertThat(props.tracing().enabled()).isTrue();
    assertThat(props.tracing().samplingProbability()).isEqualTo(1.0);

    GsswainCoreProperties.Logging logging = new GsswainCoreProperties.Logging(null, "proj-1");
    assertThat(logging.format()).isEqualTo(GsswainCoreProperties.LogFormat.JSON);

    assertThatThrownBy(() -> new GsswainCoreProperties.Tracing(true, -0.1))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new GsswainCoreProperties.Tracing(true, 1.5))
        .isInstanceOf(IllegalArgumentException.class);
  }
}
