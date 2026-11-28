package io.github.gsswain.starters.webclient;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.binaryEqualTo;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.github.tomakehurst.wiremock.matching.RequestPatternBuilder;
import com.github.tomakehurst.wiremock.verification.LoggedRequest;
import io.github.gsswain.starters.core.test.tracing.TracingTestSupport;
import io.github.gsswain.starters.webclient.proto.SampleClientMessage;
import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.wait.strategy.Wait;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

@Testcontainers
@SpringBootTest(
    classes = WebClientWireMockIntegrationTest.TestClientApp.class,
    webEnvironment = SpringBootTest.WebEnvironment.NONE)
class WebClientWireMockIntegrationTest {

  private static final MediaType X_PROTOBUF = MediaType.parseMediaType("application/x-protobuf");

  @Container
  static final GenericContainer<?> WIREMOCK =
      new GenericContainer<>("wiremock/wiremock:3.13.2")
          .withExposedPorts(8080)
          .waitingFor(Wait.forHttp("/__admin/mappings").forStatusCode(200));

  private static WireMock wireMock;

  @Autowired GsswainHttpClientFactory clientFactory;
  @Autowired Tracer tracer;

  @DynamicPropertySource
  static void registerProperties(DynamicPropertyRegistry registry) {
    String baseUrl = "http://" + WIREMOCK.getHost() + ":" + WIREMOCK.getMappedPort(8080);
    registry.add("gsswain.webclient.clients.downstream.base-url", () -> baseUrl);
    registry.add("gsswain.webclient.clients.fast.base-url", () -> baseUrl);
    registry.add("gsswain.webclient.clients.fast.timeouts.connect", () -> "1s");
    registry.add("gsswain.webclient.clients.fast.timeouts.read", () -> "300ms");
    registry.add("gsswain.webclient.clients.fast.timeouts.write", () -> "300ms");
    registry.add("gsswain.webclient.clients.fast.timeouts.response", () -> "300ms");
  }

  @BeforeAll
  static void initWireMock() {
    wireMock = new WireMock(WIREMOCK.getHost(), WIREMOCK.getMappedPort(8080));
  }

  @BeforeEach
  void resetStubs() {
    wireMock.resetMappings();
    wireMock.resetRequests();
  }

  @Test
  void bothWebClientAndRestClientExchangeProtobufJsonAndPropagateW3cTraceparent() {
    SampleClientMessage requestMsg =
        SampleClientMessage.newBuilder().setId("c-1").setData("hello-proto").build();
    SampleClientMessage responseMsg =
        SampleClientMessage.newBuilder().setId("c-1").setData("ack-proto").build();

    wireMock.register(
        post(urlEqualTo("/proto/echo"))
            .withRequestBody(binaryEqualTo(requestMsg.toByteArray()))
            .willReturn(
                aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/x-protobuf")
                    .withBody(responseMsg.toByteArray())));

    wireMock.register(
        get(urlEqualTo("/json/ping"))
            .willReturn(
                aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", "application/json")
                    .withBody("{\"ok\":true}")));

    WebClient webClient = clientFactory.webClient("downstream");
    RestClient restClient = clientFactory.restClient("downstream");

    Span parentSpan = tracer.nextSpan().name("client-it-parent").start();
    String expectedTraceId = parentSpan.context().traceId();
    try (Tracer.SpanInScope ignored = tracer.withSpan(parentSpan)) {
      SampleClientMessage webProto =
          webClient
              .post()
              .uri("/proto/echo")
              .contentType(X_PROTOBUF)
              .accept(X_PROTOBUF)
              .bodyValue(requestMsg)
              .retrieve()
              .bodyToMono(SampleClientMessage.class)
              .block(Duration.ofSeconds(5));
      assertThat(webProto).isEqualTo(responseMsg);

      SampleClientMessage restProto =
          restClient
              .post()
              .uri("/proto/echo")
              .contentType(X_PROTOBUF)
              .accept(X_PROTOBUF)
              .body(requestMsg)
              .retrieve()
              .body(SampleClientMessage.class);
      assertThat(restProto).isEqualTo(responseMsg);

      Map<String, Object> json =
          restClient
              .get()
              .uri("/json/ping")
              .retrieve()
              .body(
                  new org.springframework.core.ParameterizedTypeReference<
                      Map<String, Object>>() {});
      assertThat(json).containsEntry("ok", true);
    } finally {
      parentSpan.end();
    }

    List<LoggedRequest> requests =
        wireMock.find(RequestPatternBuilder.newRequestPattern().withUrl("/proto/echo"));
    assertThat(requests).hasSize(2);
    for (LoggedRequest req : requests) {
      String traceparent = req.getHeader("traceparent");
      assertThat(TracingTestSupport.isValidTraceparent(traceparent))
          .as("Outbound request must carry valid W3C traceparent: %s", traceparent)
          .isTrue();
      assertThat(TracingTestSupport.extractTraceId(traceparent)).isEqualTo(expectedTraceId);
    }
  }

  @Test
  void enforcesConfiguredReadAndResponseTimeoutsOnSlowDownstream() {
    wireMock.register(
        get(urlEqualTo("/slow"))
            .willReturn(aResponse().withStatus(200).withFixedDelay(1500).withBody("too-late")));

    WebClient fastWeb = clientFactory.webClient("fast");
    assertThatThrownBy(() -> fastWeb.get().uri("/slow").retrieve().bodyToMono(String.class).block())
        .isInstanceOf(RuntimeException.class);

    RestClient fastRest = clientFactory.restClient("fast");
    assertThatThrownBy(() -> fastRest.get().uri("/slow").retrieve().body(String.class))
        .isInstanceOf(RuntimeException.class);
  }

  @SpringBootApplication
  static class TestClientApp {}
}
