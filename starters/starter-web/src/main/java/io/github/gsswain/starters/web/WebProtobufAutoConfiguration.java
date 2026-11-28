package io.github.gsswain.starters.web;

import com.google.protobuf.Message;
import java.util.List;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * Auto-configures binary Protocol Buffers support ({@code application/x-protobuf} and {@code
 * application/protobuf}) for Spring MVC while keeping Jackson 3 JSON as the default content type
 * when no {@code Accept} header is provided.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = Type.SERVLET)
@ConditionalOnClass({Message.class, ProtobufHttpMessageConverter.class})
@EnableConfigurationProperties(WebStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.web.protobuf",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebProtobufAutoConfiguration {

  /**
   * Registers the binary {@link ProtobufHttpMessageConverter} with configured media types.
   *
   * @param properties web starter configuration properties
   * @return configured Protobuf HTTP message converter
   */
  @Bean
  @ConditionalOnMissingBean
  public ProtobufHttpMessageConverter protobufHttpMessageConverter(
      WebStarterProperties properties) {
    List<MediaType> mediaTypes =
        properties.protobuf().supportedMediaTypes().stream()
            .map(MediaType::parseMediaType)
            .toList();
    return new BinaryProtobufHttpMessageConverter(mediaTypes);
  }

  /**
   * Ensures {@code application/json} remains the default response media type when clients omit the
   * {@code Accept} header.
   *
   * @return content negotiation customizer
   */
  @Bean
  @ConditionalOnMissingBean(name = "gsswainWebContentNegotiationConfigurer")
  public WebMvcConfigurer gsswainWebContentNegotiationConfigurer() {
    return new WebMvcConfigurer() {
      @Override
      public void configureContentNegotiation(ContentNegotiationConfigurer configurer) {
        configurer.defaultContentType(MediaType.APPLICATION_JSON);
      }
    };
  }
}
