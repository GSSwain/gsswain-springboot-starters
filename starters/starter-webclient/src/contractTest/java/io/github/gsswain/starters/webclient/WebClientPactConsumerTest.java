package io.github.gsswain.starters.webclient;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.web.client.RestClient;
import org.springframework.web.reactive.function.client.WebClient;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "inventory-service", pactVersion = PactSpecVersion.V4)
class WebClientPactConsumerTest {

  @Pact(consumer = "starter-webclient-consumer")
  public V4Pact pingContract(PactDslWithProvider builder) {
    return builder
        .given("inventory service is healthy")
        .uponReceiving("a health check request")
        .path("/api/v1/ping")
        .method("GET")
        .willRespondWith()
        .status(200)
        .headers(Map.of("Content-Type", "application/json"))
        .body("{\"status\":\"UP\"}")
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "pingContract")
  void verifiesBothWebClientAndRestClientAgainstPactMockProvider(MockServer mockServer) {
    var properties = new WebClientStarterProperties(null, null, null, null, null, null);

    RestClient restClient =
        RestClient.builder()
            .baseUrl(mockServer.getUrl())
            .requestFactory(
                BlockingRestClientAutoConfiguration.buildJdkRequestFactory(
                    properties.http2(), properties.timeouts()))
            .build();
    Map<String, Object> restBody =
        restClient
            .get()
            .uri("/api/v1/ping")
            .retrieve()
            .body(
                new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {});
    assertThat(restBody).containsEntry("status", "UP");

    WebClient webClient = WebClient.builder().baseUrl(mockServer.getUrl()).build();
    Map<String, Object> webBody =
        webClient
            .get()
            .uri("/api/v1/ping")
            .retrieve()
            .bodyToMono(
                new org.springframework.core.ParameterizedTypeReference<Map<String, Object>>() {})
            .block(Duration.ofSeconds(5));
    assertThat(webBody).containsEntry("status", "UP");
  }
}
