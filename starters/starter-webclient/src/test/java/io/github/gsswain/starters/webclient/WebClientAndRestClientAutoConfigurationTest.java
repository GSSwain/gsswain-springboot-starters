package io.github.gsswain.starters.webclient;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import io.micrometer.observation.ObservationRegistry;
import java.time.Duration;
import java.util.Map;
import java.util.function.Consumer;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.restclient.RestClientCustomizer;
import org.springframework.boot.restclient.autoconfigure.RestClientAutoConfiguration;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.webclient.WebClientCustomizer;
import org.springframework.boot.webclient.autoconfigure.WebClientAutoConfiguration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.http.codec.ClientCodecConfigurer;
import org.springframework.http.codec.support.DefaultClientCodecConfigurer;
import org.springframework.http.converter.HttpMessageConverters;
import org.springframework.http.converter.protobuf.ProtobufHttpMessageConverter;
import org.springframework.util.unit.DataSize;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.HttpProtocol;

class WebClientAndRestClientAutoConfigurationTest {

  private final ApplicationContextRunner runner =
      new ApplicationContextRunner()
          .withConfiguration(
              AutoConfigurations.of(
                  WebClientAutoConfiguration.class,
                  RestClientAutoConfiguration.class,
                  ReactiveWebClientAutoConfiguration.class,
                  BlockingRestClientAutoConfiguration.class,
                  GsswainClientFactoryAutoConfiguration.class))
          .withBean(ObservationRegistry.class, ObservationRegistry::create);

  @Test
  void autoConfiguresBothWebClientAndRestClientAndFactoryInNonWebContext() {
    runner.run(context -> {
      assertThat(context).hasSingleBean(ReactorClientHttpConnector.class);
      assertThat(context).hasSingleBean(JdkClientHttpRequestFactory.class);
      assertThat(context).hasBean("gsswainWebClientCustomizer");
      assertThat(context).hasBean("gsswainRestClientCustomizer");
      assertThat(context).hasSingleBean(GsswainHttpClientFactory.class);

      GsswainHttpClientFactory factory = context.getBean(GsswainHttpClientFactory.class);
      assertThat(factory.webClient("default")).isNotNull();
      assertThat(factory.restClient("default")).isNotNull();
    });
  }

