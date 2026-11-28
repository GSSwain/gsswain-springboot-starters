package io.github.gsswain.samples.mvc.domain;

import java.time.Instant;
import java.util.Objects;

/**
 * Immutable domain aggregate representing a persisted customer order.
 *
 * @param id unique order identifier
 * @param sku product SKU code
 * @param quantity positive item quantity
 * @param currency 3-letter ISO currency code
 * @param status order status
 * @param createdAt UTC creation timestamp
 */
public record Order(
    String id, String sku, int quantity, String currency, OrderStatus status, Instant createdAt) {

  public Order {
    if (id == null || id.isBlank()) {
      throw new OrderValidationException("Order id must not be blank");
    }
    if (sku == null || sku.isBlank()) {
      throw new OrderValidationException("Order sku must not be blank");
    }
    if (quantity <= 0) {
      throw new OrderValidationException("Order quantity must be positive");
    }
    if (currency == null || currency.trim().length() != 3) {
      throw new OrderValidationException("Order currency must be a 3-letter ISO code");
    }
    Objects.requireNonNull(status, "status must not be null");
    Objects.requireNonNull(createdAt, "createdAt must not be null");
    sku = sku.trim();
    currency = currency.trim().toUpperCase();
  }
}
