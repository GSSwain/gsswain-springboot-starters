package io.github.gsswain.samples.mvc.client;

import io.github.gsswain.starters.webclient.GsswainHttpClientFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

/**
 * Blocking HTTP/2 {@link RestClient} for checking product inventory availability in the downstream
 * Inventory Service with automatic W3C {@code traceparent} propagation.
 */
@Component
public class InventoryClient {

  public static final String CLIENT_NAME = "inventory";

  private final RestClient restClient;

  @Autowired
  public InventoryClient(GsswainHttpClientFactory clientFactory) {
    this(clientFactory.restClient(CLIENT_NAME));
  }

  public InventoryClient(RestClient restClient) {
    this.restClient = restClient;
  }

  /**
   * Checks whether {@code requestedQuantity} units of {@code sku} are available.
   *
   * @param sku product SKU code
   * @param requestedQuantity quantity requested
   * @return inventory availability response from downstream service
   */
  public InventoryStatus checkInventory(String sku, int requestedQuantity) {
    InventoryStatus response =
        restClient
            .get()
            .uri("/api/v1/inventory/{sku}?quantity={quantity}", sku, requestedQuantity)
            .accept(MediaType.APPLICATION_JSON)
            .retrieve()
            .body(InventoryStatus.class);
    if (response == null) {
      throw new IllegalStateException("Inventory service returned empty response for SKU: " + sku);
    }
    return response;
  }

  /**
   * Downstream Inventory Service JSON response contract.
   *
   * @param sku product SKU code
   * @param available whether requested quantity can be fulfilled
   * @param availableQuantity current available inventory count
   */
  public record InventoryStatus(String sku, boolean available, int availableQuantity) {}
}
