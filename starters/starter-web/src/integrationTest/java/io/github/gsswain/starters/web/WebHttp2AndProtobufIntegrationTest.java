package io.github.gsswain.starters.web;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.web.proto.SampleWebMessage;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Path;
import java.security.KeyStore;
import java.util.Map;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@SpringBootTest(
    classes = WebHttp2AndProtobufIntegrationTest.TestMvcApp.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class WebHttp2AndProtobufIntegrationTest {

  @LocalServerPort int port;

  @Test
  void negotiatesHttp2H2cAndSupportsProtobufAndJsonAndProblemDetails() throws Exception {
    HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_2).build();

    // 1. Default GET without Accept header returns JSON over HTTP/2 h2c
    HttpResponse<String> jsonResp =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/test/json"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(jsonResp.statusCode()).isEqualTo(200);
    assertThat(jsonResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
    assertThat(jsonResp.headers().firstValue("content-type").orElse(""))
        .contains("application/json");
    assertThat(jsonResp.body()).contains("\"status\":\"ok\"");

    // 2. Protobuf round-trip with application/x-protobuf and application/protobuf
    SampleWebMessage requestMsg =
        SampleWebMessage.newBuilder().setId("w-1").setPayload("hello-h2c").setCount(42).build();

    for (String mediaType : new String[] {"application/x-protobuf", "application/protobuf"}) {
      HttpResponse<byte[]> protoResp =
          client.send(
              HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/test/proto"))
                  .header("Content-Type", mediaType)
                  .header("Accept", mediaType)
                  .POST(HttpRequest.BodyPublishers.ofByteArray(requestMsg.toByteArray()))
                  .build(),
              HttpResponse.BodyHandlers.ofByteArray());

      assertThat(protoResp.statusCode()).isEqualTo(200);
      assertThat(protoResp.version()).isEqualTo(HttpClient.Version.HTTP_2);
      assertThat(protoResp.headers().firstValue("content-type").orElse("")).contains("protobuf");
      SampleWebMessage decoded = SampleWebMessage.parseFrom(protoResp.body());
      assertThat(decoded.getId()).isEqualTo("w-1");
      assertThat(decoded.getPayload()).isEqualTo("echo:hello-h2c");
      assertThat(decoded.getCount()).isEqualTo(43);
    }

    // 3. Validation error returns RFC 7807 ProblemDetail without stack trace
    HttpResponse<String> badResp =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/test/validate"))
                .header("Content-Type", MediaType.APPLICATION_JSON_VALUE)
                .POST(HttpRequest.BodyPublishers.ofString("{\"name\":\"\"}"))
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(badResp.statusCode()).isEqualTo(400);
    assertThat(badResp.headers().firstValue("content-type").orElse(""))
        .contains("application/problem+json");
    assertThat(badResp.body()).contains("\"title\":\"Validation Error\"").contains("\"timestamp\"");

    // 4. Unhandled exception returns safe 500 ProblemDetail without internal details
    HttpResponse<String> errResp =
        client.send(
            HttpRequest.newBuilder(URI.create("http://localhost:" + port + "/test/boom"))
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());
    assertThat(errResp.statusCode()).isEqualTo(500);
    assertThat(errResp.headers().firstValue("content-type").orElse(""))
        .contains("application/problem+json");
    assertThat(errResp.body())
        .contains("An unexpected internal error occurred")
        .doesNotContain("secret-internal-failure");
  }

  @Test
  void negotiatesHttp2OverTlsAlpnWhenSslConfigured(@TempDir Path tempDir) throws Exception {
    Path keystorePath = tempDir.resolve("test-tls.p12");
    String password = "changeit";
    Process keytool =
        new ProcessBuilder(
                "keytool",
                "-genkeypair",
                "-alias",
                "tomcat",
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

    SpringApplication app = new SpringApplication(TestMvcApp.class);
    app.setDefaultProperties(
        Map.of(
            "server.port", "0",
            "server.ssl.enabled", "true",
            "server.ssl.key-store", keystorePath.toUri().toString(),
            "server.ssl.key-store-password", password,
            "server.ssl.key-store-type", "PKCS12",
            "server.ssl.key-alias", "tomcat"));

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
              HttpRequest.newBuilder(URI.create("https://localhost:" + tlsPort + "/test/json"))
                  .GET()
                  .build(),
              HttpResponse.BodyHandlers.ofString());

      assertThat(resp.statusCode()).isEqualTo(200);
      assertThat(resp.version()).isEqualTo(HttpClient.Version.HTTP_2);
    }
  }

  @SpringBootApplication
  static class TestMvcApp {

    @RestController
    static class TestController {

      @GetMapping("/test/json")
      Map<String, String> json() {
        return Map.of("status", "ok");
      }

      @PostMapping(
          value = "/test/proto",
          consumes = {"application/x-protobuf", "application/protobuf"},
          produces = {"application/x-protobuf", "application/protobuf"})
      SampleWebMessage echoProto(@RequestBody SampleWebMessage incoming) {
        return SampleWebMessage.newBuilder()
            .setId(incoming.getId())
            .setPayload("echo:" + incoming.getPayload())
            .setCount(incoming.getCount() + 1)
            .build();
      }

      @PostMapping("/test/validate")
      Map<String, String> validate(@Valid @RequestBody CreateRequest request) {
        return Map.of("name", request.name());
      }

      @GetMapping("/test/boom")
      String boom() {
        throw new IllegalStateException("secret-internal-failure");
      }
    }

    record CreateRequest(@NotBlank String name) {}
  }
}
