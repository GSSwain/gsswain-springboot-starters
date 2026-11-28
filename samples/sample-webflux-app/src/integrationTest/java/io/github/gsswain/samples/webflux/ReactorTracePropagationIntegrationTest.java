package io.github.gsswain.samples.webflux;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.pubsub.test.EnablePubSubEmulatorTest;
import io.github.gsswain.starters.spanner.test.EnableSpannerEmulatorTest;
import io.github.gsswain.starters.webclient.test.EnableWireMockContainer;
import io.github.gsswain.starters.webflux.test.ReactiveContextPropagationAssertions;
import io.github.gsswain.starters.webflux.test.WebFluxIntegrationTest;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.context.ActiveProfiles;

@WebFluxIntegrationTest
@ActiveProfiles("test")
@EnableSpannerEmulatorTest
@EnablePubSubEmulatorTest(
    topics = {"ledger-events"},
    subscriptions = {"ledger-events-sub:ledger-events"})
@EnableWireMockContainer(
    clientNames = {"enrichment"},
    reuse = false)
class ReactorTracePropagationIntegrationTest {

  @LocalServerPort int port;

  @Test
  void propagatesIncomingW3cTraceparentAcrossReactorBoundedElasticIntoTracerAndMdc()
      throws Exception {
    String traceparent = "00-777788889999aaaabbbbccccddddeeee-00f067aa0ba902b7-01";
    String expectedTraceId =
        ReactiveContextPropagationAssertions.requireValidTraceparentAndExtractTraceId(traceparent);

    HttpClient client = HttpClient.newBuilder().version(HttpClient.Version.HTTP_2).build();
    HttpResponse<String> resp =
        client.send(
            HttpRequest.newBuilder(
                    URI.create("http://localhost:" + port + "/api/v1/events/trace-check"))
                .header("traceparent", traceparent)
                .GET()
                .build(),
            HttpResponse.BodyHandlers.ofString());

    assertThat(resp.statusCode()).isEqualTo(200);
    assertThat(resp.version()).isEqualTo(HttpClient.Version.HTTP_2);
    assertThat(resp.body())
        .contains("\"tracerTraceId\":\"" + expectedTraceId + "\"")
        .contains("\"mdcTraceId\":\"" + expectedTraceId + "\"")
        .containsIgnoringCase("boundedElastic-");
  }
}
