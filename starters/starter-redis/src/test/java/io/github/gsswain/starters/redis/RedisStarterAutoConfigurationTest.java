package io.github.gsswain.starters.redis;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.google.auth.oauth2.AccessToken;
import com.google.auth.oauth2.GoogleCredentials;
import com.google.protobuf.StringValue;
import io.github.gsswain.starters.redis.lettuce.GcpIamRedisCredentialsProvider;
import io.github.gsswain.starters.redis.lettuce.LettuceDefaultsCustomizer;
import io.github.gsswain.starters.redis.lettuce.MemorystoreSslOptionsFactory;
import io.github.gsswain.starters.redis.observability.LettuceObservabilityAutoConfiguration;
import io.github.gsswain.starters.redis.serialization.Jackson3RedisSerializer;
import io.github.gsswain.starters.redis.serialization.ProtobufRedisSerializer;
import io.lettuce.core.RedisCredentials;
import io.lettuce.core.resource.ClientResources;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import io.micrometer.observation.ObservationRegistry;
import java.io.IOException;
import java.time.Duration;
import java.util.Date;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.data.redis.autoconfigure.ClientResourcesBuilderCustomizer;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.DefaultResourceLoader;
import org.springframework.data.redis.cache.RedisCacheConfiguration;
import org.springframework.data.redis.connection.RedisConnectionFactory;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.data.redis.serializer.SerializationException;
import tools.jackson.databind.json.JsonMapper;

class RedisStarterAutoConfigurationTest {

