package io.github.gsswain.starters.webflux;

import io.micrometer.context.ContextRegistry;
import org.springframework.beans.factory.InitializingBean;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication.Type;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import reactor.core.publisher.Hooks;

/**
 * Enables Reactor automatic context propagation so Micrometer/OpenTelemetry trace context and SLF4J
 * MDC fields propagate transparently across {@code Mono}/{@code Flux} operators and scheduler hops.
 */
@AutoConfiguration
@ConditionalOnWebApplication(type = Type.REACTIVE)
@ConditionalOnClass({Hooks.class, ContextRegistry.class})
@EnableConfigurationProperties(WebFluxStarterProperties.class)
@ConditionalOnProperty(
    prefix = "gsswain.webflux.context-propagation",
    name = "enabled",
    havingValue = "true",
    matchIfMissing = true)
public class WebFluxContextPropagationAutoConfiguration {

  /**
   * Activates {@link Hooks#enableAutomaticContextPropagation()} during context startup.
   *
   * @return initializing bean hook
   */
  @Bean
  @ConditionalOnMissingBean(name = "gsswainReactorContextPropagationInitializer")
  public InitializingBean gsswainReactorContextPropagationInitializer() {
    return Hooks::enableAutomaticContextPropagation;
  }
}
