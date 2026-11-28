package io.github.gsswain.starters.pubsub;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

import com.google.cloud.spring.pubsub.PubSubAdmin;
import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import io.github.gsswain.starters.pubsub.health.PubSubHealthIndicator;
import io.github.gsswain.starters.pubsub.serialization.Jackson3PubSubPayloadSerializer;
import io.github.gsswain.starters.pubsub.serialization.ProtobufPubSubPayloadSerializer;
import io.github.gsswain.starters.pubsub.serialization.PubSubPayloadSerializer;
import io.github.gsswain.starters.pubsub.tracing.PubSubTraceContextPropagator;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubMessageHandler;
import io.github.gsswain.starters.pubsub.tracing.TracedPubSubPublisher;
import io.micrometer.tracing.Tracer;
import io.micrometer.tracing.propagation.Propagator;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;

class PubSubStarterAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(PubSubStarterAutoConfiguration.class))
          .withBean(PubSubTemplate.class, () -> mock(PubSubTemplate.class))
          .withBean(PubSubAdmin.class, () -> mock(PubSubAdmin.class))
          .withBean(Tracer.class, () -> mock(Tracer.class))
          .withBean(Propagator.class, () -> mock(Propagator.class));

  @Test
  void registersDefaultBeansWithJsonSerializer() {
    contextRunner.run(context -> {
      assertThat(context).hasSingleBean(Jackson3PubSubPayloadSerializer.class);
      assertThat(context).hasSingleBean(ProtobufPubSubPayloadSerializer.class);
      PubSubPayloadSerializer primary = context.getBean(PubSubPayloadSerializer.class);
      assertThat(primary.contentType()).isEqualTo(Jackson3PubSubPayloadSerializer.APPLICATION_JSON);
      assertThat(primary.attributesFor(Map.of("k", "v")))
          .containsEntry(PubSubPayloadSerializer.CONTENT_TYPE_ATTRIBUTE, "application/json");
      assertThat(primary.deserialize(primary.serialize(Map.of("k", "v")), Map.class))
          .containsEntry("k", "v");
      assertThat(context).hasSingleBean(PubSubTraceContextPropagator.class);
      assertThat(context).hasSingleBean(TracedPubSubPublisher.class);
      assertThat(context).hasSingleBean(TracedPubSubMessageHandler.class);
      assertThat(context).hasSingleBean(PubSubHealthIndicator.class);
    });
  }

  @Test
  void switchesPrimarySerializerToProtobufWhenConfigured() {
    contextRunner
        .withPropertyValues("gsswain.pubsub.serializer=PROTOBUF")
        .run(context ->
            assertThat(context.getBean(PubSubPayloadSerializer.class).contentType())
                .isEqualTo(ProtobufPubSubPayloadSerializer.APPLICATION_X_PROTOBUF));
  }

  @Test
  void backsOffWhenDisabled() {
    contextRunner
        .withPropertyValues("gsswain.pubsub.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(PubSubStarterAutoConfiguration.class);
          assertThat(context).doesNotHaveBean(TracedPubSubPublisher.class);
          assertThat(context).doesNotHaveBean(PubSubHealthIndicator.class);
        });
  }

  @Test
  void respectsIndividualTracingAndHealthToggles() {
    contextRunner
        .withPropertyValues(
            "gsswain.pubsub.tracing.enabled=false", "gsswain.pubsub.health.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(PubSubTraceContextPropagator.class);
          assertThat(context).doesNotHaveBean(PubSubHealthIndicator.class);
          assertThat(context).hasSingleBean(TracedPubSubPublisher.class);
        });
  }
}