  @Test
  @SuppressWarnings("unchecked")
  void customizersWireConnectorCodecsConvertersAndObservationAndRespectOptOuts() throws Exception {
    var enabledProps = new WebClientStarterProperties(null, null, null, null, null, null);
    var registry = ObservationRegistry.create();
    var regBf = new StaticListableBeanFactory();
    regBf.addBean("observationRegistry", registry);
    ObjectProvider<ObservationRegistry> regProvider =
        regBf.getBeanProvider(ObservationRegistry.class);

    // Reactive WebClient customizer enabled
    var reactiveConfig = new ReactiveWebClientAutoConfiguration();
    var connector = reactiveConfig.gsswainReactorClientHttpConnector(enabledProps);
    WebClientCustomizer webCustomizer =
        reactiveConfig.gsswainWebClientCustomizer(enabledProps, connector, regProvider);
    WebClient.Builder webBuilder = mock(WebClient.Builder.class);
    webCustomizer.customize(webBuilder);
    verify(webBuilder).clientConnector(connector);
    verify(webBuilder).observationRegistry(registry);

    ArgumentCaptor<Consumer<ClientCodecConfigurer>> codecCaptor =
        ArgumentCaptor.forClass(Consumer.class);
    verify(webBuilder).codecs(codecCaptor.capture());
    var codecConfigurer = new DefaultClientCodecConfigurer();
    codecCaptor.getValue().accept(codecConfigurer);
    assertThat(codecConfigurer.getReaders())
        .anyMatch(r ->
            r.canRead(
                org.springframework.core.ResolvableType.forClass(
                    io.github.gsswain.starters.webclient.proto.SampleClientMessage.class),
                org.springframework.http.MediaType.parseMediaType("application/x-protobuf")));

    // Blocking RestClient customizer enabled
    var blockingConfig = new BlockingRestClientAutoConfiguration();
    var reqFactory = blockingConfig.gsswainJdkClientHttpRequestFactory(enabledProps);
    RestClientCustomizer restCustomizer =
        blockingConfig.gsswainRestClientCustomizer(enabledProps, reqFactory, regProvider);
    RestClient.Builder restBuilder = mock(RestClient.Builder.class);
    restCustomizer.customize(restBuilder);
    verify(restBuilder).requestFactory(reqFactory);
    verify(restBuilder).observationRegistry(registry);

    ArgumentCaptor<Consumer<HttpMessageConverters.ClientBuilder>> convCaptor =
        ArgumentCaptor.forClass(Consumer.class);
    verify(restBuilder).configureMessageConverters(convCaptor.capture());
    var clientConvBuilder = mock(HttpMessageConverters.ClientBuilder.class);
    convCaptor.getValue().accept(clientConvBuilder);
    verify(clientConvBuilder).addCustomConverter(any(ProtobufHttpMessageConverter.class));

    // Verify binary protobuf client converter read/write/content-length for both media types
    var binaryConverter = new ClientBinaryProtobufHttpMessageConverter();
    var sampleMsg =
        io.github.gsswain.starters.webclient.proto.SampleClientMessage.newBuilder()
            .setId("m1")
            .setData("payload")
            .build();
    for (var mt :
        new org.springframework.http.MediaType[] {
          ClientBinaryProtobufHttpMessageConverter.APPLICATION_X_PROTOBUF,
          ClientBinaryProtobufHttpMessageConverter.APPLICATION_PROTOBUF
        }) {
      assertThat(binaryConverter.getContentLength(sampleMsg, mt))
          .isEqualTo((long) sampleMsg.getSerializedSize());
      var out = new org.springframework.mock.http.MockHttpOutputMessage();
      binaryConverter.write(sampleMsg, mt, out);
      var in = new org.springframework.mock.http.MockHttpInputMessage(out.getBodyAsBytes());
      in.getHeaders().setContentType(mt);
      assertThat(
              binaryConverter.read(
                  io.github.gsswain.starters.webclient.proto.SampleClientMessage.class, in))
          .isEqualTo(sampleMsg);
    }
    assertThat(
            binaryConverter.getContentLength(
                sampleMsg, org.springframework.http.MediaType.APPLICATION_JSON))
        .isNull();
    assertThat(ClientBinaryProtobufHttpMessageConverter.isBinaryProtobuf(null)).isTrue();

    // Disabled protobuf and observability opt-out
    var disabledProps =
        new WebClientStarterProperties(
            new WebClientStarterProperties.Http2(false, false),
            null,
            null,
            new WebClientStarterProperties.Protobuf(false, DataSize.ofMegabytes(1)),
            new WebClientStarterProperties.Observability(false),
            null);

    WebClient.Builder disabledWebBuilder = mock(WebClient.Builder.class);
    reactiveConfig
        .gsswainWebClientCustomizer(disabledProps, connector, regProvider)
        .customize(disabledWebBuilder);
    verify(disabledWebBuilder, never()).observationRegistry(any());
    ArgumentCaptor<Consumer<ClientCodecConfigurer>> disabledCodecCaptor =
        ArgumentCaptor.forClass(Consumer.class);
    verify(disabledWebBuilder).codecs(disabledCodecCaptor.capture());
    var disabledCodecs = new DefaultClientCodecConfigurer();
    disabledCodecCaptor.getValue().accept(disabledCodecs);
    assertThat(disabledCodecs.customCodecs()).isNotNull();

    RestClient.Builder disabledRestBuilder = mock(RestClient.Builder.class);
    blockingConfig
        .gsswainRestClientCustomizer(disabledProps, reqFactory, regProvider)
        .customize(disabledRestBuilder);
    verify(disabledRestBuilder, never()).configureMessageConverters(any());
    verify(disabledRestBuilder, never()).observationRegistry(any());
  }

