package io.github.gsswain.starters.pubsub;

import com.google.cloud.spring.autoconfigure.pubsub.GcpPubSubAutoConfiguration;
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
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.health.contributor.HealthIndicator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

/**
 * Spring Boot 4 auto-configuration for {@code springboot-starter-pubsub}.
 *
 * <p>Registers Jackson 3 and Protobuf payload serializers, W3C Trace Context propagation helpers,
 * traced publisher/consumer wrappers, and a bounded Actuator {@link HealthIndicator}.
 */
@AutoConfiguration(
    after = GcpPubSubAutoConfiguration.class,
    afterName = {
      "org.springframework.boot.jackson.autoconfigure.JacksonAutoConfiguration",
      "org.springframework.boot.opentelemetry.autoconfigure.OpenTelemetryAutoConfiguration",
      "org.springframework.boot.micrometer.tracing.autoconfigure.MicrometerTracingAutoConfiguration",
      "org.springframework.boot.micrometer.tracing.opentelemetry.autoconfigure.OpenTelemetryTracingAutoConfiguration",
      "org.springframework.boot.micrometer.tracing.brave.autoconfigure.BraveAutoConfiguration"
    })
@ConditionalOnClass(PubSubTemplate.class)
@ConditionalOnProperty(
    prefix = "gsswain.pubsub",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
@EnableConfigurationProperties(PubSubStarterProperties.class)
public class PubSubStarterAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public Jackson3PubSubPayloadSerializer jackson3PubSubPayloadSerializer(
      ObjectProvider<ObjectMapper> objectMapperProvider) {
    ObjectMapper mapper = objectMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
    return new Jackson3PubSubPayloadSerializer(mapper);
  }

  @Bean
  @ConditionalOnMissingBean
  public ProtobufPubSubPayloadSerializer protobufPubSubPayloadSerializer() {
    return new ProtobufPubSubPayloadSerializer();
  }

  @Bean
  @Primary
  @ConditionalOnMissingBean(name = "pubSubPayloadSerializer")
  public PubSubPayloadSerializer pubSubPayloadSerializer(
      PubSubStarterProperties properties,
      Jackson3PubSubPayloadSerializer jsonSerializer,
      ProtobufPubSubPayloadSerializer protobufSerializer) {
    PubSubPayloadSerializer delegate =
        switch (properties.serializer()) {
          case JSON -> jsonSerializer;
          case PROTOBUF -> protobufSerializer;
        };
    return new PrimaryPubSubPayloadSerializer(delegate);
  }

  @Bean
  @ConditionalOnBean({Tracer.class, Propagator.class})
  @ConditionalOnProperty(
      prefix = "gsswain.pubsub.tracing",
      name = "enabled",
      havingValue = "true",
      matchIfMissing = true)
  @ConditionalOnMissingBean
  public PubSubTraceContextPropagator pubSubTraceContextPropagator(
      Tracer tracer, Propagator propagator, PubSubStarterProperties properties) {
    return new PubSubTraceContextPropagator(
        tracer, propagator, properties.tracing().propagateBaggage());
  }

  @Bean
  @ConditionalOnBean(PubSubTemplate.class)
  @ConditionalOnMissingBean
  public TracedPubSubPublisher tracedPubSubPublisher(
      PubSubTemplate pubSubTemplate,
      PubSubPayloadSerializer serializer,
      ObjectProvider<Tracer> tracerProvider,
      ObjectProvider<PubSubTraceContextPropagator> propagatorProvider) {
    return new TracedPubSubPublisher(
        pubSubTemplate,
        serializer,
        tracerProvider.getIfAvailable(),
        propagatorProvider.getIfAvailable());
  }

  @Bean
  @ConditionalOnMissingBean
  public TracedPubSubMessageHandler tracedPubSubMessageHandler(
      PubSubPayloadSerializer serializer,
      ObjectProvider<Tracer> tracerProvider,
      ObjectProvider<PubSubTraceContextPropagator> propagatorProvider) {
    return new TracedPubSubMessageHandler(
        serializer, tracerProvider.getIfAvailable(), propagatorProvider.getIfAvailable());
  }

  @Bean
  @ConditionalOnClass(HealthIndicator.class)
  @ConditionalOnBean(PubSubAdmin.class)
  @ConditionalOnProperty(
      prefix = "gsswain.pubsub.health",
      name = "enabled",
      havingValue = "true",
      matchIfMissing = true)
  @ConditionalOnMissingBean(name = "gsswainPubSubHealthIndicator")
  public PubSubHealthIndicator gsswainPubSubHealthIndicator(
      PubSubAdmin pubSubAdmin, PubSubStarterProperties properties) {
    var health = properties.health();
    return new PubSubHealthIndicator(pubSubAdmin, health.timeout(), health.probeTopic());
  }

  static final class PrimaryPubSubPayloadSerializer implements PubSubPayloadSerializer {

    private final PubSubPayloadSerializer delegate;

    PrimaryPubSubPayloadSerializer(PubSubPayloadSerializer delegate) {
      this.delegate = delegate;
    }

    @Override
    public String contentType() {
      return delegate.contentType();
    }

    @Override
    public com.google.protobuf.ByteString serialize(Object payload) {
      return delegate.serialize(payload);
    }

    @Override
    public java.util.Map<String, String> attributesFor(Object payload) {
      return delegate.attributesFor(payload);
    }

    @Override
    public <T> T deserialize(com.google.protobuf.ByteString data, Class<T> targetType) {
      return delegate.deserialize(data, targetType);
    }
  }
}
