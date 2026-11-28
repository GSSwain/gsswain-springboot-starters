package io.github.gsswain.starters.webflux.test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import io.micrometer.context.ContextRegistry;
import org.junit.jupiter.api.Test;
import org.slf4j.MDC;
import reactor.core.publisher.Hooks;
import reactor.core.publisher.Mono;

class ReactiveContextPropagationAssertionsTest {

  @Test
  void assertsMdcPropagationAndValidatesW3cTraceparent() {
    ContextRegistry.getInstance()
        .registerThreadLocalAccessor(
            "test-mdc-traceId",
            () -> MDC.get("traceId"),
            val -> MDC.put("traceId", val),
            () -> MDC.remove("traceId"));
    Hooks.enableAutomaticContextPropagation();

    ReactiveContextPropagationAssertions.assertMdcPreservedAcrossHop(
        "traceId",
        "4bf92f3577b34da6a3ce929d0e0e4736",
        Mono.defer(() -> Mono.justOrEmpty(MDC.get("traceId"))).contextCapture());

    // Verify previous MDC value restoration branch
    MDC.put("traceId", "previous-value");
    try {
      ReactiveContextPropagationAssertions.assertMdcPreservedAcrossHop(
          "traceId",
          "aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
          Mono.defer(() -> Mono.justOrEmpty(MDC.get("traceId"))).contextCapture());
      assertThat(MDC.get("traceId")).isEqualTo("previous-value");
    } finally {
      MDC.remove("traceId");
    }

    String extracted =
        ReactiveContextPropagationAssertions.requireValidTraceparentAndExtractTraceId(
            "00-4bf92f3577b34da6a3ce929d0e0e4736-00f067aa0ba902b7-01");
    assertThat(extracted).isEqualTo("4bf92f3577b34da6a3ce929d0e0e4736");

    assertThatThrownBy(() ->
            ReactiveContextPropagationAssertions.requireValidTraceparentAndExtractTraceId(
                "invalid-header"))
        .isInstanceOf(AssertionError.class);
  }
}
