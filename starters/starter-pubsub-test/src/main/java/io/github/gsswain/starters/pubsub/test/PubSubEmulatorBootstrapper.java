package io.github.gsswain.starters.pubsub.test;

import com.google.api.gax.rpc.AlreadyExistsException;
import com.google.cloud.spring.pubsub.PubSubAdmin;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import org.springframework.beans.factory.InitializingBean;

/**
 * Idempotently bootstraps Google Cloud Pub/Sub topics and subscriptions against the Pub/Sub
 * emulator for tests.
 */
public class PubSubEmulatorBootstrapper implements InitializingBean {

  private final PubSubAdmin pubSubAdmin;
  private final PubSubTestProperties properties;

  public PubSubEmulatorBootstrapper(PubSubAdmin pubSubAdmin, PubSubTestProperties properties) {
    this.pubSubAdmin = Objects.requireNonNull(pubSubAdmin, "pubSubAdmin must not be null");
    this.properties = Objects.requireNonNull(properties, "properties must not be null");
  }

  @Override
  public void afterPropertiesSet() {
    bootstrap(properties.topics(), properties.subscriptions());
  }

  /**
   * Ensures all specified topics and {@code subscriptionName -> topicName} bindings exist.
   *
   * @param topics topic names to create
   * @param subscriptions map of subscription name to topic name
   */
  public void bootstrap(Collection<String> topics, Map<String, String> subscriptions) {
    if (topics != null) {
      for (String topic : topics) {
        ensureTopic(topic);
      }
    }
    if (subscriptions != null) {
      for (Map.Entry<String, String> entry : subscriptions.entrySet()) {
        ensureSubscription(entry.getKey(), entry.getValue());
      }
    }
  }

  /**
   * Creates a topic if it does not already exist.
   *
   * @param topicName short topic name
   */
  public void ensureTopic(String topicName) {
    String normalized = requireNonBlank(topicName, "topicName");
    try {
      if (pubSubAdmin.getTopic(normalized) == null) {
        pubSubAdmin.createTopic(normalized);
      }
    } catch (AlreadyExistsException ignored) {
      // Idempotent when container reuse is enabled or concurrent bootstrapper runs
    } catch (RuntimeException ex) {
      if (!isAlreadyExists(ex)) {
        throw ex;
      }
    }
  }

  /**
   * Ensures the backing topic exists and creates the subscription if it does not already exist.
   *
   * @param subscriptionName short subscription name
   * @param topicName backing topic name
   */
  public void ensureSubscription(String subscriptionName, String topicName) {
    String normalizedSub = requireNonBlank(subscriptionName, "subscriptionName");
    String normalizedTopic = requireNonBlank(topicName, "topicName");
    ensureTopic(normalizedTopic);
    try {
      if (pubSubAdmin.getSubscription(normalizedSub) == null) {
        pubSubAdmin.createSubscription(normalizedSub, normalizedTopic);
      }
    } catch (AlreadyExistsException ignored) {
      // Idempotent when container reuse is enabled
    } catch (RuntimeException ex) {
      if (!isAlreadyExists(ex)) {
        throw ex;
      }
    }
  }

  /**
   * Parses inline {@code "subscriptionName:topicName"} entries from {@link
   * EnablePubSubEmulatorTest#subscriptions()}.
   *
   * @param specs array of {@code "sub:topic"} specifications
   * @return ordered map of subscription name to topic name
   */
  public static Map<String, String> parseSubscriptionSpecs(String[] specs) {
    Map<String, String> result = new LinkedHashMap<>();
    if (specs == null) {
      return result;
    }
    for (String spec : specs) {
      if (spec == null || spec.isBlank()) {
        throw new IllegalArgumentException(
            "Subscription spec must not be blank; expected 'subscription:topic'");
      }
      int idx = spec.indexOf(':');
      if (idx <= 0 || idx == spec.length() - 1 || spec.indexOf(':', idx + 1) >= 0) {
        throw new IllegalArgumentException(
            "Invalid subscription spec '" + spec + "'; expected 'subscription:topic'");
      }
      String sub = spec.substring(0, idx).trim();
      String topic = spec.substring(idx + 1).trim();
      if (sub.isEmpty() || topic.isEmpty()) {
        throw new IllegalArgumentException(
            "Invalid subscription spec '" + spec + "'; expected 'subscription:topic'");
      }
      result.put(sub, topic);
    }
    return result;
  }

  static boolean isAlreadyExists(Throwable ex) {
    Throwable current = ex;
    while (current != null) {
      if (current instanceof AlreadyExistsException) {
        return true;
      }
      String msg = current.getMessage();
      if (msg != null && msg.contains("ALREADY_EXISTS")) {
        return true;
      }
      current = current.getCause();
    }
    return false;
  }

  private static String requireNonBlank(String value, String name) {
    if (value == null || value.isBlank()) {
      throw new IllegalArgumentException(name + " must not be blank");
    }
    return value.trim();
  }
}
