package io.github.gsswain.starters.pubsub.test;

import io.github.gsswain.starters.core.test.containers.TestcontainersDefaults;
import java.util.Objects;
import org.testcontainers.gcloud.PubSubEmulatorContainer;
import org.testcontainers.utility.DockerImageName;

/** Factory and lifecycle helper for Testcontainers 2.x {@link PubSubEmulatorContainer}. */
public final class PubSubEmulatorContainerHolder {

  private PubSubEmulatorContainerHolder() {}

  /**
   * Creates a configured (unstarted) {@link PubSubEmulatorContainer} using shared {@link
   * TestcontainersDefaults}.
   *
   * @param image Docker image name for the Pub/Sub emulator
   * @param reuse whether container reuse should be enabled
   * @return configured container instance
   */
  public static PubSubEmulatorContainer createContainer(String image, boolean reuse) {
    Objects.requireNonNull(image, "image must not be null");
    if (image.isBlank()) {
      throw new IllegalArgumentException("Pub/Sub emulator image must not be blank");
    }
    PubSubEmulatorContainer container =
        new PubSubEmulatorContainer(DockerImageName.parse(image.trim()));
    return TestcontainersDefaults.configure(container, reuse);
  }

  /**
   * Creates and starts a {@link PubSubEmulatorContainer}.
   *
   * @param image Docker image name for the Pub/Sub emulator
   * @param reuse whether container reuse should be enabled
   * @return running container instance
   */
  public static PubSubEmulatorContainer startContainer(String image, boolean reuse) {
    PubSubEmulatorContainer container = createContainer(image, reuse);
    container.start();
    return container;
  }
}
