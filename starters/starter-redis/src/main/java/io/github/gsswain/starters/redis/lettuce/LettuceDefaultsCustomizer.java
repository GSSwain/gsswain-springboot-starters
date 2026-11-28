package io.github.gsswain.starters.redis.lettuce;

import io.github.gsswain.starters.redis.RedisStarterProperties;
import io.lettuce.core.ClientOptions;
import io.lettuce.core.SocketOptions;
import io.lettuce.core.TimeoutOptions;
import java.util.Objects;
import org.springframework.boot.data.redis.autoconfigure.LettuceClientConfigurationBuilderCustomizer;
import org.springframework.data.redis.connection.lettuce.LettuceClientConfiguration;

/**
 * Applies hardened Lettuce socket/command/shutdown timeouts and optional Memorystore TLS options to
 * Spring Boot's default {@link LettuceClientConfiguration.LettuceClientConfigurationBuilder}.
 */
public final class LettuceDefaultsCustomizer
    implements LettuceClientConfigurationBuilderCustomizer {

  private final RedisStarterProperties properties;
  private final MemorystoreSslOptionsFactory sslOptionsFactory;

  /**
   * Creates a customizer using starter properties and SSL factory.
   *
   * @param properties redis starter properties
   * @param sslOptionsFactory Memorystore TLS factory
   */
  public LettuceDefaultsCustomizer(
      RedisStarterProperties properties, MemorystoreSslOptionsFactory sslOptionsFactory) {
    this.properties = Objects.requireNonNull(properties, "properties must not be null");
    this.sslOptionsFactory =
        Objects.requireNonNull(sslOptionsFactory, "sslOptionsFactory must not be null");
  }

  @Override
  public void customize(LettuceClientConfiguration.LettuceClientConfigurationBuilder builder) {
    var timeouts = properties.timeouts();
    builder.commandTimeout(timeouts.command());
    builder.shutdownTimeout(timeouts.shutdown());

    ClientOptions.Builder optionsBuilder =
        ClientOptions.builder()
            .socketOptions(
                SocketOptions.builder().connectTimeout(timeouts.connect()).keepAlive(true).build())
            .timeoutOptions(TimeoutOptions.enabled());

    if (properties.tls().enabled()) {
      optionsBuilder.sslOptions(sslOptionsFactory.create(properties.tls()));
      var sslBuilder = builder.useSsl();
      if (!properties.tls().verifyPeer()) {
        sslBuilder.disablePeerVerification();
      }
    }

    builder.clientOptions(optionsBuilder.build());
  }
}
