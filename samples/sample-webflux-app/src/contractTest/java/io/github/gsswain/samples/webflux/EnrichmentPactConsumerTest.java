package io.github.gsswain.samples.webflux;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.gsswain.samples.webflux.client.WebClientEnrichmentClient;
import java.time.Duration;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.web.reactive.function.client.WebClient;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "enrichment-service", pactVersion = PactSpecVersion.V4)
class EnrichmentPactConsumerTest {

  @Pact(consumer = "event-ledger-service")
  public V4Pact enrichContract(PactDslWithProvider builder) {
    return builder
        .given("enrichment tag exists for PAYMENT_SETTLED")
        .uponReceiving("a request to enrich PAYMENT_SETTLED")
        .path("/api/v1/enrich/PAYMENT_SETTLED")
        .method("GET")
        .willRespondWith()
        .status(200)
        .headers(Map.of("Content-Type", "application/json"))
        .body("{\"tag\":\"gold-tier\"}")
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "enrichContract")
  void verifiesReactiveEnrichmentClientAgainstPactMockProvider(MockServer mockServer) {
    WebClientEnrichmentClient client =
        new WebClientEnrichmentClient(WebClient.builder().baseUrl(mockServer.getUrl()).build());

    String tag = client.enrich("PAYMENT_SETTLED").block(Duration.ofSeconds(5));
    assertThat(tag).isEqualTo("gold-tier");
  }
}
