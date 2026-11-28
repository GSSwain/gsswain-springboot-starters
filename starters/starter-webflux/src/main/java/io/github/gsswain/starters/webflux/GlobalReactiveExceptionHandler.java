package io.github.gsswain.starters.webflux;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.validation.ConstraintViolationException;
import java.net.URI;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.bind.support.WebExchangeBindException;
import org.springframework.web.reactive.result.method.annotation.ResponseEntityExceptionHandler;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * Global reactive {@code @RestControllerAdvice} producing RFC 7807 {@link ProblemDetail} responses
 * enriched with {@code timestamp} and optional Micrometer {@code traceId}.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalReactiveExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalReactiveExceptionHandler.class);
  static final String GENERIC_ERROR_DETAIL = "An unexpected internal error occurred";

  private final WebFluxStarterProperties properties;
  private final ObjectProvider<Tracer> tracerProvider;

  public GlobalReactiveExceptionHandler(
      WebFluxStarterProperties properties, ObjectProvider<Tracer> tracerProvider) {
    this.properties = properties;
    this.tracerProvider = tracerProvider;
  }

  @Override
  protected Mono<ResponseEntity<Object>> handleWebExchangeBindException(
      WebExchangeBindException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      ServerWebExchange exchange) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
    problem.setTitle("Validation Error");
    List<Map<String, String>> errors =
        ex.getBindingResult().getFieldErrors().stream()
            .map(err -> {
              Map<String, String> entry = new LinkedHashMap<>();
              entry.put("field", err.getField());
              entry.put(
                  "message",
                  err.getDefaultMessage() != null ? err.getDefaultMessage() : "invalid value");
              return entry;
            })
            .toList();
    problem.setProperty("errors", errors);
    enrich(problem, exchange, properties, tracerProvider);
    return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(problem));
  }

  @ExceptionHandler(ConstraintViolationException.class)
  public Mono<ResponseEntity<ProblemDetail>> handleConstraintViolation(
      ConstraintViolationException ex, ServerWebExchange exchange) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Constraint violation");
    problem.setTitle("Validation Error");
    List<Map<String, String>> errors =
        ex.getConstraintViolations().stream()
            .map(v -> {
              Map<String, String> entry = new LinkedHashMap<>();
              entry.put("field", v.getPropertyPath().toString());
              entry.put("message", v.getMessage() != null ? v.getMessage() : "invalid value");
              return entry;
            })
            .toList();
    problem.setProperty("errors", errors);
    enrich(problem, exchange, properties, tracerProvider);
    return Mono.just(ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem));
  }

  @Override
  protected Mono<ResponseEntity<Object>> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode status, ServerWebExchange exchange) {
    if (body instanceof ProblemDetail problem) {
      enrich(problem, exchange, properties, tracerProvider);
    }
    return super.createResponseEntity(body, headers, status, exchange);
  }

  @ExceptionHandler(Exception.class)
  public Mono<ResponseEntity<ProblemDetail>> handleUnhandledException(
      Exception ex, ServerWebExchange exchange) {
    String path = exchange != null ? exchange.getRequest().getPath().value() : "";
    log.error("Unhandled WebFlux exception on path {}", path, ex);
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, GENERIC_ERROR_DETAIL);
    problem.setTitle(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase());
    if (properties.problemDetails().includeStacktrace()) {
      problem.setProperty("exception", ex.getClass().getName());
    }
    enrich(problem, exchange, properties, tracerProvider);
    return Mono.just(ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem));
  }

  static void enrich(
      ProblemDetail problem,
      ServerWebExchange exchange,
      WebFluxStarterProperties properties,
      ObjectProvider<Tracer> tracerProvider) {
    if (problem.getInstance() == null && exchange != null) {
      String path = exchange.getRequest().getPath().value();
      if (!path.isBlank()) {
        problem.setInstance(URI.create(path));
      }
    }
    problem.setProperty("timestamp", Instant.now().toString());
    if (properties.problemDetails().includeTraceId()) {
      Tracer tracer = tracerProvider.getIfAvailable();
      Span span = tracer != null ? tracer.currentSpan() : null;
      if (span != null && span.context() != null) {
        problem.setProperty("traceId", span.context().traceId());
      }
    }
  }
}
