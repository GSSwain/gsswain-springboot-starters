package io.github.gsswain.starters.pubsub.test;

import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Inherited;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.autoconfigure.ImportAutoConfiguration;
import org.springframework.test.context.TestPropertySource;

/**
 * Enables zero-boilerplate Google Cloud Pub/Sub emulator Testcontainers auto-configuration on a
 * test class and optionally declares inline topics and subscriptions to bootstrap before tests run.
 */
@Target(ElementType.TYPE)
@Retention(RetentionPolicy.RUNTIME)
@Documented
@Inherited
@ImportAutoConfiguration({
  PubSubTestcontainersAutoConfiguration.class,
  PubSubEmulatorBootstrapperAutoConfiguration.class
})
@TestPropertySource(properties = "gsswain.pubsub.test.enabled=true")
@ExtendWith(PubSubEmulatorTestExtension.class)
public @interface EnablePubSubEmulatorTest {

  /**
   * Optional inline topic names merged with {@code gsswain.pubsub.test.topics} and created
   * idempotently.
   *
   * @return topic names
   */
  String[] topics() default {};

  /**
   * Optional inline {@code "subscriptionName:topicName"} bindings merged with {@code
   * gsswain.pubsub.test.subscriptions} and created idempotently.
   *
   * @return subscription bindings
   */
  String[] subscriptions() default {};
}
