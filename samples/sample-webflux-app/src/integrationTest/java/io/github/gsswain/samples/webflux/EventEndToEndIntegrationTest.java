package io.github.gsswain.samples.webflux;

import static com.github.tomakehurst.wiremock.client.WireMock.aResponse;
import static com.github.tomakehurst.wiremock.client.WireMock.get;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.github.gsswain.samples.webflux.messaging.EventPubSubSubscriber;
import io.github.gsswain.samples.webflux.proto.EventProto;
import io.github.gsswain.starters.core.test.tracing.TracingTestSupport;
import io.github.gsswain.starters.pubsub.test.EnablePubSubEmulatorTest;
import io.github.gsswain.starters.spanner.test.EnableSpannerEmulatorTest;
import io.github.gsswain.starters.webclient.test.EnableWireMockContainer;
import io.github.gsswain.starters.webclient.test.ProtobufWireMockSupport;
import io.github.gsswain.starters.webflux.test.WebFluxIntegrationTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;

@EnableWireMockContainer(
    clientNames = {"enrichment"},
    reuse = false)
@WebFluxIntegrationTest
@ActiveProfiles("test")
@EnableSpannerEmulatorTest
@EnablePubSubEmulatorTest(
    topics = {"ledger-events"},
    subscriptions = {"ledger-events-sub:ledger-events"})
class EventEndToEndIntegrationTest {

  @LocalServerPort int port;
  @Autowired EventPubSubSubscriber subscriber;

  @Test
  void provesHttp2ProtobufJsonSpannerPubSubWireMockTracingAndActuatorEndToEnd(WireMock wireMock)
      throws Exception {
    wireMock.register(
        get(urlEqualTo("/api/v1/enrich/ORDER_CREATED"))
            .willReturn(
                aResponse()
                    .withStatus(200)
                    .withHeader("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                    .withBody("{\"tag\":\"enriched-e2e\"}")));

    CompletableFuture<EventPubSubSubscriber.ConsumedEvent> pubsubReceived =
        new CompletableFuture<>();
    var activeSubscriber = subscriber.startListening(pubsubReceived::complete);

    try {
      HttpClient http2Client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_2).build();

      // 1. Actuator health GET upgrades cleartext connection cleanly to HTTP/2 h2c & verifies UP
      HttpResponse<String> healthResp =
          http2Client.send(
              HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/actuator/health"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(healthResp.statusCode()).isEqualTo(200);
      assertThat(healthResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
      assertThat(healthResp.body()).contains("\"status\":\"UP\"");

      String inboundTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";
      String traceparent = "00-" + inboundTraceId + "-00f067aa0ba902b7-01";

      // 2. Create event via binary Protobuf over HTTP/2 h2c
      EventProto.LedgerEventRequest protoReq =
          EventProto.LedgerEventRequest.newBuilder()
              .setEventType("ORDER_CREATED")
              .setPayload("{\"order\":\"ord-900\"}")
              .build();

      HttpResponse<byte[]> createProtoResp =
          http2Client.send(
              HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/events"))
                  .header("Content-Type", "application/x-protobuf")
                  .header("Accept", "application/x-protobuf")
                  .header("traceparent", traceparent)
                  .POST(HttpRequest.BodyPublishers.ofByteArray(protoReq.toByteArray()))
                  .build(),
              HttpResponse.BodyHandlers.ofByteArray());

      assertThat(createProtoResp.statusCode()).isEqualTo(201);
      assertThat(createProtoResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
      EventProto.LedgerEventResponse created =
          EventProto.LedgerEventResponse.parseFrom(createProtoResp.body());
      assertThat(created.getId()).isNotBlank();
      assertThat(created.getEventType()).isEqualTo("ORDER_CREATED");
      assertThat(created.getEnrichmentTag()).isEqualTo("enriched-e2e");

      // 3. Read back persisted Spanner record as JSON over HTTP/2 h2c
      HttpResponse<String> getJsonResp =
          http2Client.send(
              HttpRequest.newBuilder(
                      URI.create("http://localhost:" + port + "/api/v1/events/" + created.getId()))
                  .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(getJsonResp.statusCode()).isEqualTo(200);
      assertThat(getJsonResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
      assertThat(getJsonResp.body())
          .contains(created.getId())
          .contains("\"enrichmentTag\":\"enriched-e2e\"");

      // 4. Downstream reactive WebClient propagated inbound W3C traceparent to WireMock
      String downstreamTraceparent =
          ProtobufWireMockSupport.verifyW3cTraceparentHeader(
              wireMock, "/api/v1/enrich/ORDER_CREATED");
      assertThat(TracingTestSupport.extractTraceId(downstreamTraceparent))
          .isEqualTo(inboundTraceId);

      // 5. Pub/Sub emulator delivered event with restored W3C traceId
      EventPubSubSubscriber.ConsumedEvent consumed = pubsubReceived.get(15, TimeUnit.SECONDS);
      assertThat(consumed.event().id()).isEqualTo(created.getId());
      assertThat(consumed.event().enrichmentTag()).isEqualTo("enriched-e2e");
      assertThat(consumed.traceId()).isEqualTo(inboundTraceId);

      // 6. Validation error returns RFC 7807 ProblemDetail
      HttpResponse<String> invalidResp =
          http2Client.send(
              HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/events"))
                  .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                  .POST(
                      HttpRequest.BodyPublishers.ofString("{\"eventType\":\"\",\"payload\":\"\"}"))
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(invalidResp.statusCode()).isEqualTo(400);
      assertThat(invalidResp.headers().firstValue("content-type").orElse(""))
          .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    } finally {
      activeSubscriber.stopAsync().awaitTerminated(10, TimeUnit.SECONDS);
    }
  }
}
