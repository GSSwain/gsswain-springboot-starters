package io.github.gsswain.samples.mvc;

import static org.assertj.core.api.Assertions.assertThat;

import au.com.dius.pact.consumer.MockServer;
import au.com.dius.pact.consumer.dsl.PactDslJsonBody;
import au.com.dius.pact.consumer.dsl.PactDslWithProvider;
import au.com.dius.pact.consumer.junit5.PactConsumerTestExt;
import au.com.dius.pact.consumer.junit5.PactTestFor;
import au.com.dius.pact.core.model.PactSpecVersion;
import au.com.dius.pact.core.model.V4Pact;
import au.com.dius.pact.core.model.annotations.Pact;
import io.github.gsswain.samples.mvc.client.InventoryClient;
import io.github.gsswain.samples.mvc.client.InventoryClient.InventoryStatus;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.web.client.RestClient;

@ExtendWith(PactConsumerTestExt.class)
@PactTestFor(providerName = "inventory-service", pactVersion = PactSpecVersion.V4)
class InventoryPactConsumerTest {

  @Pact(consumer = "order-service")
  public V4Pact checkInventoryPact(PactDslWithProvider builder) {
    return builder
        .given("SKU-PACT has 10 units in stock")
        .uponReceiving("a request to check inventory for SKU-PACT")
        .path("/api/v1/inventory/SKU-PACT")
        .query("quantity=2")
        .method("GET")
        .headers(Map.of("Accept", "application/json"))
        .willRespondWith()
        .status(200)
        .headers(Map.of("Content-Type", "application/json"))
        .body(
            new PactDslJsonBody()
                .stringValue("sku", "SKU-PACT")
                .booleanValue("available", true)
                .integerType("availableQuantity", 10))
        .toPact(V4Pact.class);
  }

  @Test
  @PactTestFor(pactMethod = "checkInventoryPact")
  void verifiesInventoryClientAgainstPactMockServer(MockServer mockServer) {
    InventoryClient client =
        new InventoryClient(RestClient.builder().baseUrl(mockServer.getUrl()).build());

    InventoryStatus status = client.checkInventory("SKU-PACT", 2);

    assertThat(status.sku()).isEqualTo("SKU-PACT");
    assertThat(status.available()).isTrue();
    assertThat(status.availableQuantity()).isEqualTo(10);
  }
}