  private final ApplicationContextRunner contextRunner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  RedisStarterAutoConfiguration.class,
                  LettuceObservabilityAutoConfiguration.class));

  record SampleDto(String id, int count) {}

  @Test
  void registersTemplateCacheConfigLettuceAndObservabilityCustomizers() {
    contextRunner
        .withPropertyValues("spring.application.name=orders-svc")
        .withBean(RedisConnectionFactory.class, () -> mock(RedisConnectionFactory.class))
        .withBean(MeterRegistry.class, SimpleMeterRegistry::new)
        .withBean(ObservationRegistry.class, ObservationRegistry::create)
        .run(context -> {
          assertThat(context).hasSingleBean(RedisStarterProperties.class);
          assertThat(context).hasSingleBean(MemorystoreSslOptionsFactory.class);
          assertThat(context).hasBean("gsswainLettuceDefaultsCustomizer");
          assertThat(context).hasBean("gsswainLettuceObservabilityCustomizer");
          assertThat(context).hasBean("redisTemplate");
          assertThat(context).hasSingleBean(RedisCacheConfiguration.class);

          RedisTemplate<?, ?> template = context.getBean("redisTemplate", RedisTemplate.class);
          assertThat(template.getKeySerializer()).isNotNull();
          assertThat(template.getValueSerializer()).isNotNull();

          RedisCacheConfiguration cacheCfg = context.getBean(RedisCacheConfiguration.class);
          assertThat(cacheCfg.getTtlFunction().getTimeToLive("k", "v"))
              .isEqualTo(Duration.ofMinutes(10));
          assertThat(cacheCfg.getAllowCacheNullValues()).isFalse();
          assertThat(cacheCfg.getKeyPrefixFor("items")).isEqualTo("orders-svc:items::");

          LettuceClientConfigurationBuilderCustomizer customizer =
              context.getBean(
                  "gsswainLettuceDefaultsCustomizer",
                  LettuceClientConfigurationBuilderCustomizer.class);
          LettuceClientConfiguration.LettuceClientConfigurationBuilder builder =
              LettuceClientConfiguration.builder();
          customizer.customize(builder);
          LettuceClientConfiguration built = builder.build();
          assertThat(built.getCommandTimeout()).isEqualTo(Duration.ofSeconds(2));
          assertThat(built.getShutdownTimeout()).isEqualTo(Duration.ofMillis(100));
          assertThat(built.isUseSsl()).isFalse();

          ClientResourcesBuilderCustomizer obsCustomizer =
              context.getBean(
                  "gsswainLettuceObservabilityCustomizer", ClientResourcesBuilderCustomizer.class);
          ClientResources.Builder resBuilder = ClientResources.builder();
          obsCustomizer.customize(resBuilder);
          ClientResources resources = resBuilder.build();
          try {
            assertThat(resources.commandLatencyRecorder()).isNotNull();
            assertThat(resources.tracing()).isNotNull();
          } finally {
            resources.shutdown().awaitUninterruptibly();
          }
        });
  }

  @Test
  void backsOffWhenDisabled() {
    contextRunner
        .withPropertyValues("gsswain.redis.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean(MemorystoreSslOptionsFactory.class);
          assertThat(context).doesNotHaveBean("gsswainLettuceDefaultsCustomizer");
          assertThat(context).doesNotHaveBean("gsswainLettuceObservabilityCustomizer");
        });
  }

  @Test
  void jackson3AndProtobufSerializersRoundTripAndHandleEdgeCases() {
    Jackson3RedisSerializer<SampleDto> jsonSerializer =
        new Jackson3RedisSerializer<>(JsonMapper.builder().build(), SampleDto.class);
    byte[] bytes = jsonSerializer.serialize(new SampleDto("abc", 7));
    assertThat(jsonSerializer.deserialize(bytes)).isEqualTo(new SampleDto("abc", 7));
    assertThat(jsonSerializer.serialize(null)).isEmpty();
    assertThat(jsonSerializer.deserialize(null)).isNull();
    assertThat(jsonSerializer.deserialize(new byte[0])).isNull();
    assertThatThrownBy(() -> jsonSerializer.deserialize("{not-json".getBytes()))
        .isInstanceOf(SerializationException.class);

    ProtobufRedisSerializer<StringValue> protoSerializer =
        ProtobufRedisSerializer.of(StringValue.parser());
    StringValue msg = StringValue.of("hello-redis");
    byte[] protoBytes = protoSerializer.serialize(msg);
    assertThat(protoSerializer.deserialize(protoBytes)).isEqualTo(msg);
    assertThat(protoSerializer.serialize(null)).isEmpty();
    assertThat(protoSerializer.deserialize(null)).isNull();
    assertThat(protoSerializer.deserialize(new byte[0])).isNull();
    assertThatThrownBy(() -> protoSerializer.deserialize(new byte[] {(byte) 0xFF, (byte) 0xFF}))
        .isInstanceOf(SerializationException.class);
  }

  @Test
  void sslFactoryAndIamCredentialsProviderWorkAndFailFast() throws Exception {
    MemorystoreSslOptionsFactory factory =
        new MemorystoreSslOptionsFactory(new DefaultResourceLoader());
    assertThat(factory.create(new RedisStarterProperties.Tls(true, null, true))).isNotNull();
    assertThatThrownBy(() ->
            factory.create(
                new RedisStarterProperties.Tls(true, "classpath:does-not-exist.pem", true)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("does not exist");

    RedisStarterProperties tlsProps =
        new RedisStarterProperties(
            true,
            null,
            new RedisStarterProperties.Tls(true, null, false),
            null,
            new RedisStarterProperties.Serializer(RedisStarterProperties.SerializerFormat.STRING),
            new RedisStarterProperties.Cache(Duration.ofSeconds(30), "custom:", true),
            null);
    LettuceDefaultsCustomizer customizer = new LettuceDefaultsCustomizer(tlsProps, factory);
    var builder = LettuceClientConfiguration.builder();
    customizer.customize(builder);
    assertThat(builder.build().isUseSsl()).isTrue();
    assertThat(builder.build().isVerifyPeer()).isFalse();

    GoogleCredentials creds = mock(GoogleCredentials.class);
    when(creds.getAccessToken())
        .thenReturn(
            new AccessToken("short-lived-token", new Date(System.currentTimeMillis() + 60_000)));
    GcpIamRedisCredentialsProvider provider = new GcpIamRedisCredentialsProvider(creds, "default");
    RedisCredentials resolved = provider.resolveCredentials().block();
    assertThat(resolved).isNotNull();
    assertThat(resolved.getUsername()).isEqualTo("default");
    assertThat(new String(resolved.getPassword())).isEqualTo("short-lived-token");
    verify(creds).refreshIfExpired();

    GoogleCredentials failing = mock(GoogleCredentials.class);
    when(failing.getAccessToken()).thenReturn(null);
    GcpIamRedisCredentialsProvider failingProvider =
        new GcpIamRedisCredentialsProvider(failing, "default");
    assertThatThrownBy(() -> failingProvider.resolveCredentials().block())
        .isInstanceOf(IllegalStateException.class);

    GoogleCredentials ioFail = mock(GoogleCredentials.class);
    org.mockito.Mockito.doThrow(new IOException("network")).when(ioFail).refreshIfExpired();
    assertThatThrownBy(() ->
            new GcpIamRedisCredentialsProvider(ioFail, "default").resolveCredentials().block())
        .isInstanceOf(IllegalStateException.class);
  }

  @Test
  void environmentPostProcessorAndPropertyValidation() {
    RedisDefaultsEnvironmentPostProcessor processor = new RedisDefaultsEnvironmentPostProcessor();
    assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);

    StandardEnvironment env = new StandardEnvironment();
    env.getPropertySources()
        .addFirst(new MapPropertySource("user", Map.of("spring.data.redis.timeout", "9s")));
    processor.postProcessEnvironment(env, new SpringApplication());
    assertThat(env.getProperty("spring.data.redis.timeout")).isEqualTo("9s");
    assertThat(env.getProperty("spring.data.redis.connect-timeout")).isEqualTo("2s");
    assertThat(env.getProperty("spring.data.redis.lettuce.shutdown-timeout")).isEqualTo("100ms");

    StandardEnvironment disabled = new StandardEnvironment();
    disabled
        .getPropertySources()
        .addFirst(new MapPropertySource("user", Map.of("gsswain.redis.enabled", "false")));
    processor.postProcessEnvironment(disabled, new SpringApplication());
    assertThat(
            disabled
                .getPropertySources()
                .contains(RedisDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();

    assertThatThrownBy(() ->
            new RedisStarterProperties.Timeouts(
                Duration.ZERO, Duration.ofSeconds(1), Duration.ofMillis(10)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new RedisStarterProperties.Timeouts(
                Duration.ofSeconds(1), Duration.ZERO, Duration.ofMillis(10)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() ->
            new RedisStarterProperties.Timeouts(
                Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofMillis(-1)))
        .isInstanceOf(IllegalArgumentException.class);
    assertThatThrownBy(() -> new RedisStarterProperties.Cache(Duration.ofSeconds(-1), null, false))
        .isInstanceOf(IllegalArgumentException.class);

    RedisStarterProperties allDefaults =
        new RedisStarterProperties(true, null, null, null, null, null, null);
    assertThat(allDefaults.timeouts().connect()).isEqualTo(Duration.ofSeconds(2));
    assertThat(allDefaults.auth().mode()).isEqualTo(RedisStarterProperties.AuthMode.NONE);
    assertThat(allDefaults.auth().iamUsername()).isEqualTo("default");
    assertThat(new RedisStarterProperties.Auth(null, " ").iamUsername()).isEqualTo("default");
    assertThat(new RedisStarterProperties.Serializer(null).format())
        .isEqualTo(RedisStarterProperties.SerializerFormat.JSON);
    assertThat(new RedisStarterProperties.Timeouts(null, null, null).command())
        .isEqualTo(Duration.ofSeconds(2));
    assertThat(new RedisStarterProperties.Cache(null, null, false).defaultTtl())
        .isEqualTo(Duration.ofMinutes(10));
  }

  @Test
  void coversStringSerializerCacheNullValuesDisabledObservabilityAndInvalidPem() {
    contextRunner
        .withPropertyValues(
            "gsswain.redis.serializer.format=STRING",
            "gsswain.redis.cache.key-prefix=custom:",
            "gsswain.redis.cache.cache-null-values=true",
            "gsswain.redis.observability.metrics-enabled=false",
            "gsswain.redis.observability.tracing-enabled=false")
        .withBean(RedisConnectionFactory.class, () -> mock(RedisConnectionFactory.class))
        .run(context -> {
          RedisCacheConfiguration cacheCfg = context.getBean(RedisCacheConfiguration.class);
          assertThat(cacheCfg.getAllowCacheNullValues()).isTrue();
          assertThat(cacheCfg.getKeyPrefixFor("items")).isEqualTo("custom:items::");

          ClientResourcesBuilderCustomizer obs =
              context.getBean(
                  "gsswainLettuceObservabilityCustomizer", ClientResourcesBuilderCustomizer.class);
          ClientResources.Builder resBuilder = ClientResources.builder();
          obs.customize(resBuilder);
          ClientResources resources = resBuilder.build();
          resources.shutdown().awaitUninterruptibly();
        });

    MemorystoreSslOptionsFactory emptyPemFactory =
        new MemorystoreSslOptionsFactory(
            new DefaultResourceLoader() {
              @Override
              public org.springframework.core.io.Resource getResource(String location) {
                return new org.springframework.core.io.ByteArrayResource(new byte[0]);
              }
            });
    assertThatThrownBy(() ->
            emptyPemFactory.create(new RedisStarterProperties.Tls(true, "mem:empty.pem", true)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("contains no X.509");

    MemorystoreSslOptionsFactory badPemFactory =
        new MemorystoreSslOptionsFactory(
            new DefaultResourceLoader() {
              @Override
              public org.springframework.core.io.Resource getResource(String location) {
                return new org.springframework.core.io.ByteArrayResource(
                    "not-a-valid-certificate".getBytes());
              }
            });
    assertThatThrownBy(
            () -> badPemFactory.create(new RedisStarterProperties.Tls(true, "mem:bad.pem", true)))
        .isInstanceOf(IllegalStateException.class)
        .hasMessageContaining("Failed to load");

    GoogleCredentials blankTokenCreds = mock(GoogleCredentials.class);
    when(blankTokenCreds.getAccessToken())
        .thenReturn(new AccessToken("   ", new Date(System.currentTimeMillis() + 60_000)));
    assertThatThrownBy(() ->
            new GcpIamRedisCredentialsProvider(blankTokenCreds, "default")
                .resolveCredentials()
                .block())
        .isInstanceOf(IllegalStateException.class);
  }
}
