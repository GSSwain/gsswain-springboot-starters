package io.github.gsswain.starters.webflux;

import io.micrometer.tracing.Tracer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebExceptionHandler;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

/**
 * Fallback {@link WebExceptionHandler} registered at {@code @Order(-2)} to convert functional
 * {@code RouterFunction} and filter-level exceptions into RFC 7807 {@code application/problem+json}
 * responses using Jackson 3.
 */
@Order(-2)
public class FunctionalErrorWebExceptionHandler implements WebExceptionHandler, Ordered {

  private static final Logger log =
      LoggerFactory.getLogger(FunctionalErrorWebExceptionHandler.class);

  private final WebFluxStarterProperties properties;
  private final ObjectProvider<Tracer> tracerProvider;
  private final JsonMapper jsonMapper;

  public FunctionalErrorWebExceptionHandler(
      WebFluxStarterProperties properties,
      ObjectProvider<Tracer> tracerProvider,
      JsonMapper jsonMapper) {
    this.properties = properties;
    this.tracerProvider = tracerProvider;
    this.jsonMapper = jsonMapper;
  }

  @Override
  public Mono<Void> handle(ServerWebExchange exchange, Throwable ex) {
    ServerHttpResponse response = exchange.getResponse();
    if (response.isCommitted()) {
      return Mono.error(ex);
    }

    HttpStatusCode status;
    ProblemDetail problem;
    if (ex instanceof ResponseStatusException rse) {
      status = rse.getStatusCode();
      problem = rse.getBody();
      if (problem.getDetail() == null && rse.getReason() != null) {
        problem.setDetail(rse.getReason());
      }
    } else {
      log.error(
          "Unhandled functional WebFlux exception on path {}",
          exchange.getRequest().getPath().value(),
          ex);
      status = HttpStatus.INTERNAL_SERVER_ERROR;
      problem =
          ProblemDetail.forStatusAndDetail(
              HttpStatus.INTERNAL_SERVER_ERROR,
              GlobalReactiveExceptionHandler.GENERIC_ERROR_DETAIL);
      problem.setTitle(HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase());
      if (properties.problemDetails().includeStacktrace()) {
        problem.setProperty("exception", ex.getClass().getName());
      }
    }

    GlobalReactiveExceptionHandler.enrich(problem, exchange, properties, tracerProvider);

    byte[] json = jsonMapper.writeValueAsBytes(problem);
    response.setStatusCode(status);
    response.getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
    DataBuffer buffer = response.bufferFactory().wrap(json);
    return response.writeWith(Mono.just(buffer));
  }

  @Override
  public int getOrder() {
    return -2;
  }
}
