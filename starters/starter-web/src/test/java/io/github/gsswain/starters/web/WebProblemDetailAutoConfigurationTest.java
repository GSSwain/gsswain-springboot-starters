package io.github.gsswain.starters.web;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.TraceContext;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.ConstraintViolationException;
import jakarta.validation.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.support.StaticListableBeanFactory;
import org.springframework.boot.autoconfigure.AutoConfigurations;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.context.runner.WebApplicationContextRunner;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;

class WebProblemDetailAutoConfigurationTest {

  private final WebApplicationContextRunner webRunner =
      new WebApplicationContextRunner()
          .withConfiguration(AutoConfigurations.of(WebProblemDetailAutoConfiguration.class));

  @Test
  void registersGlobalWebExceptionHandlerByDefaultInServletContext() {
    webRunner.run(context -> assertThat(context).hasSingleBean(GlobalWebExceptionHandler.class));
  }

  @Test
  void backsOffWhenDisabledOrNonServletContext() {
    webRunner
        .withPropertyValues("gsswain.web.problem-details.enabled=false")
        .run(context -> assertThat(context).doesNotHaveBean(GlobalWebExceptionHandler.class));

    new ApplicationContextRunner()
        .withConfiguration(AutoConfigurations.of(WebProblemDetailAutoConfiguration.class))
        .run(context -> assertThat(context).doesNotHaveBean(GlobalWebExceptionHandler.class));
  }

  @Test
  void handlesValidationAndConstraintViolationsWithStructuredErrorsAndTraceId() {
    GlobalWebExceptionHandler handler =
        new GlobalWebExceptionHandler(
            new WebStarterProperties(
                null, null, new WebStarterProperties.ProblemDetails(true, true, false)),
            tracerProviderWithTraceId("0123456789abcdef0123456789abcdef"));

    var binding = new BeanPropertyBindingResult(new Object(), "order");
    binding.addError(new FieldError("order", "sku", "must not be blank"));
    binding.addError(new FieldError("order", "qty", null, false, null, null, null));
    var invalidEx = new MethodArgumentNotValidException(null, binding);

    MockHttpServletRequest req = new MockHttpServletRequest("POST", "/api/orders");
    ResponseEntity<Object> invalidResp =
        handler.handleMethodArgumentNotValid(
            invalidEx, new HttpHeaders(), HttpStatus.BAD_REQUEST, new ServletWebRequest(req));

    assertThat(invalidResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    ProblemDetail pd = (ProblemDetail) invalidResp.getBody();
    assertThat(pd).isNotNull();
    assertThat(pd.getTitle()).isEqualTo("Validation Error");
    assertThat(pd.getInstance().toString()).isEqualTo("/api/orders");
    assertThat(pd.getProperties()).containsKey("timestamp");
    assertThat(pd.getProperties().get("traceId")).isEqualTo("0123456789abcdef0123456789abcdef");
    @SuppressWarnings("unchecked")
    List<Map<String, String>> errors = (List<Map<String, String>>) pd.getProperties().get("errors");
    assertThat(errors).hasSize(2);
    assertThat(errors.get(0))
        .containsEntry("field", "sku")
        .containsEntry("message", "must not be blank");
    assertThat(errors.get(1))
        .containsEntry("field", "qty")
        .containsEntry("message", "invalid value");

    @SuppressWarnings("unchecked")
    ConstraintViolation<Object> violation = mock(ConstraintViolation.class);
    Path path = mock(Path.class);
    when(path.toString()).thenReturn("id");
    when(violation.getPropertyPath()).thenReturn(path);
    when(violation.getMessage()).thenReturn("must be positive");

    ResponseEntity<ProblemDetail> cvResp =
        handler.handleConstraintViolation(new ConstraintViolationException(Set.of(violation)), req);
    assertThat(cvResp.getStatusCode()).isEqualTo(HttpStatus.BAD_REQUEST);
    assertThat(cvResp.getBody().getDetail()).isEqualTo("Constraint violation");
    assertThat(cvResp.getBody().getProperties()).containsKey("errors");
  }

  @Test
  void handlesResponseStatusAndUnhandledExceptionsWithoutLeakingInternals() {
    GlobalWebExceptionHandler safeHandler =
        new GlobalWebExceptionHandler(
            new WebStarterProperties(
                null, null, new WebStarterProperties.ProblemDetails(true, false, false)),
            emptyTracerProvider());

    MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/items/99");
    ResponseEntity<ProblemDetail> notFound =
        safeHandler.handleResponseStatus(
            new ResponseStatusException(HttpStatus.NOT_FOUND, "Item 99 missing"), req);
    assertThat(notFound.getStatusCode()).isEqualTo(HttpStatus.NOT_FOUND);
    assertThat(notFound.getBody().getDetail()).isEqualTo("Item 99 missing");
    assertThat(notFound.getBody().getProperties()).doesNotContainKey("traceId");

    ResponseEntity<ProblemDetail> internal =
        safeHandler.handleUnhandledException(new IllegalStateException("secret sql detail"), req);
    assertThat(internal.getStatusCode()).isEqualTo(HttpStatus.INTERNAL_SERVER_ERROR);
    assertThat(internal.getBody().getDetail()).isEqualTo("An unexpected internal error occurred");
    assertThat(internal.getBody().getProperties()).doesNotContainKey("exception");

    GlobalWebExceptionHandler debugHandler =
        new GlobalWebExceptionHandler(
            new WebStarterProperties(
                null, null, new WebStarterProperties.ProblemDetails(true, true, true)),
            emptyTracerProvider());
    ResponseEntity<ProblemDetail> debugResp =
        debugHandler.handleUnhandledException(new IllegalArgumentException("boom"), null);
    assertThat(debugResp.getBody().getProperties())
        .containsEntry("exception", IllegalArgumentException.class.getName());

    ProblemDetail body = ProblemDetail.forStatus(HttpStatus.METHOD_NOT_ALLOWED);
    WebRequest nonServletReq = mock(WebRequest.class);
    ResponseEntity<Object> wrapped =
        safeHandler.createResponseEntity(
            body, new HttpHeaders(), HttpStatus.METHOD_NOT_ALLOWED, nonServletReq);
    assertThat(((ProblemDetail) wrapped.getBody()).getProperties()).containsKey("timestamp");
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

  private static ObjectProvider<Tracer> emptyTracerProvider() {
    return new StaticListableBeanFactory().getBeanProvider(Tracer.class);
  }
}
