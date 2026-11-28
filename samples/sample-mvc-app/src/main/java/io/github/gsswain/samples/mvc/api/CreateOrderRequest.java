package io.github.gsswain.samples.mvc.api;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * JSON request payload for creating a new order.
 *
 * @param sku product SKU code
 * @param quantity positive quantity requested
 * @param currency 3-letter ISO currency code
 */
public record CreateOrderRequest(
    @NotBlank String sku,
    @Positive int quantity,
    @NotBlank @Size(min = 3, max = 3) String currency) {}
