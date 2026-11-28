package io.github.gsswain.starters.webflux.test;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.gsswain.starters.core.test.tracing.TracingTestSupport;
import java.util.Objects;
import org.slf4j.MDC;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;
import reactor.test.StepVerifier;

/**
 * Assertions for verifying Reactor automatic context propagation and W3C {@code traceparent} header
 * propagation across scheduler hops (e.g., {@link Schedulers#boundedElastic()}).
 */
public final class ReactiveContextPropagationAssertions {

  private ReactiveContextPropagationAssertions() {}

  /**
   * Verifies that an MDC value written before subscribing to a reactive pipeline is preserved after
   * switching onto {@link Schedulers#boundedElastic()}.
   *
   * @param mdcKey MDC key to assert (e.g., {@code "traceId"})
   * @param expectedValue expected MDC value
   * @param pipeline reactive pipeline whose output reads the MDC value after scheduler hop
   */
  public static void assertMdcPreservedAcrossHop(
      String mdcKey, String expectedValue, Mono<String> pipeline) {
    Objects.requireNonNull(mdcKey, "mdcKey must not be null");
    Objects.requireNonNull(expectedValue, "expectedValue must not be null");
    Objects.requireNonNull(pipeline, "pipeline must not be null");

    String previous = MDC.get(mdcKey);
    MDC.put(mdcKey, expectedValue);
    try {
      StepVerifier.create(pipeline.publishOn(Schedulers.boundedElastic()))
          .assertNext(actual -> assertThat(actual).isEqualTo(expectedValue))
          .verifyComplete();
    } finally {
      if (previous == null) {
        MDC.remove(mdcKey);
      } else {
        MDC.put(mdcKey, previous);
      }
    }
  }

  /**
   * Validates that {@code traceparent} conforms to the W3C Trace Context format and returns its
   * 32-hex-character trace ID.
   *
   * @param traceparent W3C traceparent header value
   * @return extracted 32-character trace ID
   */
  public static String requireValidTraceparentAndExtractTraceId(String traceparent) {
    assertThat(TracingTestSupport.isValidTraceparent(traceparent))
        .as("Header must be a valid W3C traceparent: %s", traceparent)
        .isTrue();
    return TracingTestSupport.extractTraceId(traceparent);
  }
}
