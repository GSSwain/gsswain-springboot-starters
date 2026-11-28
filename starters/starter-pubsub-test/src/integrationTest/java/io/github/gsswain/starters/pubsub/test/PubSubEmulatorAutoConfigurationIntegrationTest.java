package io.github.gsswain.starters.pubsub.test;

import static org.assertj.core.api.Assertions.assertThat;

import com.google.cloud.spring.pubsub.PubSubAdmin;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.testcontainers.gcloud.PubSubEmulatorContainer;

@SpringBootTest(
    classes = PubSubEmulatorAutoConfigurationIntegrationTest.TestApp.class,
    properties = {
      "gsswain.core.logging.format=CONSOLE",
      "gsswain.pubsub.test.topics[0]=prop-topic",
      "gsswain.pubsub.test.subscriptions.prop-sub=prop-topic"
    })
@EnablePubSubEmulatorTest(
    topics = {"inline-topic"},
    subscriptions = {"inline-sub:inline-topic"})
class PubSubEmulatorAutoConfigurationIntegrationTest {

  @Configuration
  @EnableAutoConfiguration
  static class TestApp {}

  @Autowired private PubSubEmulatorContainer container;
  @Autowired private PubSubAdmin pubSubAdmin;
  @Autowired private PubSubEmulatorBootstrapper bootstrapper;

  @Test
  void autoStartsEmulatorAndBootstrapsConfiguredAndInlineResourcesIdempotently() {
    assertThat(container.isRunning()).isTrue();
    assertThat(pubSubAdmin.getTopic("prop-topic")).isNotNull();
    assertThat(pubSubAdmin.getSubscription("prop-sub")).isNotNull();
    assertThat(pubSubAdmin.getTopic("inline-topic")).isNotNull();
    assertThat(pubSubAdmin.getSubscription("inline-sub")).isNotNull();

    // Re-running bootstrapper is idempotent
    bootstrapper.ensureTopic("prop-topic");
    bootstrapper.ensureSubscription("prop-sub", "prop-topic");
  }
}