  @Test
  void namedClientFactoryAppliesBaseUrlTimeoutsAndHttp2OverridesWithoutMutatingBaseBuilder() {
    var overrides =
        Map.of(
            "full",
            new WebClientStarterProperties.ClientOverride(
                "http://localhost:8089",
                new WebClientStarterProperties.Timeouts(
                    Duration.ofSeconds(2),
                    Duration.ofSeconds(4),
                    Duration.ofSeconds(4),
                    Duration.ofSeconds(5)),
                new WebClientStarterProperties.Http2(true, true)),
            "urlOnly",
            new WebClientStarterProperties.ClientOverride("http://localhost:8090", null, null),
            "blankUrl",
            new WebClientStarterProperties.ClientOverride("   ", null, null));

    var props = new WebClientStarterProperties(null, null, null, null, null, overrides);

    WebClient.Builder baseWeb = mock(WebClient.Builder.class);
    WebClient.Builder clonedWebFull = mock(WebClient.Builder.class);
    WebClient.Builder clonedWebUrlOnly = mock(WebClient.Builder.class);
    WebClient.Builder clonedWebBlank = mock(WebClient.Builder.class);
    WebClient builtWeb = mock(WebClient.class);
    when(baseWeb.clone()).thenReturn(clonedWebFull, clonedWebUrlOnly, clonedWebBlank);
    when(clonedWebFull.build()).thenReturn(builtWeb);
    when(clonedWebUrlOnly.build()).thenReturn(builtWeb);
    when(clonedWebBlank.build()).thenReturn(builtWeb);

    RestClient.Builder baseRest = mock(RestClient.Builder.class);
    RestClient.Builder clonedRestFull = mock(RestClient.Builder.class);
    RestClient.Builder clonedRestUrlOnly = mock(RestClient.Builder.class);
    RestClient.Builder clonedRestBlank = mock(RestClient.Builder.class);
    RestClient builtRest = mock(RestClient.class);
    when(baseRest.clone()).thenReturn(clonedRestFull, clonedRestUrlOnly, clonedRestBlank);
    when(clonedRestFull.build()).thenReturn(builtRest);
    when(clonedRestUrlOnly.build()).thenReturn(builtRest);
    when(clonedRestBlank.build()).thenReturn(builtRest);

    var bf = new StaticListableBeanFactory();
    bf.addBean("wb", baseWeb);
    bf.addBean("rb", baseRest);
    var factory =
        new DefaultGsswainHttpClientFactory(
            props,
            bf.getBeanProvider(WebClient.Builder.class),
            bf.getBeanProvider(RestClient.Builder.class));

    assertThat(factory.webClient("full")).isSameAs(builtWeb);
    verify(clonedWebFull).baseUrl("http://localhost:8089");
    verify(clonedWebFull).clientConnector(any(ReactorClientHttpConnector.class));

    assertThat(factory.webClient("urlOnly")).isSameAs(builtWeb);
    verify(clonedWebUrlOnly).baseUrl("http://localhost:8090");
    verify(clonedWebUrlOnly, never()).clientConnector(any());

    assertThat(factory.webClient("blankUrl")).isSameAs(builtWeb);
    verify(clonedWebBlank, never()).baseUrl(any());

    assertThat(factory.restClient("full")).isSameAs(builtRest);
    verify(clonedRestFull).baseUrl("http://localhost:8089");
    verify(clonedRestFull).requestFactory(any(JdkClientHttpRequestFactory.class));

    assertThat(factory.restClient("urlOnly")).isSameAs(builtRest);
    verify(clonedRestUrlOnly).baseUrl("http://localhost:8090");
    verify(clonedRestUrlOnly, never()).requestFactory(any());

    assertThat(factory.restClient("blankUrl")).isSameAs(builtRest);
    verify(clonedRestBlank, never()).baseUrl(any(String.class));
  }

