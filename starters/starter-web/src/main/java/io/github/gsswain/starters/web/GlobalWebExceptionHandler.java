package io.github.gsswain.starters.web;

import io.micrometer.tracing.Span;
import io.micrometer.tracing.Tracer;
import jakarta.servlet.http.HttpServletRequest;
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
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Global Spring MVC exception handler producing RFC 7807 / RFC 9457 {@link ProblemDetail} responses
 * enriched with {@code timestamp} and optional Micrometer {@code traceId}, without exposing
 * internal stack traces by default.
 */
@RestControllerAdvice
@Order(Ordered.LOWEST_PRECEDENCE)
public class GlobalWebExceptionHandler extends ResponseEntityExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalWebExceptionHandler.class);
  private static final String GENERIC_ERROR_DETAIL = "An unexpected internal error occurred";

  private final WebStarterProperties properties;
  private final ObjectProvider<Tracer> tracerProvider;

  public GlobalWebExceptionHandler(
      WebStarterProperties properties, ObjectProvider<Tracer> tracerProvider) {
    this.properties = properties;
    this.tracerProvider = tracerProvider;
  }

  @Override
  protected ResponseEntity<Object> handleMethodArgumentNotValid(
      MethodArgumentNotValidException ex,
      HttpHeaders headers,
      HttpStatusCode status,
      WebRequest request) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Validation failed");
    problem.setTitle("Validation Error");
    List<Map<String, String>> fieldErrors =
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
    problem.setProperty("errors", fieldErrors);
    enrich(problem, extractRequestUri(request));
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).headers(headers).body(problem);
  }

  @Override
  protected ResponseEntity<Object> createResponseEntity(
      Object body, HttpHeaders headers, HttpStatusCode statusCode, WebRequest request) {
    if (body instanceof ProblemDetail problem) {
      enrich(problem, extractRequestUri(request));
    }
    return super.createResponseEntity(body, headers, statusCode, request);
  }

  /**
   * Handles Jakarta Bean Validation {@link ConstraintViolationException}.
   *
   * @param ex constraint violation exception
   * @param request current servlet request
   * @return 400 Bad Request ProblemDetail response
   */
  @ExceptionHandler(ConstraintViolationException.class)
  public ResponseEntity<ProblemDetail> handleConstraintViolation(
      ConstraintViolationException ex, HttpServletRequest request) {
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.BAD_REQUEST, "Constraint violation");
    problem.setTitle("Validation Error");
    List<Map<String, String>> violations =
        ex.getConstraintViolations().stream()
            .map(v -> {
              Map<String, String> entry = new LinkedHashMap<>();
              entry.put("field", v.getPropertyPath().toString());
              entry.put("message", v.getMessage() != null ? v.getMessage() : "invalid value");
              return entry;
            })
            .toList();
    problem.setProperty("errors", violations);
    enrich(problem, request != null ? request.getRequestURI() : null);
    return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(problem);
  }

  /**
   * Handles explicit {@link ResponseStatusException} errors.
   *
   * @param ex response status exception
   * @param request current servlet request
   * @return ProblemDetail response matching the exception status code
   */
  @ExceptionHandler(ResponseStatusException.class)
  public ResponseEntity<ProblemDetail> handleResponseStatus(
      ResponseStatusException ex, HttpServletRequest request) {
    ProblemDetail problem = ex.getBody();
    if (problem.getDetail() == null && ex.getReason() != null) {
      problem.setDetail(ex.getReason());
    }
    enrich(problem, request != null ? request.getRequestURI() : null);
    return ResponseEntity.status(ex.getStatusCode()).body(problem);
  }

  /**
   * Catches all unhandled exceptions and returns a safe RFC 7807 500 response.
   *
   * @param ex unhandled exception
   * @param request current servlet request
   * @return 500 Internal Server Error ProblemDetail response
   */
  @ExceptionHandler(Exception.class)
  public ResponseEntity<ProblemDetail> handleUnhandledException(
      Exception ex, HttpServletRequest request) {
    log.error(
        "Unhandled MVC exception on path {}", request != null ? request.getRequestURI() : "", ex);
    ProblemDetail problem =
        ProblemDetail.forStatusAndDetail(HttpStatus.INTERNAL_SERVER_ERROR, GENERIC_ERROR_DETAIL);
    problem.setTitle(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase());
    if (properties.problemDetails().includeStacktrace()) {
      problem.setProperty("exception", ex.getClass().getName());
    }
    enrich(problem, request != null ? request.getRequestURI() : null);
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(problem);
  }

  private void enrich(ProblemDetail problem, String requestUri) {
    if (problem.getInstance() == null && requestUri != null && !requestUri.isBlank()) {
      problem.setInstance(URI.create(requestUri));
    }
    problem.setProperty("timestamp", Instant.now().toString());
    if (properties.problemDetails().includeTraceId()) {
      Tracer tracer = tracerProvider.getIfAvailable();
      Span currentSpan = tracer != null ? tracer.currentSpan() : null;
      if (currentSpan != null && currentSpan.context() != null) {
        problem.setProperty("traceId", currentSpan.context().traceId());
      }
    }
  }

  private static String extractRequestUri(WebRequest request) {
    if (request instanceof ServletWebRequest servletWebRequest) {
      return servletWebRequest.getRequest().getRequestURI();
    }
    return null;
  }
}
