package io.github.gsswain.starters.webflux;

import io.micrometer.tracing.Tracer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import tools.jackson.databind.json.JsonMapper;

/**
 * Auto-configures RFC 7807 / RFC 9457 error handling for both annotated WebFlux controllers and
 * functional {@code RouterFunction} endpoints.
 */
@AutoConfiguration(
    beforeName = "org.springframework.boot.webflux.autoconfigure.WebFluxAutoConfiguration")
@ConditionalOnWebApplication(type = Type.REACTIVE)
@EnableConfigurationProperties(WebFluxStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.webflux.problem-details",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebFluxProblemDetailAutoConfiguration {

  @Bean
  @ConditionalOnMissingBean
  public GlobalReactiveExceptionHandler globalReactiveExceptionHandler(
      WebFluxStarterProperties properties, ObjectProvider<Tracer> tracerProvider) {
    return new GlobalReactiveExceptionHandler(properties, tracerProvider);
  }

  @Bean
  @ConditionalOnMissingBean
  public FunctionalErrorWebExceptionHandler functionalErrorWebExceptionHandler(
      WebFluxStarterProperties properties,
      ObjectProvider<Tracer> tracerProvider,
      ObjectProvider<JsonMapper> jsonMapperProvider) {
    JsonMapper mapper = jsonMapperProvider.getIfAvailable(() -> JsonMapper.builder().build());
    return new FunctionalErrorWebExceptionHandler(properties, tracerProvider, mapper);
  }
}
