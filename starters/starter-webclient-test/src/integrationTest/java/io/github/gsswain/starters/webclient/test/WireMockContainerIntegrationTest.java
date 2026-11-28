package io.github.gsswain.starters.webclient.test;

import static com.github.tomakehurst.wiremock.client.WireMock.post;
import static com.github.tomakehurst.wiremock.client.WireMock.urlEqualTo;
import static io.github.gsswain.starters.webclient.test.ProtobufWireMockSupport.matchingProtobufBody;
import static io.github.gsswain.starters.webclient.test.ProtobufWireMockSupport.protobufResponse;
import static io.github.gsswain.starters.webclient.test.ProtobufWireMockSupport.verifyW3cTraceparentHeader;
import static org.assertj.core.api.Assertions.assertThat;

import com.github.tomakehurst.wiremock.client.WireMock;
import io.github.gsswain.starters.webclient.test.proto.WebClientTestFixture;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;

@EnableWireMockContainer(
    clientNames = {"sample"},
    reuse = false)
class WireMockContainerIntegrationTest {

  @Test
  void bootsWireMockContainerAndVerifiesProtobufAndTraceparent(
      WireMock wireMock, WireMockTestContainer container) throws Exception {
    assertThat(System.getProperty("gsswain.webclient.clients.sample.base-url"))
        .isEqualTo(container.baseUrl());
    assertThat(container.httpsBaseUrl()).startsWith("https://");

    WebClientTestFixture req =
        WebClientTestFixture.newBuilder().setId("it-1").setPayload("wiremock-tc").build();
    WebClientTestFixture expected =
        WebClientTestFixture.newBuilder().setId("it-1").setPayload("ok").build();

    wireMock.register(
        post(urlEqualTo("/it/proto"))
            .withRequestBody(matchingProtobufBody(req))
            .willReturn(protobufResponse(expected)));

    HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_2).build();
    HttpResponse<byte[]> resp =
        client.send(
            HttpRequest.newBuilder(URI.create(container.baseUrl() + "/it/proto"))
                .header("Content-Type", "application/x-protobuf")
                .header("Accept", "application/x-protobuf")
                .header("traceparent", "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01")
                .POST(HttpRequest.BodyPublishers.ofByteArray(req.toByteArray()))
                .build(),
            HttpResponse.BodyHandlers.ofByteArray());

    assertThat(resp.statusCode()).isEqualTo(200);
    assertThat(WebClientTestFixture.parseFrom(resp.body())).isEqualTo(expected);
    assertThat(verifyW3cTraceparentHeader(wireMock, "/it/proto"))
        .isEqualTo("00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
  }
}
