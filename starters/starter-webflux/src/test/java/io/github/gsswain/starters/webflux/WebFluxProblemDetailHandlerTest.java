package io.github.gsswain.starters.webflux;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.server.ResponseStatusException;
import reactor.test.StepVerifier;
import tools.jackson.databind.json.JsonMapper;

class WebFluxProblemDetailHandlerTest {

  @Test
  void globalReactiveHandlerCoversValidationConstraintStatusAndUnhandledErrors() {
    var props =
        new WebFluxStarterProperties(
            null, null, null, new WebFluxStarterProperties.ProblemDetails(true, true, false), null);
    var handler =
        new GlobalReactiveExceptionHandler(
            props, tracerProviderWithTraceId("abcdef0123456789abcdef0123456789"));

    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.post("/reactive/orders"));

    var binding = new BeanPropertyBindingResult(new Object(), "req");
    binding.addError(new FieldError("req", "amount", "must be positive"));
    binding.addError(new FieldError("req", "code", null, false, null, null, null));
    var bindEx = new WebExchangeBindException(null, binding);

    StepVerifier.create(
            handler.handleWebExchangeBindException(
                bindEx, new HttpHeaders(), HttpStatus.BAD_REQUEST, exchange))
        .assertNext(resp -> {
          assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
          ProblemDetail pd = (ProblemDetail) resp.getBody();
          assertThat(pd.getTitle()).isEqualTo("Validation Error");
          assertThat(pd.getProperties().get("traceId"))
              .isEqualTo("abcdef0123456789abcdef0123456789");
          assertThat(pd.getInstance().toString()).isEqualTo("/reactive/orders");
        })
        .verifyComplete();

    @SuppressWarnings("unchecked")
    ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
    Path path = mock(Path.class);
    when(path.toString()).thenReturn("id");
    when(violation.getPropertyPath()).thenReturn(path);
    when(violation.getMessage()).thenReturn("invalid");

    StepVerifier.create(
            handler.handleConstraintViolation(
                new ConstraintViolationException(Set.of(violation)), exchange))
        .assertNext(resp -> {
          assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
          assertThat(resp.getBody().getDetail()).isEqualTo("Constraint violation");
        })
        .verifyComplete();

    StepVerifier.create(
            handler.handleException(
                new ResponseStatusException(HttpStatus.NOT_FOUND, "missing"), exchange))
        .assertNext(resp -> {
          assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
          ProblemDetail pd = (ProblemDetail) resp.getBody();
          assertThat(pd.getDetail()).isEqualTo("missing");
          assertThat(pd.getProperties()).containsKey("timestamp");
        })
        .verifyComplete();

    StepVerifier.create(
            handler.handleUnhandledException(new IllegalStateException("secret"), exchange))
        .assertNext(resp -> {
          assertThat(resp.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
          assertThat(resp.getBody().getDetail()).isEqualTo("An unexpected internal error occurred");
          assertThat(resp.getBody().getProperties()).doesNotContainKey("exception");
        })
        .verifyComplete();

    var debugProps =
        new WebFluxStarterProperties(
            null, null, null, new WebFluxStarterProperties.ProblemDetails(true, false, true), null);
    var debugHandler =
        new GlobalReactiveExceptionHandler(
            debugProps, new StaticListableBeanFactory().getBeanProvider(Tracer.class));
    StepVerifier.create(debugHandler.handleUnhandledException(new RuntimeException("boom"), null))
        .assertNext(resp ->
            assertThat(resp.getBody().getProperties())
                .containsEntry("exception", RuntimeException.class.getName())
                .doesNotContainKey("traceId"))
        .verifyComplete();
  }

  @Test
  void functionalWebExceptionHandlerWritesProblemDetailJson() {
    var props =
        new WebFluxStarterProperties(
            null, null, null, new WebFluxStarterProperties.ProblemDetails(true, true, true), null);
    var handler =
        new FunctionalErrorWebExceptionHandler(
            props,
            tracerProviderWithTraceId("11112222333344445555666677778888"),
            JsonMapper.builder().build());

    assertThat(handler.getOrder()).isEqualTo(-2);

    MockServerWebExchange exchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/fn/boom"));
    StepVerifier.create(handler.handle(exchange, new IllegalStateException("fn-boom")))
        .verifyComplete();

    assertThat(exchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(exchange.getResponse().getHeaders().getContentType())
        .isEqualTo(MediaType.APPLICATION_PROBLEM_JSON);
    String body = exchange.getResponse().getBodyAsString().block();
    assertThat(body)
        .contains("An unexpected internal error occurred")
        .contains("11112222333344445555666677778888")
        .contains(IllegalStateException.class.getName());

    MockServerWebExchange notFoundExchange =
        MockServerWebExchange.from(MockServerHttpRequest.get("/fn/missing"));
    StepVerifier.create(
            handler.handle(
                notFoundExchange, new ResponseStatusException(HttpStatus.NOT_FOUND, "not here")))
        .verifyComplete();
    assertThat(notFoundExchange.getResponse().getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(notFoundExchange.getResponse().getBodyAsString().block()).contains("not here");
  }

  private static ObjectProvider<Tracer> tracerProviderWithTraceId(String traceId) {
    Tracer tracer = mock(Tracer.class);
    Span span = mock(Span.class);
    TraceContext ctx = mock(TraceContext.class);
    when(ctx.traceId()).thenReturn(traceId);
    when(span.context()).thenReturn(ctx);
    when(tracer.currentSpan()).thenReturn(span);
    StaticListableBeanFactory bf = new StaticListableBeanFactory();
    bf.addBean("tracer", tracer);
    return bf.getBeanProvider(Tracer.class);
  }
}
