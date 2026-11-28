package io.github.gsswain.samples.mvc;

import static com.github.tomakehurst.wiremock.client.WireMock.okJson;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static io.github.gsswain.starters.web.test.ProblemDetailResultMatchers.isProblemDetail;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.github.tomakehurst.wiremock.client.WireMock;
import com.google.cloud.spring.pubsub.core.PubSubTemplate;
import com.google.pubsub.v1.PubsubMessage;
import io.github.gsswain.samples.mvc.api.OrderResponse;
import io.github.gsswain.samples.mvc.cache.OrderCache;
import io.github.gsswain.samples.mvc.messaging.OrderEventPublisher.OrderCreatedPayload;
import io.github.gsswain.samples.mvc.proto.OrderProto;
import io.github.gsswain.starters.core.test.logging.LogCaptureExtension;
import io.github.gsswain.starters.core.test.logging.LogCaptureExtension.LogCapture;
import io.github.gsswain.starters.core.test.tracing.TracingTestSupport;
import io.github.gsswain.starters.postgres.test.EnablePostgresTest;
import io.github.gsswain.starters.pubsub.serialization.Jackson3PubSubPayloadSerializer;
import io.github.gsswain.starters.pubsub.test.EnablePubSubEmulatorTest;
import io.github.gsswain.starters.redis.test.EnableRedisTest;
import io.github.gsswain.starters.web.test.WebIntegrationTest;
import io.github.gsswain.starters.webclient.test.EnableWireMockContainer;
import io.github.gsswain.starters.webclient.test.ProtobufWireMockSupport;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import tools.jackson.databind.ObjectMapper;

@EnableWireMockContainer(clientNames = {"inventory"})
@WebIntegrationTest
@ActiveProfiles("test")
@EnablePostgresTest
@EnableRedisTest(flushBeforeEach = true)
@EnablePubSubEmulatorTest(
    topics = {"orders-events"},
    subscriptions = {"orders-events-sub:orders-events"})
@ExtendWith(LogCaptureExtension.class)
class OrderEndToEndIntegrationTest {

  private static final String TRACE_ID = "4bf92f3577b34da6a3ce929d0e0e4736";
  private static final String TRACEPARENT = "00-" + TRACE_ID + "-00f067aa0ba902b7-01";

  @LocalServerPort private int port;
  @Autowired private MockMvc mockMvc;
  @Autowired private ObjectMapper objectMapper;
  @Autowired private RedisTemplate<String, Object> redisTemplate;
  @Autowired private OrderCache orderCache;
  @Autowired private PubSubTemplate pubSubTemplate;
  @Autowired private Jackson3PubSubPayloadSerializer pubSubJsonSerializer;

