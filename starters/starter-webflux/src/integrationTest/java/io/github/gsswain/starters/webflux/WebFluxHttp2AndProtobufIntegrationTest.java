package io.github.gsswain.starters.webflux;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.webflux.proto.SampleReactiveMessage;
import io.micrometer.tracing.Tracer;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.MDC;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.reactive.function.server.RouterFunction;
import org.springframework.web.reactive.function.server.RouterFunctions;
import org.springframework.web.reactive.function.server.ServerResponse;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

@SpringBootTest(
    classes = WebFluxHttp2AndProtobufIntegrationTest.TestReactiveApp.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebFluxHttp2AndProtobufIntegrationTest {

  @LocalServerPort int port;

  @Test
  void negotiatesHttp2H2cSupportsProtobufLargeOffloadTracePropagationAndProblemDetails()
      throws Exception {
    HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_2).build();

    // 1. Default JSON over HTTP/2 h2c
    HttpResponse<String> jsonResp =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/rx/json"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(jsonResp.statusCode()).isEqualTo(200);
    assertThat(jsonResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
    assertThat(jsonResp.headers().firstValue("content-type").orElse(""))
        .contains("application/json");

    // 2. Large (>64KB) Protobuf round-trip over HTTP/2 h2c with PARANOID leak detection
    String largePayload = "a".repeat(70_000);
    SampleReactiveMessage largeMsg =
        SampleReactiveMessage.newBuilder().setId("rx-1").setPayload(largePayload).build();

    for (String mediaType : new String[] {"application/x-protobuf", "application/protobuf"}) {
      HttpResponse<byte[]> protoResp =
          client.send(
              HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/rx/proto"))
                  .header("Content-Type", mediaType)
                  .header("Accept", mediaType)
                  .POST(HttpRequest.BodyPublishers.ofByteArray(largeMsg.toByteArray()))
                  .build(),
              HttpResponse.BodyHandlers.ofByteArray());

      assertThat(protoResp.statusCode()).isEqualTo(200);
      assertThat(protoResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
      SampleReactiveMessage decoded = SampleReactiveMessage.parseFrom(protoResp.body());
      assertThat(decoded.getId()).isEqualTo("rx-1");
      assertThat(decoded.getPayload()).hasSize(largePayload.length());
    }

    // 3. W3C traceparent propagates through Mono.delay + boundedElastic into Tracer & MDC
    String expectedTraceId = "4bf92f3577b34da6a3ce929d0e0e4736";
    String traceparent = "00-" + expectedTraceId + "-00f067aa0ba902b7-01";
    HttpResponse<String> traceResp =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/rx/trace"))
                .header("traceparent", traceparent)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(traceResp.statusCode()).isEqualTo(200);
    assertThat(traceResp.body())
        .contains("\"tracerTraceId\":\"" + expectedTraceId + "\"")
        .contains("\"mdcTraceId\":\"" + expectedTraceId + "\"");

    // 4. Functional RouterFunction error returns RFC 7807 ProblemDetail
    HttpResponse<String> fnErr =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/rx/fn-boom"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(fnErr.statusCode()).isEqualTo(500);
    assertThat(fnErr.headers().firstValue("content-type").orElse(""))
        .contains(MediaType.APPLICATION_PROBLEM_JSON_VALUE);
    assertThat(fnErr.body())
        .contains("An unexpected internal error occurred")
        .doesNotContain("secret-router-error");
  }

  @Test
  void negotiatesHttp2OverTlsAlpnOnReactorNetty(@TempDir Path tempDir) throws Exception {
    Path keystorePath = tempDir.resolve("netty-tls.p12");
    String password = "changeit";
    Process keytool =
        new ProcessBuilder(
                "keytool",
                "-genkeypair",
                "-alias",
                "netty",
                "-keyalg",
                "RSA",
                "-keysize",
                "2048",
                "-storetype",
                "PKCS12",
                "-keystore",
                keystorePath.toString(),
                "-storepass",
                password,
                "-dname",
                "CN=localhost",
                "-ext",
                "SAN=dns:localhost,ip:127.0.0.1",
                "-validity",
                "1")
            .redirectErrorStream(true)
            .start();
    assertThat(keytool.waitFor()).isEqualTo(0);

    SpringApplication app = new SpringApplication(TestReactiveApp.class);
    app.setDefaultProperties(
        Map.of(
            "server.port", "0",
            "server.ssl.enabled", "true",
            "server.ssl.key-store", keystorePath.toUri().toString(),
            "server.ssl.key-store-password", password,
            "server.ssl.key-store-type", "PKCS12",
            "server.ssl.key-alias", "netty"));

    try (ConfigurableApplicationContext ctx = app.run()) {
      String tlsPort = ctx.getEnvironment().getProperty("local.server.port");
      KeyStore ts = KeyStore.getInstance("PKCS12");
      try (var in = java.nio.file.Files.newInputStream(keystorePath)) {
        ts.load(in, password.toCharArray());
      }
      TrustManagerFactory tmf =
          TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
      tmf.init(ts);
      SSLContext sslContext = SSLContext.getInstance("TLS");
      sslContext.init(null, tmf.getTrustManagers(), null);

      HttpClient tlsClient =
          HttpClient.newBuilder().version(HttpClient.Version.HTTP_2).sslContext(sslContext).build();
      HttpResponse<String> resp =
          tlsClient.send(
              HttpRequest.newBuilder(URI.create("https://localhost:" + tlsPort + "/rx/json"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString());

      assertThat(resp.statusCode()).isEqualTo(200);
      assertThat(resp.version()).isEqualTo(HttpClient.Version.HTTP_2);
    }
  }

  @SpringBootApplication
  static class TestReactiveApp {

    @Bean
    RouterFunction<ServerResponse> failingRoute() {
      return RouterFunctions.route()
          .GET("/rx/fn-boom", req -> Mono.error(new IllegalStateException("secret-router-error")))
          .build();
    }

    @RestController
    static class ReactiveTestController {

      private final Tracer tracer;

      ReactiveTestController(Tracer tracer) {
        this.tracer = tracer;
      }

      @GetMapping("/rx/json")
      Mono<Map<String, String>> json() {
        return Mono.just(Map.of("status", "ok"));
      }

      @PostMapping(
          value = "/rx/proto",
          consumes = {"application/x-protobuf", "application/protobuf"},
          produces = {"application/x-protobuf", "application/protobuf"})
      Mono<SampleReactiveMessage> echoProto(@RequestBody Mono<SampleReactiveMessage> incoming) {
        return incoming;
      }

      @GetMapping("/rx/trace")
      Mono<Map<String, String>> traceAcrossSchedulers() {
        return Mono.delay(Duration.ofMillis(10))
            .publishOn(Schedulers.boundedElastic())
            .map(ignored -> {
              String tracerId =
                  tracer.currentSpan() != null ? tracer.currentSpan().context().traceId() : "";
              String mdcId = MDC.get("traceId") != null ? MDC.get("traceId") : "";
              return Map.of("tracerTraceId", tracerId, "mdcTraceId", mdcId);
            });
      }
    }
  }
}
