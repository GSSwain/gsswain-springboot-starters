package io.github.gsswain.starters.webflux;

import com.google.protobuf.Message;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.http.codec.CodecCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.codec.protobuf.ProtobufDecoder;
import org.springframework.http.codec.protobuf.ProtobufEncoder;

/** Auto-configures reactive Protocol Buffers codecs with event-loop offloading for WebFlux. */
@AutoConfiguration(
    beforeName = "org.springframework.boot.webflux.autoconfigure.WebFluxAutoConfiguration")
@ConditionalOnWebApplication(type = Type.REACTIVE)
@ConditionalOnClass({Message.class, ProtobufEncoder.class, ProtobufDecoder.class})
@EnableConfigurationProperties(WebFluxStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.webflux.protobuf",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebFluxProtobufAutoConfiguration {

  /**
   * Registers the {@link OffloadingProtobufDecoder} and {@link OffloadingProtobufEncoder} on
   * WebFlux server codecs.
   *
   * @param properties WebFlux starter properties
   * @return reactive codec customizer
   */
  @Bean
  @ConditionalOnMissingBean(name = "gsswainProtobufCodecCustomizer")
  public CodecCustomizer gsswainProtobufCodecCustomizer(WebFluxStarterProperties properties) {
    int maxBytes = Math.toIntExact(properties.protobuf().maxInMemorySize().toBytes());
    int offloadBytes = Math.toIntExact(properties.protobuf().offloadThreshold().toBytes());

    var decoder = new OffloadingProtobufDecoder(maxBytes, offloadBytes);
    var encoder = new OffloadingProtobufEncoder(offloadBytes);

    return configurer -> {
      configurer.customCodecs().register(decoder);
      configurer.customCodecs().register(encoder);
    };
  }
}
