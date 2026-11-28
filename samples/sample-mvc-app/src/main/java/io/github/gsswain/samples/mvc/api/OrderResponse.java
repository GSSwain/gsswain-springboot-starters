package io.github.gsswain.samples.mvc.api;

import io.github.gsswain.samples.mvc.domain.Order;

/**
 * JSON response payload representing an order.
 *
 * @param id unique order identifier
 * @param sku product SKU code
 * @param quantity ordered quantity
 * @param currency 3-letter ISO currency code
 * @param status order lifecycle status name
 */
public record OrderResponse(String id, String sku, int quantity, String currency, String status) {

  public static OrderResponse from(Order order) {
    return new OrderResponse(
        order.id(), order.sku(), order.quantity(), order.currency(), order.status().name());
  }
}
