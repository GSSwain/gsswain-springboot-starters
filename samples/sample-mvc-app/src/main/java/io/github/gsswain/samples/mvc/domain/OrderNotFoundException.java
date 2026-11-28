package io.github.gsswain.samples.mvc.domain;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Raised when a requested order identifier does not exist (HTTP 404). */
public class OrderNotFoundException extends ResponseStatusException {

  public OrderNotFoundException(String orderId) {
    super(HttpStatus.NOT_FOUND, "Order not found: " + orderId);
  }
}
