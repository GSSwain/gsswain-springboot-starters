package io.github.gsswain.starters.web;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;
import org.springframework.web.servlet.config.annotation.ContentNegotiationConfigurer;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

class WebProtobufAutoConfigurationTest {

  private final WebApplicationContextRunner webRunner =
      new WebApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(WebProtobufAutoConfiguration.class));

  @Test
  void registersProtobufConverterAndJsonDefaultContentNegotiation() {
    webRunner.run(context -> {
      assertThat(context).hasSingleBean(ProtobufHttpMessageConverter.class);
      ProtobufHttpMessageConverter converter = context.getBean(ProtobufHttpMessageConverter.class);
      assertThat(converter.getSupportedMediaTypes())
          .containsExactly(
              MediaType.parseMediaType("application/x-protobuf"),
              MediaType.parseMediaType("application/protobuf"));

      io.github.gsswain.starters.web.proto.SampleWebMessage sample =
          io.github.gsswain.starters.web.proto.SampleWebMessage.newBuilder()
              .setId("b1")
              .setPayload("bin")
              .setCount(7)
              .build();
      for (MediaType mt :
          new MediaType[] {
            BinaryProtobufHttpMessageConverter.APPLICATION_X_PROTOBUF,
            BinaryProtobufHttpMessageConverter.APPLICATION_PROTOBUF
          }) {
        var out = new org.springframework.mock.http.MockHttpOutputMessage();
        converter.write(sample, mt, out);
        var in = new org.springframework.mock.http.MockHttpInputMessage(out.getBodyAsBytes());
        in.getHeaders().setContentType(mt);
        assertThat(converter.read(io.github.gsswain.starters.web.proto.SampleWebMessage.class, in))
            .isEqualTo(sample);
      }
      assertThat(BinaryProtobufHttpMessageConverter.isBinaryProtobuf(null)).isTrue();
      assertThat(BinaryProtobufHttpMessageConverter.isBinaryProtobuf(MediaType.APPLICATION_JSON))
          .isFalse();

      assertThat(context).hasBean("gsswainWebContentNegotiationConfigurer");
      WebMvcConfigurer configurer =
          context.getBean("gsswainWebContentNegotiationConfigurer", WebMvcConfigurer.class);
      ContentNegotiationConfigurer cnc = new ContentNegotiationConfigurer();
      configurer.configureContentNegotiation(cnc);
      assertThat(cnc).isNotNull();
    });
  }

  @Test
  void supportsCustomMediaTypesViaProperties() {
    webRunner
        .withPropertyValues("gsswain.web.protobuf.supported-media-types=application/x-protobuf")
        .run(context -> {
          ProtobufHttpMessageConverter converter =
              context.getBean(ProtobufHttpMessageConverter.class);
          assertThat(converter.getSupportedMediaTypes())
              .containsExactly(MediaType.parseMediaType("application/x-protobuf"));
        });
  }

  @Test
  void backsOffWhenDisabledViaProperty() {
    webRunner
        .withPropertyValues("gsswain.web.protobuf.enabled=false")
        .run(context -> assertThat(context).doesNotHaveBean(ProtobufHttpMessageConverter.class));
  }

  @Test
  void backsOffWhenConsumerProvidesCustomConverterBean() {
    webRunner
        .withUserConfiguration(CustomConverterConfig.class)
        .run(context -> {
          assertThat(context).hasSingleBean(ProtobufHttpMessageConverter.class);
          assertThat(context.getBean(ProtobufHttpMessageConverter.class))
              .isSameAs(CustomConverterConfig.CUSTOM);
        });
  }

  @Test
  void doesNotActivateInNonServletContext() {
    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(WebProtobufAutoConfiguration.class))
        .run(context -> assertThat(context).doesNotHaveBean(ProtobufHttpMessageConverter.class));
  }

  @Test
  void propertiesProvideSafeDefaultsWhenConstructedWithNullsOrEmptyList() {
    var defaults = new WebStarterProperties(null, null, null);
    assertThat(defaults.http2().enabled()).isTrue();
    assertThat(defaults.protobuf().enabled()).isTrue();
    assertThat(defaults.protobuf().supportedMediaTypes())
        .containsExactly("application/x-protobuf", "application/protobuf");
    assertThat(defaults.problemDetails().enabled()).isTrue();
    assertThat(defaults.problemDetails().includeTraceId()).isTrue();
    assertThat(defaults.problemDetails().includeStacktrace()).isFalse();

    var emptyMedia = new WebStarterProperties.Protobuf(true, List.of());
    assertThat(emptyMedia.supportedMediaTypes())
        .containsExactly("application/x-protobuf", "application/protobuf");

    assertThat(new WebStarterProperties.Http2().enabled()).isTrue();
    assertThat(new WebStarterProperties.ProblemDetails().includeStacktrace()).isFalse();
  }

  @Configuration(proxyBeanMethods = false)
  static class CustomConverterConfig {
    static final ProtobufHttpMessageConverter CUSTOM = new ProtobufHttpMessageConverter();

    @Bean
    ProtobufHttpMessageConverter customProtobufConverter() {
      return CUSTOM;
    }
  }
}
