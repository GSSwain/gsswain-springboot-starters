package io.github.gsswain.starters.webclient.test;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;

/**
 * Enables a Testcontainers-managed {@link WireMockTestContainer} for a JUnit 6 test class,
 * automatically injecting {@code WireMock} / {@code WireMockTestContainer} parameters and binding
 * {@code gsswain.webclient.clients.<name>.base-url} properties for every listed client name.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@ExtendWith(WireMockContainerExtension.class)
public @interface EnableWireMockContainer {

  /**
   * Named clients under {@code gsswain.webclient.clients.<name>.base-url} to point at this WireMock
   * container.
   *
   * @return client names
   */
  String[] clientNames() default {};

  /**
   * Whether Testcontainers container reuse should be enabled.
   *
   * @return {@code true} to enable container reuse
   */
  boolean reuse() default true;

  /**
   * Docker image to run for WireMock.
   *
   * @return WireMock Docker image
   */
  String image() default WireMockTestContainer.DEFAULT_IMAGE;
}
