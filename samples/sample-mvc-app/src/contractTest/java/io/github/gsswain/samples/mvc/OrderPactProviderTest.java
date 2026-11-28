package io.github.gsswain.samples.mvc;

import static org.mockito.Mockito.when;

import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import au.com.dius.pact.provider.spring.spring7.PactVerificationSpring7Provider;
import au.com.dius.pact.provider.spring.spring7.Spring7MockMvcTestTarget;
import io.github.gsswain.samples.mvc.api.OrderController;
import io.github.gsswain.samples.mvc.domain.Order;
import io.github.gsswain.samples.mvc.domain.OrderStatus;
import io.github.gsswain.samples.mvc.service.OrderService;
import io.github.gsswain.starters.web.WebProblemDetailAutoConfiguration;
import io.github.gsswain.starters.web.WebProtobufAutoConfiguration;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

@Provider("order-service")
@PactFolder("pacts")
@WebMvcTest(OrderController.class)
@Import({WebProtobufAutoConfiguration.class, WebProblemDetailAutoConfiguration.class})
class OrderPactProviderTest {

  private static final Instant FIXED = Instant.parse("2026-11-26T10:00:00Z");

  @Autowired private MockMvc mockMvc;
  @MockitoBean private OrderService orderService;

  @BeforeEach
  void configureTarget(PactVerificationContext context) {
    context.setTarget(new Spring7MockMvcTestTarget(mockMvc));
  }

  @TestTemplate
  @ExtendWith(PactVerificationSpring7Provider.class)
  void verifyCheckoutUiPact(PactVerificationContext context) {
    context.verifyInteraction();
  }

  @State("order ord-100 exists")
  void orderExists() {
    when(orderService.getOrder("ord-100"))
        .thenReturn(new Order("ord-100", "SKU-100", 2, "USD", OrderStatus.CONFIRMED, FIXED));
  }

  @State("inventory is available for SKU-200")
  void inventoryAvailable() {
    when(orderService.createOrder("SKU-200", 1, "USD"))
        .thenReturn(new Order("ord-200", "SKU-200", 1, "USD", OrderStatus.CONFIRMED, FIXED));
  }
}
