package io.github.gsswain.starters.core.test.containers;

import java.time.Duration;
import org.testcontainers.containers.GenericContainer;

/** Shared Testcontainers 2.0.5 defaults for companion {@code *-test} starters. */
public final class TestcontainersDefaults {

  /** Standard container startup timeout for CI and local Docker runs. */
  public static final Duration DEFAULT_STARTUP_TIMEOUT = Duration.ofMinutes(2);

  private TestcontainersDefaults() {}

  /**
   * Applies standardized startup timeout and optional reusable lifecycle flag to a container.
   *
   * @param container container instance
   * @param reuse whether Testcontainers reuse should be enabled
   * @param <T> container self-type
   * @return configured container
   */
  public static <T extends GenericContainer<T>> T configure(T container, boolean reuse) {
    container.withStartupTimeout(DEFAULT_STARTUP_TIMEOUT);
    container.withReuse(reuse);
    return container;
  }
}
