package io.github.gsswain.starters.webclient;

import com.google.protobuf.Message;
import io.micrometer.observation.ObservationRegistry;
import java.net.http.HttpClient;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * Auto-configures blocking {@link RestClient} with JDK 25 {@link HttpClient} HTTP/2, bounded
 * connect/read timeouts, Protobuf message conversion, and Micrometer/OpenTelemetry W3C tracing.
 */
@AutoConfiguration(
    beforeName = "org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration")
@ConditionalOnClass(RestClient.class)
@EnableConfigurationProperties(WebClientStarterProperties.class)
public class BlockingRestClientAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean(name = "gsswainJdkClientHttpRequestFactory")
  public JdkClientHttpRequestFactory gsswainJdkClientHttpRequestFactory(
      WebClientStarterProperties properties) {
    return buildJdkRequestFactory(properties.http2(), properties.timeouts());
  }

  @Bean
  @ConditionalOnMissingBean(name = "gsswainRestClientCustomizer")
  public RestClientCustomizer gsswainRestClientCustomizer(
      WebClientStarterProperties properties,
      JdkClientHttpRequestFactory requestFactory,
      ObjectProvider<ObservationRegistry> observationRegistryProvider) {
    return builder -> {
      builder.requestFactory(requestFactory);
      if (properties.protobuf().enabled() && isProtobufPresent()) {
        var converter = new ClientBinaryProtobufHttpMessageConverter();
        builder.configureMessageConverters(configurer -> configurer.addCustomConverter(converter));
      }
      if (properties.observability().enabled()) {
        observationRegistryProvider.ifAvailable(builder::observationRegistry);
      }
    };
  }

  static JdkClientHttpRequestFactory buildJdkRequestFactory(
      WebClientStarterProperties.Http2 http2, WebClientStarterProperties.Timeouts timeouts) {
    HttpClient.Version version =
        http2.enabled() ? HttpClient.Version.HTTP_2 : HttpClient.Version.HTTP_1_1;
    HttpClient jdkClient =
        HttpClient.newBuilder().connectTimeout(timeouts.connect()).version(version).build();
    var factory = new JdkClientHttpRequestFactory(jdkClient);
    factory.setReadTimeout(timeouts.read());
    return factory;
  }

  private static boolean isProtobufPresent() {
    try {
      Class.forName(
          Message.class.getName(),
          false,
          BlockingRestClientAutoConfiguration.class.getClassLoader());
      return true;
    } catch (ClassNotFoundException ex) {
      return false;
    }
  }
}