  @Test
  void resolvesHttpProtocolsAndValidatesPropertiesCorrectly() {
    assertThat(
            ReactiveWebClientAutoConfiguration.resolveProtocols(
                new WebClientStarterProperties.Http2(true, false)))
        .containsExactly(HttpProtocol.H2, HttpProtocol.H2C, HttpProtocol.HTTP11);
    assertThat(
            ReactiveWebClientAutoConfiguration.resolveProtocols(
                new WebClientStarterProperties.Http2(true, true)))
        .containsExactly(HttpProtocol.H2C);
    assertThat(
            ReactiveWebClientAutoConfiguration.resolveProtocols(
                new WebClientStarterProperties.Http2(false, false)))
        .containsExactly(HttpProtocol.HTTP11);

    var defaults = new WebClientStarterProperties(null, null, null, null, null, null);
    assertThat(defaults.http2().enabled()).isTrue();
    assertThat(defaults.http2().h2cPriorKnowledge()).isFalse();
    assertThat(defaults.timeouts().connect()).isEqualTo(Duration.ofSeconds(3));
    assertThat(defaults.timeouts().read()).isEqualTo(Duration.ofSeconds(10));
    assertThat(defaults.timeouts().write()).isEqualTo(Duration.ofSeconds(10));
    assertThat(defaults.timeouts().response()).isEqualTo(Duration.ofSeconds(15));
    assertThat(defaults.pool().maxConnections()).isEqualTo(500);
    assertThat(defaults.pool().maxIdleTime()).isEqualTo(Duration.ofSeconds(20));
    assertThat(defaults.pool().maxLifeTime()).isEqualTo(Duration.ofMinutes(5));
    assertThat(defaults.pool().pendingAcquireTimeout()).isEqualTo(Duration.ofSeconds(5));
    assertThat(defaults.protobuf().maxInMemorySize()).isEqualTo(DataSize.ofMegabytes(2));
    assertThat(defaults.observability().enabled()).isTrue();
    assertThat(defaults.clients()).isEmpty();

    var poolFallbacks =
        new WebClientStarterProperties.Pool(
            0, Duration.ZERO, Duration.ofSeconds(-1), Duration.ZERO);
    assertThat(poolFallbacks.maxConnections()).isEqualTo(500);
    assertThat(poolFallbacks.maxIdleTime()).isEqualTo(Duration.ofSeconds(20));
    assertThat(poolFallbacks.maxLifeTime()).isEqualTo(Duration.ofMinutes(5));
    assertThat(poolFallbacks.pendingAcquireTimeout()).isEqualTo(Duration.ofSeconds(5));

    var validPool =
        new WebClientStarterProperties.Pool(
            42, Duration.ofSeconds(11), Duration.ofMinutes(2), Duration.ofSeconds(3));
    assertThat(validPool.maxConnections()).isEqualTo(42);
    assertThat(validPool.maxIdleTime()).isEqualTo(Duration.ofSeconds(11));
    assertThat(validPool.maxLifeTime()).isEqualTo(Duration.ofMinutes(2));
    assertThat(validPool.pendingAcquireTimeout()).isEqualTo(Duration.ofSeconds(3));

    var protoFallback = new WebClientStarterProperties.Protobuf(true, DataSize.ofBytes(0));
    assertThat(protoFallback.maxInMemorySize()).isEqualTo(DataSize.ofMegabytes(2));

    assertThatThrownBy(() ->
            new WebClientStarterProperties.Timeouts(
                Duration.ZERO, Duration.ofSeconds(1), Duration.ofSeconds(1), Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("connect");

    assertThatThrownBy(() ->
            new WebClientStarterProperties.Timeouts(
                Duration.ofSeconds(1),
                Duration.ofSeconds(-1),
                Duration.ofSeconds(1),
                Duration.ofSeconds(1)))
        .isInstanceOf(IllegalArgumentException.class)
        .hasMessageContaining("read");
  }
}
