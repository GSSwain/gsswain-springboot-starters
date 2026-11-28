package io.github.gsswain.samples.webflux;

import static org.mockito.Mockito.when;

import au.com.dius.pact.provider.junit5.HttpTestTarget;
import au.com.dius.pact.provider.junit5.PactVerificationContext;
import au.com.dius.pact.provider.junit5.PactVerificationInvocationContextProvider;
import au.com.dius.pact.provider.junitsupport.Provider;
import au.com.dius.pact.provider.junitsupport.State;
import au.com.dius.pact.provider.junitsupport.loader.PactFolder;
import io.github.gsswain.samples.webflux.api.EventController;
import io.github.gsswain.samples.webflux.domain.LedgerEvent;
import io.github.gsswain.samples.webflux.service.EventLedgerService;
import java.time.Instant;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.TestTemplate;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import reactor.core.publisher.Mono;

@Provider("event-ledger-service")
@PactFolder("pacts")
@SpringBootTest(
    classes = EventPactProviderTest.PactProviderApp.class,
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = {
      "gsswain.spanner.enabled=false",
      "gsswain.spanner.test.enabled=false",
      "gsswain.pubsub.enabled=false",
      "gsswain.pubsub.test.enabled=false",
      "spring.cloud.gcp.spanner.enabled=false",
      "spring.cloud.gcp.pubsub.enabled=false",
      "spring.cloud.gcp.core.enabled=false"
    })
class EventPactProviderTest {

  @SpringBootApplication(scanBasePackageClasses = EventController.class)
  @Import(EventController.class)
  static class PactProviderApp {}

  @LocalServerPort int port;
  @MockitoBean EventLedgerService eventLedgerService;

  @BeforeEach
  void configureTarget(PactVerificationContext context) {
    context.setTarget(new HttpTestTarget("localhost", port));
  }

  @State("ledger event evt-pact-1 exists")
  void setupExistingEvent() {
    when(eventLedgerService.getEvent("evt-pact-1"))
        .thenReturn(
            Mono.just(
                new LedgerEvent(
                    "evt-pact-1",
                    "PAYMENT_SETTLED",
                    "gold-tier",
                    "{\"amount\":1250}",
                    Instant.parse("2026-11-26T10:00:00Z"))));
  }

  @TestTemplate
  @ExtendWith(PactVerificationInvocationContextProvider.class)
  void verifyPactInteraction(PactVerificationContext context) {
    context.verifyInteraction();
  }
}
