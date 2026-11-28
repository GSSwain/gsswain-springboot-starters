package io.github.gsswain.samples.mvc.domain;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

/** Raised when an order request violates domain or inventory validation rules (HTTP 400). */
public class OrderValidationException extends ResponseStatusException {

  public OrderValidationException(String message) {
    super(HttpStatus.BAD_REQUEST, message);
  }
}
