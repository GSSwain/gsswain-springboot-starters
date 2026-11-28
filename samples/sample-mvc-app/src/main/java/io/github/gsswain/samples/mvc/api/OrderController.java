package io.github.gsswain.samples.mvc.api;

import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.proto.OrderProto;
import io.github.gsswain.samples.mvc.service.OrderService;
import jakarta.validation.Valid;
import java.net.URI;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Dual JSON and binary Protocol Buffers HTTP/2 REST controller for orders. */
@RestController
@RequestMapping("/api/v1/orders")
public class OrderController {

  public static final String APPLICATION_X_PROTOBUF = "application/x-protobuf";

  private final OrderService orderService;

  public OrderController(OrderService orderService) {
    this.orderService = orderService;
  }

  @PostMapping(
      consumes = MediaType.APPLICATION_JSON_VALUE,
      produces = MediaType.APPLICATION_JSON_VALUE)
  public ResponseEntity<OrderResponse> createJson(@Valid @RequestBody CreateOrderRequest request) {
    Order created = orderService.createOrder(request.sku(), request.quantity(), request.currency());
    return ResponseEntity.created(URI.create("/api/v1/orders/" + created.id()))
        .body(OrderResponse.from(created));
  }

  @PostMapping(
      consumes = {APPLICATION_X_PROTOBUF, MediaType.APPLICATION_PROTOBUF_VALUE},
      produces = APPLICATION_X_PROTOBUF)
  public ResponseEntity<OrderProto.OrderResponse> createProtobuf(
      @RequestBody OrderProto.OrderRequest request) {
    Order created =
        orderService.createOrder(request.getSku(), request.getQuantity(), request.getCurrency());
    return ResponseEntity.created(URI.create("/api/v1/orders/" + created.id()))
        .body(toProto(created));
  }

  @GetMapping(value = "/{id}", produces = MediaType.APPLICATION_JSON_VALUE)
  public OrderResponse getJson(@PathVariable String id) {
    return OrderResponse.from(orderService.getOrder(id));
  }

  @GetMapping(
      value = "/{id}",
      produces = {APPLICATION_X_PROTOBUF, MediaType.APPLICATION_PROTOBUF_VALUE})
  public OrderProto.OrderResponse getProtobuf(@PathVariable String id) {
    return toProto(orderService.getOrder(id));
  }

  private static OrderProto.OrderResponse toProto(Order order) {
    return OrderProto.OrderResponse.newBuilder()
        .setId(order.id())
        .setSku(order.sku())
        .setQuantity(order.quantity())
        .setCurrency(order.currency())
        .setStatus(order.status().name())
        .build();
  }
}