  @Test
  void executesFullJsonFlowOverHttp2WithPostgresRedisPubSubWireMockTracingAndLogs(
      WireMock wireMock, LogCapture logs) throws Exception {
    wireMock.register(
        WireMock.get(urlEqualTo("/api/v1/inventory/SKU-H2?quantity=2"))
            .willReturn(
                okJson(
                    """
                    {"sku":"SKU-H2","available":true,"availableQuantity":12}
                    """)));

    BlockingQueue<PubsubMessage> receivedMessages = new LinkedBlockingQueue<>();
    var subscriber =
        pubSubTemplate.subscribe(
            "orders-events-sub",
            ackMsg -> {
              receivedMessages.offer(ackMsg.getPubsubMessage());
              ackMsg.ack();
            });

    try {
      HttpClient httpClient =
          HttpClient.newBuilder()
              .version(HttpClient.Version.HTTP_2)
              .connectTimeout(Duration.ofSeconds(5))
              .build();

      HttpRequest createReq =
          HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/orders"))
              .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
              .header("Accept", MediaType.APPLICATION_JSON_VALUE)
              .header("traceparent", TRACEPARENT)
              .POST(
                  HttpRequest.BodyPublishers.ofString(
                      """
                      {"sku":"SKU-H2","quantity":2,"currency":"USD"}
                      """))
              .build();

      HttpResponse<String> createResp =
          httpClient.send(createReq, HttpResponse.BodyHandlers.ofString());

      assertThat(createResp.statusCode()).isEqualTo(201);
      assertThat(createResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
      OrderResponse created = objectMapper.readValue(createResp.body(), OrderResponse.class);
      assertThat(created.sku()).isEqualTo("SKU-H2");
      assertThat(created.quantity()).isEqualTo(2);
      assertThat(created.currency()).isEqualTo("USD");
      assertThat(created.status()).isEqualTo("CONFIRMED");

      // Verify downstream WireMock received valid W3C traceparent matching incoming trace
      String outboundTraceparent =
          ProtobufWireMockSupport.verifyW3cTraceparentHeader(
              wireMock, "/api/v1/inventory/SKU-H2?quantity=2");
      assertThat(TracingTestSupport.extractTraceId(outboundTraceparent)).isEqualTo(TRACE_ID);

      // Verify Redis cache entry exists & serves GET, then evict and verify Postgres reload
      assertThat(redisTemplate.hasKey("order:" + created.id())).isTrue();
      HttpResponse<String> cachedGet =
          httpClient.send(
              HttpRequest.newBuilder(
                      URI.create("http://localhost:" + port + "/api/v1/orders/" + created.id()))
                  .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(cachedGet.statusCode()).isEqualTo(200);
      assertThat(objectMapper.readValue(cachedGet.body(), OrderResponse.class)).isEqualTo(created);

      orderCache.evict(created.id());
      assertThat(redisTemplate.hasKey("order:" + created.id())).isFalse();
      HttpResponse<String> dbReloadGet =
          httpClient.send(
              HttpRequest.newBuilder(
                      URI.create("http://localhost:" + port + "/api/v1/orders/" + created.id()))
                  .header("Accept", MediaType.APPLICATION_JSON_VALUE)
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString());
      assertThat(dbReloadGet.statusCode()).isEqualTo(200);
      assertThat(objectMapper.readValue(dbReloadGet.body(), OrderResponse.class))
          .isEqualTo(created);
      assertThat(redisTemplate.hasKey("order:" + created.id())).isTrue();

      // Verify Pub/Sub event published with W3C traceparent attribute (order-independent across
      // tests)
      PubsubMessage pubsubMessage = null;
      OrderCreatedPayload eventPayload = null;
      long deadlineNanos = System.nanoTime() + TimeUnit.SECONDS.toNanos(15);
      while (System.nanoTime() < deadlineNanos) {
        long remainingMs =
            Math.max(1L, TimeUnit.NANOSECONDS.toMillis(deadlineNanos - System.nanoTime()));
        PubsubMessage candidate = receivedMessages.poll(remainingMs, TimeUnit.MILLISECONDS);
        if (candidate == null) {
          break;
        }
        OrderCreatedPayload payload =
            pubSubJsonSerializer.deserialize(candidate.getData(), OrderCreatedPayload.class);
        if (created.id().equals(payload.id())) {
          pubsubMessage = candidate;
          eventPayload = payload;
          break;
        }
      }
      assertThat(pubsubMessage)
          .as("Expected Pub/Sub message for order id=%s", created.id())
          .isNotNull();
      String pubsubTraceparent = pubsubMessage.getAttributesMap().get("traceparent");
      assertThat(TracingTestSupport.isValidTraceparent(pubsubTraceparent)).isTrue();
      assertThat(TracingTestSupport.extractTraceId(pubsubTraceparent)).isEqualTo(TRACE_ID);
      assertThat(eventPayload).isNotNull();
      assertThat(eventPayload.id()).isEqualTo(created.id());
      assertThat(eventPayload.sku()).isEqualTo("SKU-H2");

      // Verify structured GCP Cloud Logging captured trace correlation fields
      assertThat(logs.records())
          .anySatisfy(record -> {
            assertThat(record.severity()).isEqualTo("INFO");
            assertThat(record.message()).contains("Created order id=" + created.id());
            assertThat(record.trace()).isNotBlank().contains(TRACE_ID);
            assertThat(record.spanId()).isNotBlank();
          });
    } finally {
      subscriber.stopAsync().awaitTerminated(10, TimeUnit.SECONDS);
    }
  }

  @Test
  void executesProtobufRoundTripProblemDetailsAndActuatorEndpoints(WireMock wireMock)
      throws Exception {
    wireMock.register(
        WireMock.get(urlEqualTo("/api/v1/inventory/SKU-PROTO?quantity=3"))
            .willReturn(
                okJson(
                    """
                    {"sku":"SKU-PROTO","available":true,"availableQuantity":20}
                    """)));

    HttpClient httpClient =
        HttpClient.newBuilder()
            .version(HttpClient.Version.HTTP_2)
            .connectTimeout(Duration.ofSeconds(5))
            .build();

    OrderProto.OrderRequest protoRequest =
        OrderProto.OrderRequest.newBuilder()
            .setSku("SKU-PROTO")
            .setQuantity(3)
            .setCurrency("EUR")
            .build();

    HttpResponse<byte[]> createResp =
        httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/api/v1/orders"))
                .header("Content-Type", "application/x-protobuf")
                .header("Accept", "application/x-protobuf")
                .POST(HttpRequest.BodyPublishers.ofByteArray(protoRequest.toByteArray()))
                .build(),
            HttpResponse.BodyHandlers.ofByteArray());

    assertThat(createResp.statusCode()).isEqualTo(201);
    assertThat(createResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
    OrderProto.OrderResponse created = OrderProto.OrderResponse.parseFrom(createResp.body());
    assertThat(created.getSku()).isEqualTo("SKU-PROTO");
    assertThat(created.getQuantity()).isEqualTo(3);
    assertThat(created.getCurrency()).isEqualTo("EUR");
    assertThat(created.getStatus()).isEqualTo("CONFIRMED");

    HttpResponse<byte[]> getResp =
        httpClient.send(
            HttpRequest.newBuilder(
                    URI.create("http://localhost:" + port + "/api/v1/orders/" + created.getId()))
                .header("Accept", "application/x-protobuf")
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofByteArray());
    assertThat(getResp.statusCode()).isEqualTo(200);
    assertThat(OrderProto.OrderResponse.parseFrom(getResp.body())).isEqualTo(created);

    // RFC 7807 ProblemDetail verification via MockMvc
    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"sku":"","quantity":0,"currency":"X"}
                    """))
        .andExpect(isProblemDetail(HttpStatus.BAD_REQUEST));

    mockMvc
        .perform(get("/api/v1/orders/does-not-exist").accept(MediaType.APPLICATION_JSON))
        .andExpect(isProblemDetail(HttpStatus.NOT_FOUND));

    // Actuator probes and Prometheus metrics
    HttpResponse<String> liveness =
        httpClient.send(
            HttpRequest.newBuilder(
                    URI.create("http://localhost:" + port + "/actuator/health/liveness"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(liveness.statusCode()).isEqualTo(200);
    assertThat(liveness.body()).contains("\"UP\"");

    HttpResponse<String> readiness =
        httpClient.send(
            HttpRequest.newBuilder(
                    URI.create("http://localhost:" + port + "/actuator/health/readiness"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(readiness.statusCode()).isEqualTo(200);
    assertThat(readiness.body()).contains("\"UP\"");

    HttpResponse<String> prometheus =
        httpClient.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/actuator/prometheus"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(prometheus.statusCode()).isEqualTo(200);
    assertThat(prometheus.body()).contains("jvm_");
  }
}
