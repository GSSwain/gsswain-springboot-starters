package io.github.gsswain.starters.pubsub.test;

import java.util.List;
import java.util.Map;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Configuration properties for {@code springboot-starter-pubsub-test}.
 *
 * @param enabled master switch enabling or disabling Pub/Sub emulator Testcontainers auto-wiring
 * @param image Docker image name for the Google Cloud Pub/Sub emulator
 * @param projectId synthetic GCP project ID used against the emulator
 * @param reuse whether Testcontainers container reuse is enabled
 * @param topics list of topic names to bootstrap idempotently on startup
 * @param subscriptions map of {@code subscriptionName -> topicName} bindings to bootstrap on
 *     startup
 */
@ConfigurationProperties(prefix = "gsswain.pubsub.test")
public record PubSubTestProperties(
    @DefaultValue("true") boolean enabled,
    @DefaultValue("gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators") String image,
    @DefaultValue("test-project") String projectId,
    @DefaultValue("false") boolean reuse,
    @DefaultValue List<String> topics,
    @DefaultValue Map<String, String> subscriptions) {

  public static final String DEFAULT_IMAGE =
      "gcr.io/google.com/cloudsdktool/google-cloud-cli:emulators";
  public static final String DEFAULT_PROJECT_ID = "test-project";

  public PubSubTestProperties {
    if (image == null || image.isBlank()) {
      image = DEFAULT_IMAGE;
    }
    if (projectId == null || projectId.isBlank()) {
      projectId = DEFAULT_PROJECT_ID;
    }
    topics = topics == null ? List.of() : List.copyOf(topics);
    subscriptions = subscriptions == null ? Map.of() : Map.copyOf(subscriptions);
  }
}
