package io.github.gsswain.starters.web;

import io.micrometer.tracing.Tracer;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;

/** Auto-configures RFC 7807 / RFC 9457 global exception handling for Spring MVC applications. */
@AutoConfiguration(
    beforeName = "org.springframework.boot.webmvc.autoconfigure.WebMvcAutoConfiguration")
@ConditionalOnWebApplication(type = Type.SERVLET)
@EnableConfigurationProperties(WebStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.web.problem-details",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebProblemDetailAutoConfiguration {

  /**
   * Registers the fallback {@link GlobalWebExceptionHandler} unless the consumer provides one.
   *
   * @param properties web starter configuration properties
   * @param tracerProvider optional Micrometer tracer for {@code traceId} enrichment
   * @return global MVC exception handler
   */
  @Bean
  @ConditionalOnMissingBean
  public GlobalWebExceptionHandler globalWebExceptionHandler(
      WebStarterProperties properties, ObjectProvider<Tracer> tracerProvider) {
    return new GlobalWebExceptionHandler(properties, tracerProvider);
  }
}
