package io.github.gsswain.samples.mvc.api;

import static io.github.gsswain.starters.web.test.ProblemDetailResultMatchers.hasFieldError;
import static io.github.gsswain.starters.web.test.ProblemDetailResultMatchers.isProblemDetail;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.acceptProtobuf;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.protobufBody;
import static io.github.gsswain.starters.web.test.ProtobufMockMvcSupport.protobufEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.domain.OrderNotFoundException;
import io.github.gsswain.samples.mvc.domain.OrderStatus;
import io.github.gsswain.samples.mvc.proto.OrderProto;
import io.github.gsswain.samples.mvc.service.OrderService;
import io.github.gsswain.starters.web.WebProblemDetailAutoConfiguration;
import io.github.gsswain.starters.web.WebProtobufAutoConfiguration;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@WebMvcTest(OrderController.class)
@Import({WebProtobufAutoConfiguration.class, WebProblemDetailAutoConfiguration.class})
class OrderControllerWebTest {

  private static final Order SAMPLE_ORDER =
      new Order(
          "ord-42",
          "SKU-WIDGET",
          2,
          "USD",
          OrderStatus.CONFIRMED,
          Instant.parse("2026-11-26T10:00:00Z"));

  @Autowired private MockMvc mockMvc;
  @MockitoBean private OrderService orderService;

  @Test
  void createsAndFetchesOrderAsJson() throws Exception {
    when(orderService.createOrder("SKU-WIDGET", 2, "USD")).thenReturn(SAMPLE_ORDER);
    when(orderService.getOrder("ord-42")).thenReturn(SAMPLE_ORDER);

    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .accept(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"sku":"SKU-WIDGET","quantity":2,"currency":"USD"}
                    """))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/orders/ord-42"))
        .andExpect(jsonPath("$.id").value("ord-42"))
        .andExpect(jsonPath("$.sku").value("SKU-WIDGET"))
        .andExpect(jsonPath("$.quantity").value(2))
        .andExpect(jsonPath("$.currency").value("USD"))
        .andExpect(jsonPath("$.status").value("CONFIRMED"));

    mockMvc
        .perform(get("/api/v1/orders/ord-42").accept(MediaType.APPLICATION_JSON))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.id").value("ord-42"))
        .andExpect(jsonPath("$.status").value("CONFIRMED"));
  }

  @Test
  void createsAndFetchesOrderAsProtobuf() throws Exception {
    when(orderService.createOrder("SKU-WIDGET", 2, "USD")).thenReturn(SAMPLE_ORDER);
    when(orderService.getOrder("ord-42")).thenReturn(SAMPLE_ORDER);

    OrderProto.OrderRequest request =
        OrderProto.OrderRequest.newBuilder()
            .setSku("SKU-WIDGET")
            .setQuantity(2)
            .setCurrency("USD")
            .build();
    OrderProto.OrderResponse expected =
        OrderProto.OrderResponse.newBuilder()
            .setId("ord-42")
            .setSku("SKU-WIDGET")
            .setQuantity(2)
            .setCurrency("USD")
            .setStatus("CONFIRMED")
            .build();

    mockMvc
        .perform(post("/api/v1/orders").with(protobufBody(request)))
        .andExpect(status().isCreated())
        .andExpect(header().string("Location", "/api/v1/orders/ord-42"))
        .andExpect(protobufEquals(expected));

    mockMvc
        .perform(get("/api/v1/orders/ord-42").with(acceptProtobuf()))
        .andExpect(status().isOk())
        .andExpect(protobufEquals(expected));
  }

  @Test
  void returnsRfc7807ProblemDetailOnValidationAndNotFoundErrors() throws Exception {
    when(orderService.getOrder("missing-id")).thenThrow(new OrderNotFoundException("missing-id"));

    mockMvc
        .perform(
            post("/api/v1/orders")
                .contentType(MediaType.APPLICATION_JSON)
                .content(
                    """
                    {"sku":"","quantity":0,"currency":"US"}
                    """))
        .andExpect(isProblemDetail(HttpStatus.BAD_REQUEST))
        .andExpect(hasFieldError("sku"))
        .andExpect(hasFieldError("quantity"))
        .andExpect(hasFieldError("currency"));

    mockMvc
        .perform(get("/api/v1/orders/missing-id").accept(MediaType.APPLICATION_JSON))
        .andExpect(isProblemDetail(HttpStatus.NOT_FOUND));
  }
}
