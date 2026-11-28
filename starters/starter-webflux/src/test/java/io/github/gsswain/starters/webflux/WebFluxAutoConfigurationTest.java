package io.github.gsswain.starters.webflux;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.http.codec.CodecCustomizer;
import org.springframework.boot.reactor.netty.NettyReactiveWebServerFactory;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.ReactiveWebApplicationContextRunner;
import org.springframework.boot.web.server.WebServerFactoryCustomizer;
import org.springframework.core.Ordered;
import org.springframework.core.env.MapPropertySource;
import org.springframework.http.MediaType;
import org.springframework.http.codec.support.DefaultServerCodecConfigurer;
import org.springframework.mock.env.MockEnvironment;
import org.springframework.util.unit.DataSize;

class WebFluxAutoConfigurationTest {

  private final ReactiveWebApplicationContextRunner reactiveRunner =
      new ReactiveWebApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  WebFluxNettyHttp2AutoConfiguration.class,
                  WebFluxProtobufAutoConfiguration.class,
                  WebFluxContextPropagationAutoConfiguration.class,
                  WebFluxProblemDetailAutoConfiguration.class));

  @Test
  void registersAllReactiveBeansByDefault() {
    reactiveRunner.run(context -> {
      assertThat(context).hasBean("gsswainNettyHttp2WebServerFactoryCustomizer");
      assertThat(context).hasBean("gsswainProtobufCodecCustomizer");
      assertThat(context).hasBean("gsswainReactorContextPropagationInitializer");
      assertThat(context).hasSingleBean(GlobalReactiveExceptionHandler.class);
      assertThat(context).hasSingleBean(FunctionalErrorWebExceptionHandler.class);

      CodecCustomizer customizer =
          context.getBean("gsswainProtobufCodecCustomizer", CodecCustomizer.class);
      var serverCodecs = new DefaultServerCodecConfigurer();
      customizer.customize(serverCodecs);
      assertThat(serverCodecs.getReaders())
          .anyMatch(r ->
              r.canRead(
                  org.springframework.core.ResolvableType.forClass(
                      io.github.gsswain.starters.webflux.proto.SampleReactiveMessage.class),
                  MediaType.parseMediaType("application/x-protobuf")));

      @SuppressWarnings("unchecked")
      WebServerFactoryCustomizer<NettyReactiveWebServerFactory> nettyCustomizer =
          (WebServerFactoryCustomizer<NettyReactiveWebServerFactory>)
              context.getBean("gsswainNettyHttp2WebServerFactoryCustomizer");
      NettyReactiveWebServerFactory factory = new NettyReactiveWebServerFactory();
      nettyCustomizer.customize(factory);
      assertThat(factory.getServerCustomizers()).isNotEmpty();
    });
  }

  @Test
  void respectsPropertyOptOutsAndNonReactiveContext() {
    reactiveRunner
        .withPropertyValues(
            "gsswain.webflux.http2.enabled=false",
            "gsswain.webflux.protobuf.enabled=false",
            "gsswain.webflux.context-propagation.enabled=false",
            "gsswain.webflux.problem-details.enabled=false")
        .run(context -> {
          assertThat(context).doesNotHaveBean("gsswainNettyHttp2WebServerFactoryCustomizer");
          assertThat(context).doesNotHaveBean("gsswainProtobufCodecCustomizer");
          assertThat(context).doesNotHaveBean("gsswainReactorContextPropagationInitializer");
          assertThat(context).doesNotHaveBean(GlobalReactiveExceptionHandler.class);
          assertThat(context).doesNotHaveBean(FunctionalErrorWebExceptionHandler.class);
        });

    new ApplicationContextRunner()
        .withConfiguration(
            AutoConfigurations.of(
                WebFluxNettyHttp2AutoConfiguration.class,
                WebFluxProtobufAutoConfiguration.class,
                WebFluxContextPropagationAutoConfiguration.class,
                WebFluxProblemDetailAutoConfiguration.class))
        .run(context -> {
          assertThat(context).doesNotHaveBean("gsswainProtobufCodecCustomizer");
          assertThat(context).doesNotHaveBean(GlobalReactiveExceptionHandler.class);
        });
  }

  @Test
  void environmentPostProcessorAppliesDefaultsAndRespectsOverrides() {
    var processor = new WebFluxDefaultsEnvironmentPostProcessor();
    assertThat(processor.getOrder()).isEqualTo(Ordered.LOWEST_PRECEDENCE);

    MockEnvironment env = new MockEnvironment();
    processor.postProcessEnvironment(env, new SpringApplication());
    assertThat(env.getProperty("server.http2.enabled")).isEqualTo("true");
    assertThat(env.getProperty("spring.webflux.problemdetails.enabled")).isEqualTo("true");
    assertThat(env.getProperty("spring.reactor.context-propagation")).isEqualTo("auto");

    MockEnvironment overrideEnv = new MockEnvironment();
    overrideEnv
        .getPropertySources()
        .addFirst(
            new MapPropertySource(
                "consumer",
                Map.of(
                    "server.http2.enabled", "false",
                    "spring.reactor.context-propagation", "limited")));
    processor.postProcessEnvironment(overrideEnv, new SpringApplication());
    assertThat(overrideEnv.getProperty("server.http2.enabled")).isEqualTo("false");
    assertThat(overrideEnv.getProperty("spring.reactor.context-propagation")).isEqualTo("limited");

    MockEnvironment disabledEnv = new MockEnvironment();
    disabledEnv.setProperty("gsswain.webflux.http2.enabled", "false");
    disabledEnv.setProperty("gsswain.webflux.problem-details.enabled", "false");
    disabledEnv.setProperty("gsswain.webflux.context-propagation.enabled", "false");
    processor.postProcessEnvironment(disabledEnv, new SpringApplication());
    assertThat(
            disabledEnv
                .getPropertySources()
                .contains(WebFluxDefaultsEnvironmentPostProcessor.PROPERTY_SOURCE_NAME))
        .isFalse();
  }

  @Test
  void propertiesAndBinarySafeMediaTypesHandleAllBranches() {
    var defaults = new WebFluxStarterProperties(null, null, null, null, null);
    assertThat(defaults.http2().maxConcurrentStreams()).isEqualTo(256L);
    assertThat(defaults.protobuf().maxInMemorySize()).isEqualTo(DataSize.ofMegabytes(2));
    assertThat(defaults.protobuf().offloadThreshold()).isEqualTo(DataSize.ofKilobytes(64));
    assertThat(defaults.logging().skipBinaryPayloads()).isTrue();

    var invalid =
        new WebFluxStarterProperties(
            new WebFluxStarterProperties.Http2(true, -1),
            new WebFluxStarterProperties.Protobuf(true, DataSize.ofBytes(0), DataSize.ofBytes(-5)),
            null,
            null,
            new WebFluxStarterProperties.Logging(false));
    assertThat(invalid.http2().maxConcurrentStreams()).isEqualTo(256L);
    assertThat(invalid.protobuf().maxInMemorySize()).isEqualTo(DataSize.ofMegabytes(2));
    assertThat(invalid.protobuf().offloadThreshold()).isEqualTo(DataSize.ofKilobytes(64));

    assertThat(BinarySafeMediaTypes.isBinary(null)).isFalse();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.parseMediaType("application/x-protobuf")))
        .isTrue();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.parseMediaType("application/protobuf")))
        .isTrue();
    assertThat(
            BinarySafeMediaTypes.isBinary(
                MediaType.parseMediaType("application/vnd.acme+protobuf")))
        .isTrue();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.APPLICATION_OCTET_STREAM)).isTrue();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.IMAGE_PNG)).isTrue();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.parseMediaType("audio/mpeg"))).isTrue();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.parseMediaType("video/mp4"))).isTrue();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.APPLICATION_JSON)).isFalse();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.APPLICATION_PROBLEM_JSON)).isFalse();
    assertThat(BinarySafeMediaTypes.isBinary(MediaType.TEXT_PLAIN)).isFalse();

    assertThat(
            BinarySafeMediaTypes.shouldSkipBodyLogging(
                MediaType.parseMediaType("application/x-protobuf"), defaults))
        .isTrue();
    assertThat(
            BinarySafeMediaTypes.shouldSkipBodyLogging(
                MediaType.parseMediaType("application/x-protobuf"), invalid))
        .isFalse();
    assertThat(BinarySafeMediaTypes.shouldSkipBodyLogging(MediaType.APPLICATION_JSON, defaults))
        .isFalse();
    assertThat(BinarySafeMediaTypes.shouldSkipBodyLogging(MediaType.APPLICATION_OCTET_STREAM, null))
        .isFalse();
  }
}
