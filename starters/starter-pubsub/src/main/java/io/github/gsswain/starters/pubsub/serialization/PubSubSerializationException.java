package io.github.gsswain.starters.pubsub.serialization;

/** Unchecked exception thrown when Pub/Sub payload serialization or deserialization fails. */
public class PubSubSerializationException extends RuntimeException {

  public PubSubSerializationException(String message) {
    super(message);
  }

  public PubSubSerializationException(String message, Throwable cause) {
    super(message, cause);
  }
}
